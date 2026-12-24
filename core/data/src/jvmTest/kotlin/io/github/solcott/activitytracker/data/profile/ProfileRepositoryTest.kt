package io.github.solcott.activitytracker.data.profile

import io.github.solcott.activitytracker.activityfile.DeviceThresholds
import io.github.solcott.activitytracker.atproto.space.SpaceMac
import io.github.solcott.activitytracker.atproto.space.SpaceMacHost
import io.github.solcott.activitytracker.data.TestProfiles
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.mention
import io.github.solcott.activitytracker.data.send
import io.github.solcott.activitytracker.data.training.ThresholdChange
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.Location
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.PowerZoneModel
import io.github.solcott.activitytracker.lexicon.app.PrivateDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ProfileDetails
import io.github.solcott.activitytracker.lexicon.app.ProfileRecord
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewerState
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SportTraining
import io.github.solcott.activitytracker.lexicon.app.Threshold
import io.github.solcott.activitytracker.lexicon.app.ThresholdEntry
import io.github.solcott.activitytracker.lexicon.app.ThresholdSource
import io.github.solcott.activitytracker.lexicon.app.TrainingDetails
import io.github.solcott.activitytracker.lexicon.app.TrainingSetAt
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef
import io.github.solcott.activitytracker.lexicon.atproto.RepoErrors
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.github.solcott.activitytracker.lexicon.atproto.SpaceRecordUri
import io.github.solcott.dataresult.DataError
import io.github.solcott.dataresult.Outcome
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * A fake PDS holding Alice's profile record and her tier spaces' `privateDetails` records, logging each write in order, and an AppView
 * serving public profiles. Bob is on a PDS of his own, where Alice reads his Mutuals tier as a member.
 */
@Suppress("LargeClass") // One test per profile read and save case, over the same fake PDSes and AppView.
class ProfileRepositoryTest {
    private val did = Did("did:plc:alice")
    private val bob = Did("did:plc:bob")
    private var record: ProfileRecord? = null

    /** Alice's tier spaces: each tier's details, or none. */
    private val tiers = mutableMapOf<String, ProfileDetails>()

    /** Alice's non-public details as one value, split into her tiers by visibility (Only me when unset). */
    private data class Hidden(val details: ProfileDetails, val visibility: DetailsVisibility)

    private var hidden: Hidden
        get() {
            var details = ProfileDetails()
            var visibility = DetailsVisibility()
            for ((tier, held) in tiers) {
                for (group in DetailGroup.entries.filter { it.isSet(held) }) {
                    details = group.copy(held, details)
                    visibility = group.withVisibility(visibility, tier)
                }
            }
            return Hidden(details, visibility)
        }
        set(value) {
            tiers.clear()
            for (group in DetailGroup.entries.filter { it.isSet(value.details) }) {
                val tier = group.visibility(value.visibility) ?: Visibility.SELF
                tiers[tier] = group.copy(value.details, tiers[tier] ?: ProfileDetails())
            }
        }

    /** `"record"`, `"blob"`, `"put <tier>"` or `"delete <tier>"`, with what was written, in call order. */
    private val writes = mutableListOf<Pair<String, Any>>()

    /** Fail the first space write after this many have succeeded; null never fails. */
    private var failSpaceWritesAfter: Int? = null
    private var scopeMissing = false

    /** Bob's Mutuals details on his PDS, and how his PDS answers Alice. */
    private var bobMutuals: ProfileDetails? = ProfileDetails(weight = 80_000)
    private var bobFollowers: ProfileDetails? = null
    private var aliceRequestedBob = false
    private var bobRefusesAlice = false
    private var bobPdsDown = false
    private var aliceFollowsBob = true
    private var bobFollowsAlice = true
    private val credentialRequests = mutableListOf<String>()

    /** Bob's `#atproto_kem` key, which his PDS MACs member reads with. */
    private var bobKem: SpaceMacHost.KemKey? = null

    private suspend fun bobKem(): SpaceMacHost.KemKey = bobKem ?: SpaceMacHost.generateKemKey().also { bobKem = it }

    /** The tier of each `createSpace` call, in order. */
    private val spacesEnsured = mutableListOf<String>()

    /** The tier of each `notifySpace` the AppView got, in order. */
    private val spacesAnnounced = mutableListOf<String>()

    /** The profile record's revision: its CID is `bafyrec<revision>`, which a `swapRecord` must name. */
    private var revision = 0

    /** Another device's write, made once just before this device's next `putRecord` of the profile lands. */
    private var otherDeviceWrite: (() -> Unit)? = null

    /** The PDS can't be reached while set. */
    private var offline = false

    /** The AppView answers `getProfile` with `ProfileNotFound` while set. */
    private var profileNotFound = false

    /** What the AppView serves of Alice's own profile beyond her handle, as further JSON members. */
    private var ownServed = ""

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                fun body() = (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
                fun tierOf(space: String?) = space.orEmpty().substringAfterLast('/')
                fun error(name: String, status: HttpStatusCode = HttpStatusCode.BadRequest) = respond("""{"error":"$name"}""", status, json)
                val path = request.url.encodedPath
                if (offline && request.url.host == "pds.test") throw kotlinx.io.IOException("offline")
                when ("${request.url.host}$path") {
                    "pds.test/xrpc/com.atproto.repo.getRecord" -> {
                        val current = record
                        if (current == null) {
                            error("RecordNotFound")
                        } else {
                            val value = AtJson.encodeToString(ProfileRecord.serializer(), current)
                            respond(
                                """{"uri":"at://$did/${Nsid.ACTOR_PROFILE}/self","cid":"bafyrec$revision","value":$value}""",
                                headers = json,
                            )
                        }
                    }

                    "pds.test/xrpc/com.atproto.repo.putRecord" -> {
                        otherDeviceWrite?.let { write ->
                            otherDeviceWrite = null
                            write()
                            revision++
                        }
                        val input = AtJson.parseToJsonElement(body()).jsonObject
                        val swap = input["swapRecord"]?.jsonPrimitive?.contentOrNull
                        if (swap != null && swap != "bafyrec$revision") return@MockEngine error(RepoErrors.INVALID_SWAP)
                        val sent = input.getValue("record")
                        record = AtJson.decodeFromJsonElement(ProfileRecord.serializer(), sent).also { writes += "record" to it }
                        revision++
                        respond("""{"uri":"at://$did/x/self","cid":"bafyrec$revision"}""", headers = json)
                    }

                    "pds.test/xrpc/com.atproto.repo.deleteRecord" -> {
                        writes += "deleteRecord" to body()
                        respond("{}", headers = json)
                    }

                    "pds.test/xrpc/com.atproto.repo.uploadBlob" -> {
                        writes += "blob" to request.headers["Content-Type"].orEmpty()
                        respond(
                            """{"blob":{"${'$'}type":"blob","ref":{"${'$'}link":"bafkavatar"},"mimeType":"image/jpeg","size":3}}""",
                            headers = json,
                        )
                    }

                    "appview.test/.well-known/did.json" -> {
                        respond(
                            """{"id":"did:web:appview.test","service":[
                               {"id":"#activitytracker_space","type":"AtprotoSpaceService","serviceEndpoint":"http://appview.test"}]}""",
                            headers = json,
                        )
                    }

                    "pds.test/xrpc/com.atproto.space.createSpace" -> {
                        val tier = AtJson.parseToJsonElement(body()).jsonObject.getValue("skey").jsonPrimitive.content
                        spacesEnsured += tier
                        respond("""{"space":"at:space/$did/${Nsid.SPACE_ATHLETE}/$tier"}""", headers = json)
                    }

                    "pds.test/xrpc/com.atproto.space.getRecord" -> {
                        val held = tiers[tierOf(request.url.parameters["space"])]
                        when {
                            scopeMissing -> error(SpaceErrors.SCOPE_MISSING, HttpStatusCode.Forbidden)
                            held == null -> error("RecordNotFound")
                            else -> respondTier(held)
                        }
                    }

                    "pds.test/xrpc/com.atproto.space.putRecord",
                    "pds.test/xrpc/com.atproto.space.deleteRecord" -> {
                        val spaceWrites = writes.count { it.first.startsWith("put") || it.first.startsWith("delete") }
                        if (scopeMissing) return@MockEngine error(SpaceErrors.SCOPE_MISSING, HttpStatusCode.Forbidden)
                        if (failSpaceWritesAfter?.let { spaceWrites >= it } == true) {
                            return@MockEngine error("InternalServerError", HttpStatusCode.InternalServerError)
                        }
                        val input = AtJson.parseToJsonElement(body()).jsonObject
                        val tier = tierOf(input.getValue("space").jsonPrimitive.content)
                        val sent = input["record"]
                        if (sent == null) {
                            tiers.remove(tier)
                            writes += "delete $tier" to tier
                        } else {
                            val details = AtJson.decodeFromJsonElement(PrivateDetailsRecord.serializer(), sent).details
                            tiers[tier] = details
                            writes += "put $tier" to details
                        }
                        respond("""{"uri":"at://$did/${Nsid.ACTOR_PRIVATE_DETAILS}/self","cid":"bafyrecx"}""", headers = json)
                    }

                    "appview.test/xrpc/${Nsid.SPACE_NOTIFY_SPACE}" -> {
                        spacesAnnounced += tierOf(AtJson.parseToJsonElement(body()).jsonObject.getValue("space").jsonPrimitive.content)
                        respond("{}", headers = json)
                    }

                    "pds.test/xrpc/com.atproto.server.getServiceAuth" -> {
                        respond("""{"token":"service-jwt"}""", headers = json)
                    }

                    "pds.test/xrpc/com.atproto.space.getDelegationToken" -> {
                        credentialRequests += request.url.parameters["space"].orEmpty()
                        respond("""{"token":"delegation"}""", headers = json)
                    }

                    "plc.test/${bob.value}" -> {
                        respond(
                            """{"id":"${bob.value}","alsoKnownAs":["at://bob.test"],
                               "verificationMethod":[{"id":"${bob.value}#atproto_kem","type":"Multikey","controller":"${bob.value}",
                                 "publicKeyMultibase":"${bobKem().multikey}"}],"service":[
                               {"id":"#atproto_pds","type":"AtprotoPersonalDataServer","serviceEndpoint":"http://bobpds.test"}]}""",
                            headers = json,
                        )
                    }

                    "bobpds.test/xrpc/com.atproto.space.authorizeSpaceSync" -> {
                        if (bobRefusesAlice) error(SpaceErrors.ACCOUNT_NOT_AUTHORIZED)
                        else respond("""{"credential":"$credential"}""", headers = json)
                    }

                    "bobpds.test/xrpc/com.atproto.space.getRecord" -> {
                        val held = if (tierOf(request.url.parameters["space"]) == AthleteSpace.FOLLOWERS) bobFollowers else bobMutuals
                        when {
                            bobPdsDown -> error("InternalServerError", HttpStatusCode.InternalServerError)
                            held == null -> error("RecordNotFound")
                            else -> respondMemberTier(request, held)
                        }
                    }

                    "appview.test/xrpc/${Nsid.ACTOR_GET_PROFILE}" -> {
                        val actor = request.url.parameters["actor"]
                        if (profileNotFound) {
                            error("ProfileNotFound")
                        } else if (actor == bob.value) {
                            val bobDetails = """"details":{"location":{"country":"CA"},"weight":75000}"""
                            val requested = if (aliceRequestedBob) ""","followRequested":true""" else ""
                            val followedBy = if (bobFollowsAlice) ""","followedBy":"at://${bob.value}/${Nsid.GRAPH_FOLLOW}/3j"""" else ""
                            val viewer =
                                if (aliceFollowsBob) ""","viewer":{"following":"at://$did/${Nsid.GRAPH_FOLLOW}/3k"$requested$followedBy}"""
                                else ""
                            respond(
                                """{"did":"${bob.value}","handle":"bob.test",$bobDetails$viewer}""",
                                headers = json,
                            )
                        } else {
                            respond("""{"did":"$did","handle":"alice.test"$ownServed}""", headers = json)
                        }
                    }

                    else -> {
                        respond("", HttpStatusCode.NotFound)
                    }
                }
            },
        ) {
            expectSuccess = false
        }

    private fun io.ktor.client.engine.mock.MockRequestHandleScope.respondTier(details: ProfileDetails) =
        respond(
            """{"uri":"at://x/${Nsid.ACTOR_PRIVATE_DETAILS}/self","cid":"bafyrecx","value":${
                AtJson.encodeToString(PrivateDetailsRecord.serializer(), PrivateDetailsRecord(details))
            }}""",
            headers = headersOf("Content-Type", "application/json"),
        )

    /** Bob's PDS answering a member's `getRecord` as the Oct 22 alpha does: at the space record's URI, with a record MAC. */
    private suspend fun io.ktor.client.engine.mock.MockRequestHandleScope.respondMemberTier(
        request: HttpRequestData,
        details: ProfileDetails,
    ): HttpResponseData {
        val p = request.url.parameters
        val uri = SpaceRecordUri("${p["space"]}/${p["repo"]}/${p["collection"]}/${p["rkey"]}")
        val cid = Cid(MEMBER_RECORD_CID)
        val mac = SpaceMacHost.recordMacHeaders(bobKem(), request.headers[SpaceMac.ACCEPT_SIGNATURE], uri, cid).orEmpty()
        return respond(
            """{"uri":"$uri","cid":"${cid.value}","value":${
                AtJson.encodeToString(PrivateDetailsRecord.serializer(), PrivateDetailsRecord(details))
            }}""",
            headers = headersOf("Content-Type" to listOf("application/json"), *mac.map { (k, v) -> k to listOf(v) }.toTypedArray()),
        )
    }

    private suspend fun repository(clock: Clock = Clock.System, scope: String = AppScopes.DEFAULT_SCOPE): ProfileRepository {
        return TestProfiles(signedInTestSession(http, did = did, scope = scope).clients, clock).repository
    }

    private val portland = Location(locality = "Portland", country = "US")

    /** Queues [edit] and sends it, as the outbox does once the PDS can be reached. */
    private suspend fun ProfileRepository.saveNow(edit: ProfileEdit) {
        save(edit)
        assertEquals(0, send(), "the save was sent")
    }

    /** Runs [block], which queues saves, and sends them. */
    private suspend fun <T> ProfileRepository.sent(block: suspend ProfileRepository.() -> T): T =
        block().also { assertEquals(0, send(), "the saves were sent") }

    @Test
    fun savingATierAnnouncesItsSpaceToTheAppView() = runTest {
        record = ProfileRecord()
        val repo = repository()
        val edit =
            ProfileEdit(
                displayName = "Alice",
                description = "",
                details = ProfileDetails(weight = 61_500, birthDate = "1990-04-01"),
                visibility = DetailsVisibility(Visibility.PUBLIC, Visibility.SELF, Visibility.SELF, Visibility.MUTUALS),
            )
        repo.saveNow(edit)
        assertEquals(spacesEnsured.sorted(), spacesAnnounced.sorted())
        assertTrue(Visibility.SELF in spacesAnnounced && Visibility.MUTUALS in spacesAnnounced, "$spacesAnnounced")
        // Once per session: a second save doesn't announce again.
        repo.saveNow(edit)
        assertEquals(spacesEnsured.size, spacesAnnounced.size)
    }

    @Test
    fun eachDetailGoesInTheRecordOrItsTierSpace() = runTest {
        record = ProfileRecord(units = "imperial")
        val repo = repository()
        repo.saveNow(
            ProfileEdit(
                displayName = "Alice",
                description = "",
                details = ProfileDetails(location = portland, weight = 61_500, birthDate = "1990-04-01"),
                visibility = DetailsVisibility(Visibility.PUBLIC, Visibility.SELF, Visibility.SELF, Visibility.MUTUALS),
            ),
        )

        val saved = record!!
        assertEquals(ProfileDetails(location = portland), saved.details)
        assertEquals("imperial", saved.units)
        assertEquals(ProfileDetails(weight = 61_500), tiers[AthleteSpace.MUTUALS])
        assertEquals(ProfileDetails(birthDate = "1990-04-01"), tiers[AthleteSpace.SELF])
        assertEquals(listOf("put mutuals", "put self", "record"), writes.map { it.first })

        val own = repo.ownProfile()
        assertEquals(ProfileDetails(location = portland, birthDate = "1990-04-01", weight = 61_500), own.details)
        assertEquals(
            DetailsVisibility(Visibility.PUBLIC, Visibility.SELF, Visibility.SELF, Visibility.MUTUALS, Visibility.SELF),
            own.visibility,
        )
        assertFalse(own.needsSignIn)
    }

    @Test
    fun sportsAreSavedCleanedAndKeptWhenAnEditLeavesThemOut() = runTest {
        record = ProfileRecord(sports = listOf("swim"))
        val repo = repository()
        val edit = ProfileEdit(displayName = "Alice", description = "", details = ProfileDetails(), visibility = DetailsVisibility())

        repo.saveNow(edit)
        assertEquals(listOf("swim"), record!!.sports)

        repo.saveNow(edit.copy(sports = listOf("run", " ride ", "", "run", "x".repeat(65)) + (1..20).map { "s$it" }))
        assertEquals(listOf("run", "ride") + (1..14).map { "s$it" }, record!!.sports)
        assertEquals(record!!.sports, repo.ownProfile().sports)
    }

    @Test
    fun aPublicOnlySaveTouchesNoSpace() = runTest {
        repository().saveNow(ProfileEdit("", "", ProfileDetails(location = portland), DetailsVisibility(location = Visibility.PUBLIC)))
        assertEquals(listOf("record"), writes.map { it.first })
        assertTrue(tiers.isEmpty())
    }

    @Test
    fun anUnchangedSaveStillEnsuresTheTiersHoldingDetails() = runTest {
        record = ProfileRecord()
        hidden = Hidden(ProfileDetails(weight = 61_500), DetailsVisibility(weight = Visibility.MUTUALS))
        repository().saveNow(ProfileEdit("", "", ProfileDetails(weight = 61_500), DetailsVisibility(weight = Visibility.MUTUALS)))

        assertEquals(listOf(AthleteSpace.MUTUALS), spacesEnsured)
        assertEquals(listOf("record"), writes.map { it.first })
    }

    @Test
    fun heightGoesWhereWeightGoes() = runTest {
        record = ProfileRecord()
        val repo = repository()
        val body = ProfileDetails(weight = 61_500, height = 1_680)
        repo.saveNow(ProfileEdit("", "", body, DetailsVisibility(weight = Visibility.MUTUALS)))
        assertEquals(body, tiers[AthleteSpace.MUTUALS])
        assertEquals(null, record!!.details)

        // Height alone is still the body group, so it can be made public with no weight; the emptied tier's record goes.
        repo.saveNow(ProfileEdit("", "", ProfileDetails(height = 1_680), DetailsVisibility(weight = Visibility.PUBLIC)))
        assertEquals(ProfileDetails(height = 1_680), record!!.details)
        assertTrue(tiers.isEmpty())
    }

    @Test
    fun goingPrivateWritesTheTierBeforeClearingTheRecord() = runTest {
        record = ProfileRecord(details = ProfileDetails(weight = 61_500))
        val repo = repository()
        repo.saveNow(ProfileEdit("", "", ProfileDetails(weight = 61_500), DetailsVisibility(weight = Visibility.MUTUALS)))

        assertEquals(listOf("put mutuals", "record"), writes.map { it.first })
        assertEquals(61_500, (writes[0].second as ProfileDetails).weight)
        assertNull((writes[1].second as ProfileRecord).details)
    }

    @Test
    fun goingPublicKeepsTheTierCopyUntilTheRecordHoldsIt() = runTest {
        hidden = Hidden(ProfileDetails(gender = "female"), DetailsVisibility(gender = Visibility.MUTUALS))
        val repo = repository()
        repo.saveNow(ProfileEdit("", "", ProfileDetails(gender = "female"), DetailsVisibility(gender = Visibility.PUBLIC)))

        assertEquals(listOf("record", "delete mutuals"), writes.map { it.first })
        assertEquals("female", (writes[0].second as ProfileRecord).details?.gender)
        assertTrue(tiers.isEmpty())
    }

    @Test
    fun movingBetweenTiersWritesTheNewTierFirstAndAFailureLosesNothing() = runTest {
        hidden =
            Hidden(
                ProfileDetails(weight = 61_500, birthDate = "1990-04-01"),
                DetailsVisibility(weight = Visibility.SELF, birthDate = Visibility.MUTUALS),
            )
        val repo = repository()
        // Weight Only me → Mutuals, birthdate Mutuals → Only me: no order of two plain puts is safe, so both copies are kept first.
        failSpaceWritesAfter = 2
        repo.save(
            ProfileEdit(
                "",
                "",
                ProfileDetails(weight = 61_500, birthDate = "1990-04-01"),
                DetailsVisibility(weight = Visibility.MUTUALS, birthDate = Visibility.SELF),
            ),
        )
        assertEquals(1, repo.send(), "the save stopped partway and stays queued")
        assertEquals(ProfileDetails(weight = 61_500, birthDate = "1990-04-01"), tiers[AthleteSpace.MUTUALS])
        assertEquals(ProfileDetails(weight = 61_500, birthDate = "1990-04-01"), tiers[AthleteSpace.SELF])

        // The next run finishes it, without saving again.
        failSpaceWritesAfter = null
        assertEquals(0, repo.send())
        assertEquals(ProfileDetails(weight = 61_500), tiers[AthleteSpace.MUTUALS])
        assertEquals(ProfileDetails(birthDate = "1990-04-01"), tiers[AthleteSpace.SELF])
    }

    @Test
    fun aFailedTrimLeavesAPublicBoundDetailInBothPlaces() = runTest {
        hidden = Hidden(ProfileDetails(location = portland), DetailsVisibility(location = Visibility.MUTUALS))
        val repo = repository()
        record = ProfileRecord()
        failSpaceWritesAfter = 0
        // Nothing goes to a tier first: the location stays in Mutuals until the record holds it, and here the trim after that fails.
        repo.save(ProfileEdit("", "", ProfileDetails(location = portland), DetailsVisibility(location = Visibility.PUBLIC)))
        assertEquals(1, repo.send())
        assertEquals(portland, record?.details?.location)
        assertEquals(ProfileDetails(location = portland), tiers[AthleteSpace.MUTUALS])
    }

    @Test
    fun twoDevicesChangingDifferentFieldsKeepBoth() = runTest {
        record = ProfileRecord(displayName = "Alice", description = "Rides")
        val repo = repository()
        val loaded = repo.ownProfile()
        repo.save(ProfileEdit("Alice", "Rides bikes", ProfileDetails(), DetailsVisibility(), groups = emptySet(), base = loaded))
        // Another device renames her after this save read the record and before its write lands: the write is refused and merged again.
        otherDeviceWrite = { record = record!!.copy(displayName = "Alice B") }

        assertEquals(0, repo.send())
        assertEquals("Alice B", record!!.displayName, "the other device's field survives")
        assertEquals("Rides bikes", record!!.description, "and so does this one's")
    }

    private val withBob = "Rides with @bob.test"
    private val bobInIt = listOf(mention(11, 20))

    private fun bio(text: String, facets: List<RichTextFacet>?, base: OwnProfile, name: String = "Alice") =
        ProfileEdit(name, text, ProfileDetails(), DetailsVisibility(), groups = emptySet(), base = base, descriptionFacets = facets)

    @Test
    fun aBioChangedOnTwoDevicesEndsWithOneTextAndItsOwnMentions() = runTest {
        record = ProfileRecord(displayName = "Alice", description = "Rides")
        val repo = repository()
        val loaded = repo.ownProfile()
        repo.save(bio("Climbs", null, loaded))
        // The other device's bio mentions someone; this one's, sent last, mentions nobody, so nothing links its words.
        otherDeviceWrite = { record = record!!.copy(description = withBob, descriptionFacets = bobInIt) }
        assertEquals(0, repo.send())
        assertEquals("Climbs", record!!.description)
        assertNull(record!!.descriptionFacets)

        // And the same words with a mention where there was none are a change of their own.
        record = record!!.copy(description = withBob)
        repo.saveNow(bio(withBob, bobInIt, repo.ownProfile()))
        assertEquals(bobInIt, record!!.descriptionFacets)
    }

    @Test
    fun aSaveOfTheNameAloneLeavesAnotherDevicesBio() = runTest {
        record = ProfileRecord(displayName = "Alice", description = "Rides")
        val repo = repository()
        val loaded = repo.ownProfile()
        repo.save(bio("Rides", null, loaded, name = "Alice B"))
        otherDeviceWrite = { record = record!!.copy(description = withBob, descriptionFacets = bobInIt) }
        assertEquals(0, repo.send())
        assertEquals("Alice B", record!!.displayName)
        assertEquals(withBob, record!!.description)
        assertEquals(bobInIt, record!!.descriptionFacets)
    }

    @Test
    fun aSavedBioShowsItsMentionsUntilTheAppViewHasItWhateverItServesOfThem() = runTest {
        record = ProfileRecord(displayName = "Alice", description = "Rides")
        val repo = repository()
        ownServed = ""","displayName":"Alice","description":"Rides""""
        offline = true
        repo.save(
            bio(" $withBob", listOf(mention(12, 21)), OwnProfile("Alice", "Rides", null, null, ProfileDetails(), DetailsVisibility())),
        )
        assertEquals(1, repo.send())
        offline = false
        assertEquals(bobInIt, repo.profile(did.value).descriptionFacets, "shown while it waits")
        assertEquals(0, repo.send())
        assertEquals(bobInIt, repo.profile(did.value).descriptionFacets, "and until the AppView has it")

        // The AppView has the text now, and doesn't serve the mention: Bob refuses it. Nothing is laid over it any more.
        ownServed = ""","displayName":"Alice","description":"$withBob","followPolicy":"open""""
        assertNull(repo.profile(did.value).descriptionFacets)
        ownServed = ""","displayName":"Alice C","description":"$withBob","followPolicy":"open""""
        assertEquals("Alice C", repo.profile(did.value).displayName)
    }

    @Test
    fun aSaveOfflineShowsAtOnceAndIsSentLater() = runTest {
        record = ProfileRecord(displayName = "Alice")
        hidden = Hidden(ProfileDetails(weight = 61_500), DetailsVisibility(weight = Visibility.MUTUALS))
        val repo = repository()
        val loaded = repo.ownProfile()
        offline = true
        repo.save(
            ProfileEdit("Alice", "Climbs", ProfileDetails(weight = 61_500), DetailsVisibility(weight = Visibility.SELF), base = loaded),
        )
        assertEquals(true, repo.saveWaiting.first())
        assertEquals(1, repo.send(), "nothing can be sent while offline")

        offline = false
        // Shown at once, before it's sent: the athlete's own profile and the editor both lay it over what the PDS holds.
        assertEquals("Climbs", repo.profile(did.value).description)
        assertEquals(Visibility.SELF, repo.ownProfile().visibility.weight)
        assertEquals(0, repo.send())
        assertEquals("Climbs", record!!.description)
        assertEquals(mapOf(AthleteSpace.SELF to ProfileDetails(weight = 61_500)), tiers.toMap())
        assertEquals(false, repo.saveWaiting.first())
    }

    @Test
    fun whoCanMentionIsSavedOfflineLaterAndChangesNothingElse() = runTest {
        val before = ProfileRecord(displayName = "Alice", description = "Trails", hideWhenSignedOut = true)
        record = before
        val repo = repository()
        offline = true
        repo.saveMentionPolicy(MentionPolicy.FOLLOWERS)
        assertEquals(1, repo.send(), "nothing can be sent while offline")
        assertEquals(before, record)
        offline = false
        assertEquals(0, repo.send())
        assertEquals(before.copy(mentionPolicy = MentionPolicy.FOLLOWERS), record)
        // The default is written too: she has chosen it.
        repo.saveMentionPolicy(MentionPolicy.MUTUALS)
        assertEquals(0, repo.send())
        assertEquals(before.copy(mentionPolicy = MentionPolicy.MUTUALS), record)
    }

    @Test
    fun aHiddenDetailThisSessionCantWriteIsRefusedAndNothingQueued() = runTest {
        record = ProfileRecord()
        val repo = repository(scope = "atproto")
        assertFailsWith<Exception> {
            repo.save(ProfileEdit("", "", ProfileDetails(weight = 61_500), DetailsVisibility(weight = Visibility.MUTUALS)))
        }
        assertEquals(false, repo.saveWaiting.first())
        assertEquals(0, repo.send())
        assertTrue(writes.isEmpty())
    }

    @Test
    fun unsetDetailsDefaultToOnlyMe() = runTest {
        val own = repository().ownProfile()
        assertEquals(ProfileDetails(), own.details)
        assertEquals(
            DetailsVisibility(Visibility.SELF, Visibility.SELF, Visibility.SELF, Visibility.SELF, Visibility.SELF),
            own.visibility,
        )
    }

    @Test
    fun aSessionWithoutSpaceAccessLoadsPublicDetailsAndAsksToSignIn() = runTest {
        record = ProfileRecord(details = ProfileDetails(location = portland))
        scopeMissing = true
        val own = repository().ownProfile()
        assertTrue(own.needsSignIn)
        assertEquals(ProfileDetails(location = portland), own.details)
    }

    @Test
    fun newAvatarIsUploadedBeforeTheRecordAndShownAtOnce() = runTest {
        val repo = repository()
        repo.saveNow(
            ProfileEdit("Alice", "", ProfileDetails(), DetailsVisibility(), AvatarEdit.Replace(byteArrayOf(1, 2, 3), "image/jpeg")),
        )

        assertEquals(listOf("blob", "record"), writes.map { it.first })
        assertEquals("bafkavatar", record?.avatar?.ref?.link)
        // The AppView hasn't indexed it yet, so the profile shows the blob straight from the PDS.
        assertEquals(
            "http://pds.test/xrpc/com.atproto.sync.getBlob?did=did%3Aplc%3Aalice&cid=bafkavatar",
            repo.profile(did.value).avatar,
        )

        repo.saveNow(ProfileEdit("Alice", "", ProfileDetails(), DetailsVisibility(), AvatarEdit.Remove))
        assertNull(record?.avatar)
    }

    @Test
    fun reusedAvatarNamesTheSameBlobWithoutUploading() = runTest {
        val blob = BlobRef(ref = BlobRef.Link("bafkbluesky"), mimeType = "image/jpeg", size = 42)
        val repo = repository()
        repo.saveNow(ProfileEdit("Alice", "", ProfileDetails(), DetailsVisibility(), AvatarEdit.Reuse(blob)))

        assertEquals(listOf("record"), writes.map { it.first })
        assertEquals(blob, record?.avatar)
        assertEquals(
            "http://pds.test/xrpc/com.atproto.sync.getBlob?did=did%3Aplc%3Aalice&cid=bafkbluesky",
            repo.profile(did.value).avatar,
        )
    }

    @Test
    fun ownProfileShowsEveryTier() = runTest {
        hidden =
            Hidden(
                ProfileDetails(weight = 61_500, birthDate = "1990-04-01", gender = "female"),
                DetailsVisibility(weight = Visibility.MUTUALS, birthDate = Visibility.SELF, gender = Visibility.FOLLOWERS),
            )
        assertEquals(
            ProfileDetails(weight = 61_500, birthDate = "1990-04-01", gender = "female"),
            repository().profile(did.value).details,
        )
    }

    @Test
    fun aMutualSeesMutualsDetailsUnderThePublicOnes() = runTest {
        bobMutuals = ProfileDetails(weight = 80_000, birthDate = "1985-02-03")
        val view: ProfileView = repository().profile(bob.value)
        // The public weight wins over the tier's.
        assertEquals(ProfileDetails(location = Location(country = "CA"), weight = 75_000, birthDate = "1985-02-03"), view.details)
        // One credential per tier space a follower may read: followers and mutuals.
        assertEquals(2, credentialRequests.size)
    }

    @Test
    fun anApprovedFollowerSeesFollowersDetails() = runTest {
        bobMutuals = null
        bobFollowers = ProfileDetails(gender = "male")
        val view = repository().profile(bob.value)
        assertEquals(ProfileDetails(location = Location(country = "CA"), gender = "male", weight = 75_000), view.details)
    }

    @Test
    fun aPendingFollowerAsksForNoCredential() = runTest {
        aliceRequestedBob = true
        bobFollowers = ProfileDetails(gender = "male")
        val view = repository().profile(bob.value)
        assertEquals(ProfileDetails(location = Location(country = "CA"), weight = 75_000), view.details)
        assertTrue(credentialRequests.isEmpty())
    }

    @Test
    fun aOneWayFollowerAsksForNoMutualsCredential() = runTest {
        bobFollowsAlice = false
        bobFollowers = ProfileDetails(gender = "male")
        val view = repository().profile(bob.value)
        assertEquals(ProfileDetails(location = Location(country = "CA"), gender = "male", weight = 75_000), view.details)
        assertEquals(listOf(AthleteSpace.FOLLOWERS), credentialRequests.map { it.substringAfterLast('/') })
    }

    @Test
    fun aFollowersDetailGoesInTheFollowersSpaceOnly() = runTest {
        record = ProfileRecord()
        val repo = repository()
        repo.saveNow(ProfileEdit("", "", ProfileDetails(gender = "female"), DetailsVisibility(gender = Visibility.FOLLOWERS)))
        assertEquals(mapOf(AthleteSpace.FOLLOWERS to ProfileDetails(gender = "female")), tiers.toMap())
        assertNull(record!!.details)
        assertEquals(Visibility.FOLLOWERS, repo.ownProfile().visibility.gender)
    }

    @Test
    fun unfollowingTakesBackTheTierDetails() = runTest {
        bobFollowers = ProfileDetails(gender = "male")
        bobMutuals = ProfileDetails(birthDate = "1985-02-03")
        val repo = repository()
        val followed = repo.profile(bob.value)
        assertEquals("male", followed.details?.gender)
        val unfollowed = repo.unfollow(followed)
        assertNull(unfollowed.viewer?.following)
        assertEquals(ProfileDetails(location = Location(country = "CA"), weight = 75_000), unfollowed.details)
        // A view of Bob read some other way keeps its own details.
        val elsewhere = followed.copy(details = ProfileDetails(location = Location(country = "US")))
        assertEquals(elsewhere.details, repo.unfollow(elsewhere).details)
    }

    @Test
    fun unfollowingAProfileNeverReadKeepsItsOwnDetails() = runTest {
        val view =
            ProfileView(
                did = bob,
                handle = Handle("bob.test"),
                details = ProfileDetails(gender = "male"),
                viewer = ProfileViewerState(following = AtUri("at://$did/${Nsid.GRAPH_FOLLOW}/3k")),
            )
        assertEquals(ProfileDetails(gender = "male"), repository().unfollow(view).details)
    }

    @Test
    fun aRefusedFollowerSeesOnlyPublicDetails() = runTest {
        bobRefusesAlice = true
        val view = repository().profile(bob.value)
        assertEquals(ProfileDetails(location = Location(country = "CA"), weight = 75_000), view.details)
    }

    @Test
    fun aNonFollowerAsksForNoCredential() = runTest {
        aliceFollowsBob = false
        val view = repository().profile(bob.value)
        assertEquals(ProfileDetails(location = Location(country = "CA"), weight = 75_000), view.details)
        assertTrue(credentialRequests.isEmpty())
    }

    @Test
    fun aFailedSpaceReadStillShowsTheProfile() = runTest {
        bobPdsDown = true
        val view = repository().profile(bob.value)
        assertEquals(ProfileDetails(location = Location(country = "CA"), weight = 75_000), view.details)
    }

    @Test
    fun trainingAndProfileEditsKeepEachOthersDetails() = runTest {
        record = ProfileRecord(displayName = "Alice", details = ProfileDetails(location = portland))
        hidden = Hidden(ProfileDetails(weight = 61_500), DetailsVisibility(weight = Visibility.MUTUALS))
        val repo = repository()
        val training = TrainingDetails(functionalThresholdPower = 231, powerZoneModel = PowerZoneModel.COGGAN_6)

        repo.sent { saveTraining(training, Visibility.SELF) }
        assertEquals(ProfileDetails(weight = 61_500, training = training), hidden.details)
        assertEquals(DetailsVisibility(weight = Visibility.MUTUALS, training = Visibility.SELF), hidden.visibility)
        assertEquals(ProfileRecord(displayName = "Alice", details = ProfileDetails(location = portland)), record)

        // The edit-profile screen doesn't send training, and saving it keeps the thresholds.
        repo.saveNow(ProfileEdit("Alice", "", ProfileDetails(gender = "female"), DetailsVisibility(gender = Visibility.SELF)))
        assertEquals(ProfileDetails(gender = "female", training = training), hidden.details)
        assertNull(record?.details)

        // Made public, training moves into the record.
        repo.sent { saveTraining(training, Visibility.PUBLIC) }
        assertEquals(training, record?.details?.training)
        assertEquals(ProfileDetails(gender = "female"), hidden.details)
    }

    @Test
    fun deviceThresholdsUpdateOnlyChosenValuesAndKeepTheVisibility() = runTest {
        val setOn = Instant.parse("2026-09-01T00:00:00Z")
        val start = Instant.parse("2026-10-02T07:00:00Z")
        val training =
            TrainingDetails(
                functionalThresholdPower = 231,
                maxHeartRate = 190,
                autoUpdate = listOf(Threshold.FUNCTIONAL_THRESHOLD_POWER),
                setAt = TrainingSetAt(functionalThresholdPower = setOn),
            )
        hidden = Hidden(ProfileDetails(training = training), DetailsVisibility(training = Visibility.MUTUALS))
        val repo = repository()
        val device = DeviceThresholds(maxHeartRate = 185, functionalThresholdPower = 240)

        val changes = repo.sent { applyDeviceThresholds(device, start, deviceName = "Edge 840") }
        assertEquals(listOf(ThresholdChange(Threshold.FUNCTIONAL_THRESHOLD_POWER, 231, 240)), changes)
        // The values saved before history was kept join it (max heart rate undated), then the device's.
        assertEquals(
            training.copy(
                functionalThresholdPower = 240,
                setAt = TrainingSetAt(functionalThresholdPower = start),
                history =
                    listOf(
                        ThresholdEntry(threshold = Threshold.MAX_HEART_RATE, value = 190),
                        ThresholdEntry(threshold = Threshold.FUNCTIONAL_THRESHOLD_POWER, value = 231, setAt = setOn),
                        ThresholdEntry(
                            threshold = Threshold.FUNCTIONAL_THRESHOLD_POWER,
                            value = 240,
                            setAt = start,
                            source = ThresholdSource.DEVICE,
                            device = "Edge 840",
                        ),
                    ),
            ),
            hidden.details.training,
        )
        assertEquals(Visibility.MUTUALS, hidden.visibility.training)

        writes.clear()
        assertEquals(emptyList(), repo.sent { applyDeviceThresholds(device, start) })
        assertEquals(emptyList(), writes, "nothing to change writes nothing")
    }

    @Test
    fun editsAddToTheHistoryAndRemovingTheCurrentValueRevertsIt() = runTest {
        hidden = Hidden(ProfileDetails(), DetailsVisibility())
        val now = Instant.parse("2026-10-03T07:00:00Z")
        val repo =
            repository(
                object : Clock {
                    override fun now() = now
                },
            )

        repo.sent { updateTraining(Visibility.SELF) { it.copy(maxHeartRate = 190) } }
        repo.sent { updateTraining { it.copy(maxHeartRate = 192) } }
        val history = hidden.details.training?.history.orEmpty()
        assertEquals(listOf(190L, 192L), history.map { it.value })
        assertEquals(setOf(ThresholdSource.MANUAL), history.map { it.source }.toSet())
        assertEquals(setOf(now), history.map { it.setAt }.toSet())

        repo.sent { removeThresholdEntry(history.last()) }
        assertEquals(190, hidden.details.training?.maxHeartRate)
        repo.sent { removeThresholdEntry(history.first()) }
        assertNull(hidden.details.training)
    }

    @Test
    fun anEditorThatRebuildsTheTrainingKeepsTheHistory() = runTest {
        val rideSet = Instant.parse("2026-09-15T07:00:00Z")
        val ride =
            ThresholdEntry(
                threshold = Threshold.FUNCTIONAL_THRESHOLD_POWER,
                value = 245,
                setAt = rideSet,
                sport = Sport.RIDE,
                source = ThresholdSource.MANUAL,
            )
        val olderRide = ride.copy(value = 240, setAt = Instant.parse("2026-09-01T07:00:00Z"))
        // FTP 234 was saved before set times were kept, so it has no date.
        val training =
            TrainingDetails(
                functionalThresholdPower = 234,
                sports = listOf(SportTraining(Sport.RIDE, functionalThresholdPower = 245)),
                history = listOf(olderRide, ride),
            )
        hidden = Hidden(ProfileDetails(training = training), DetailsVisibility(training = Visibility.SELF))
        val now = Instant.parse("2026-10-07T23:00:00Z")
        val repo =
            repository(
                object : Clock {
                    override fun now() = now
                },
            )

        // As the defaults editor saves: the training from its form, with only the sports carried over.
        repo.sent { updateTraining { current -> TrainingDetails(functionalThresholdPower = 231, sports = current.sports) } }

        assertEquals(
            listOf(
                ThresholdEntry(threshold = Threshold.FUNCTIONAL_THRESHOLD_POWER, value = 234),
                olderRide,
                ride,
                ThresholdEntry(threshold = Threshold.FUNCTIONAL_THRESHOLD_POWER, value = 231, setAt = now, source = ThresholdSource.MANUAL),
            ),
            hidden.details.training?.history,
        )
    }

    private companion object {
        /** A space credential the client accepts: only `exp` is read, and this one is far off. */
        val credential: String =
            Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).let { b64 ->
                val header = b64.encode("""{"alg":"ES256K","typ":"atproto-space-credential+jwt"}""".encodeToByteArray())
                val payload = b64.encode("""{"exp":${Instant.parse("2100-01-01T00:00:00Z").epochSeconds}}""".encodeToByteArray())
                "$header.$payload.c2ln"
            }

        /** A real CIDv1, since the record MAC covers its binary form. */
        const val MEMBER_RECORD_CID = "bafyreidqz2dr7cr5h62etpb4hlhgkr6o6aw7y5h74sgzcjjsu4sl7w7fxe"
    }

    @Test
    fun profileOutcomeLoadsThenAnswers() = runTest {
        val outcomes = repository().profileOutcome(bob.value).toList()
        assertEquals(Outcome.Loading, outcomes.first())
        assertEquals(bob, assertIs<Outcome.Data<ProfileView>>(outcomes.last()).data.did)
    }

    @Test
    fun profileOutcomeKeepsTheXrpcErrorsName() = runTest {
        profileNotFound = true
        val error = assertIs<Outcome.Error>(repository().profileOutcome(bob.value).toList().last())
        assertEquals("ProfileNotFound", assertIs<DataError.Api>(error.cause).code)
    }

    @Test
    fun ownProfileOutcomeCarriesNeedsSignInOnTheAnswer() = runTest {
        scopeMissing = true
        val own = assertIs<Outcome.Data<OwnProfile>>(repository().ownProfileOutcome().toList().last()).data
        assertTrue(own.needsSignIn)
    }
}
