package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.activity.ActivityDefaults
import io.github.solcott.activitytracker.data.activity.ActivityExporter
import io.github.solcott.activitytracker.data.activity.ActivityManager
import io.github.solcott.activitytracker.data.activity.ActivityMoves
import io.github.solcott.activitytracker.data.activity.ActivityPlaces
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.ActivityZonesStore
import io.github.solcott.activitytracker.data.activity.BlueskyPostDelete
import io.github.solcott.activitytracker.data.activity.BlueskyPostOperation
import io.github.solcott.activitytracker.data.activity.CommentDeletes
import io.github.solcott.activitytracker.data.activity.FormyBulk
import io.github.solcott.activitytracker.data.activity.FormyMirror
import io.github.solcott.activitytracker.data.activity.FormySync
import io.github.solcott.activitytracker.data.activity.OutboxOperation
import io.github.solcott.activitytracker.data.activity.OutboxOperations
import io.github.solcott.activitytracker.data.activity.OutboxPacing
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.PdsActivityDevicesStore
import io.github.solcott.activitytracker.data.activity.PdsActivitySourceStore
import io.github.solcott.activitytracker.data.activity.PdsActivityStreamsStore
import io.github.solcott.activitytracker.data.activity.PdsActivityTrackStore
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.activity.RejectedChanges
import io.github.solcott.activitytracker.data.activity.RouteTrimmer
import io.github.solcott.activitytracker.data.activity.SelfRecordSaves
import io.github.solcott.activitytracker.data.activity.SharePrefsRepository
import io.github.solcott.activitytracker.data.clubs.ClubPrefsRepository
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.FeedItemEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedDiscards
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feed.fakeGetComments
import io.github.solcott.activitytracker.data.feedstate.InteractionSubject
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.feedstate.asSubject
import io.github.solcott.activitytracker.data.gear.GearCollections
import io.github.solcott.activitytracker.data.gear.GearDefaults
import io.github.solcott.activitytracker.data.gear.GearSaves
import io.github.solcott.activitytracker.data.goals.GoalSaves
import io.github.solcott.activitytracker.data.inbox.InboxSeenSaves
import io.github.solcott.activitytracker.data.profile.AiPreferenceRepository
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.profile.ProfileSaves
import io.github.solcott.activitytracker.data.profile.ProfileTrainingVisibility
import io.github.solcott.activitytracker.data.sport.RecentActivityTypes
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ActorGearItem
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetActivityInvite
import io.github.solcott.activitytracker.lexicon.app.GetActivityInvitees
import io.github.solcott.activitytracker.lexicon.app.GetActivityInvites
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.GetActorGear
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetAuthorPosts
import io.github.solcott.activitytracker.lexicon.app.GetBlocks
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.GetFollowers
import io.github.solcott.activitytracker.lexicon.app.GetFollows
import io.github.solcott.activitytracker.lexicon.app.GetGear
import io.github.solcott.activitytracker.lexicon.app.GetGearActivities
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.github.solcott.activitytracker.lexicon.app.GetMutes
import io.github.solcott.activitytracker.lexicon.app.GetQuotes
import io.github.solcott.activitytracker.lexicon.app.InviteView
import io.github.solcott.activitytracker.lexicon.app.InviteeView
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SearchActors
import io.github.solcott.activitytracker.lexicon.app.TrainingLoad
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.channels
import io.github.solcott.activitytracker.lexicon.app.mergeStreams
import io.github.solcott.activitytracker.lexicon.atproto.RepoErrors
import io.github.solcott.activitytracker.lexicon.atproto.Space
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.Headers
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.io.IOException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * A fake PDS and AppView for [did]'s session: her repo and each of her spaces as `place → collection/rkey → record`, every write in order,
 * and the AppView's answers. Shared by the data-layer tests of where records are stored.
 */
@Suppress("LargeClass") // One fake for every place a record can be stored, the AppView's answers and the repositories over them.
class FakeAthletePds(val did: Did = Did("did:plc:alice"), private val dispatcher: CoroutineDispatcher? = null) {
    val repo = "repo"

    /** Every place's records: [repo] or a tier, then `collection/rkey`. */
    val stored = mutableMapOf<String, MutableMap<String, JsonObject>>()

    /** Every write in order, as `"put|delete <place> <collection>/<rkey>"`. */
    val writes = mutableListOf<String>()

    /** Every request's method and, for a record read, `collection/rkey`: `"<path> <collection>/<rkey>"`. */
    val requests = mutableListOf<String>()
    val announced = mutableListOf<String>()
    val created = mutableListOf<String>()

    /** Spaces deleted with `deleteSpace`, by key, in order; a deleted space is gone until created again. */
    val deletedSpaces = mutableListOf<String>()

    /** Whether the athlete's space [skey] exists: created, or holding records, and not deleted since. */
    fun spaceExists(skey: String) = skey in created || skey in stored

    /** Collections in the repo that `describeRepo` lists besides those holding records, such as Bluesky's. */
    val otherRepoCollections = mutableListOf<String>()

    /** Collections `applyWrites` refuses deletes from, with a non-rate-limit error. */
    var failApplyWritesOf: String? = null

    /** The status `getSegment` and `getDiveSite` serve for each URI; one not listed is `NotFound`. */
    val statuses = mutableMapOf<String, String>()

    /** How many `applyWrites` calls to answer `429` before serving them again. */
    var applyWritesRateLimited = 0

    /** Fail space deletes, or space puts, while set; and every request to the PDS while [offline]. */
    var failSpaceDeletes = false
    var failSpacePuts = false

    /** Fail every put of this collection, wherever it goes, while set. */
    var failPutsOf: String? = null

    /**
     * Whether a record's CID follows its value, as a real PDS's does, so a compare and swap (`swapRecord`) sees another write; otherwise
     * every record reads `bafyrec`. A put whose `swapRecord` isn't the record's CID now is refused `InvalidSwap` either way.
     */
    var contentCids = false

    /** The CID [value] reads with ([contentCids]). */
    fun cidOf(value: JsonObject?): String =
        if (contentCids && value != null) "bafyrei${value.toString().hashCode().toUInt()}" else "bafyrecx"

    /**
     * The status [failPutsOf]'s puts get: 400 (`InvalidRecord`) refuses them for good, 403 for a scope the session lacks
     * (`ScopeMissingError`, auth/permission-sets), a 5xx or 429 is worth retrying.
     */
    var failPutsStatus = HttpStatusCode.BadRequest
    var offline = false

    /** Every request to the PDS fails as a dropped connection would, while set. */
    var pdsUnreachable = false

    /** Every request to the AppView fails as a dropped connection would, while set. */
    var appViewOffline = false

    /**
     * What the AppView serves: `getActivity` the activity, `getComments` its comments, oldest first, as threads (in pages of the asked
     * limit of threads, each with its first three replies; a `root`'s replies a page at a time; or those of the asked `uris`); NotFound
     * while null. A comment naming a root is a reply in that thread, and a thread with no top-level comment listed is a placeholder.
     */
    var served: GetActivity.Output? = null

    /** Further activities `getActivity` serves, by URI, when [served] isn't the one asked for. */
    val servedActivities = mutableMapOf<String, ActivityView>()

    /** What the AppView's `getAuthorPosts` serves, by actor, in one page; none for any other. */
    val authorPostsServed = mutableMapOf<String, List<PostView>>()

    /** What the AppView's `getQuotes` serves, by quoted post URI, in one page; `NotFound` for any other. */
    val quotesServed = mutableMapOf<String, List<PostView>>()

    /** What the AppView's `getMentionSuggestions` answers a call's parameters, `NotFound` for null, and each call's, in order. */
    var mentionSuggestions: (Map<String, List<String>>) -> GetMentionSuggestions.Output? = { null }
    val suggestionsAsked = mutableListOf<Map<String, List<String>>>()

    /** What the AppView's `getProfile` serves, by DID; `ProfileNotFound` for any other. */
    val profiles = mutableMapOf<String, ProfileView>()

    /** What the AppView's `getBlocks` and `getMutes` serve, in one page. */
    var blocks: List<GetBlocks.BlockView> = emptyList()
    var mutes: List<ProfileViewBasic> = emptyList()

    /** What the AppView's `getFollowers`, `getFollows` and `searchActors` serve, in one page; their subject is the actor asked about. */
    var followers: List<ProfileViewBasic> = emptyList()
    var follows: List<ProfileViewBasic> = emptyList()
    var searched: List<ProfileViewBasic> = emptyList()

    /** What the AppView's invite queries serve (feed/activity-invites): the caller's inbox, one invite by URI, and invitees. */
    var invitesServed: List<InviteView> = emptyList()
    val inviteServed = mutableMapOf<String, GetActivityInvite.Output>()
    var inviteesServed: List<InviteeView> = emptyList()

    /** Every request to the AppView answers with a server error, while set. */
    var appViewFailing = false

    /** What the AppView's `getGear` serves, by item URI; NotFound for any other. */
    val gearUsage = mutableMapOf<String, GetGear.Output>()

    /** What the AppView's `getActorGear` serves for any actor, in pages of the asked limit. */
    var actorGear: List<ActorGearItem> = emptyList()

    /** What the AppView's `getGearActivities` serves, by item URI, in pages of the asked limit; NotFound for any other. */
    val gearActivities = mutableMapOf<String, List<ActivityView>>()

    /** Each gear usage query's path and query string, in order. */
    val gearQueries = mutableListOf<String>()

    /** What the AppView's `getAuthorActivities` serves, in one page; an error while null. */
    var authorActivities: List<ActivityView>? = emptyList()

    /** Fail every read of this `collection/rkey`, while set. */
    var failReadsOf: String? = null

    /** Called with each record put, as `collection/rkey`, after it's stored. */
    /** Canned AppView answers by NSID, as JSON, for queries with no fake of their own; each query's path and query is in [appViewAsked]. */
    val appViewAnswers = mutableMapOf<String, String>()
    val appViewAsked = mutableListOf<String>()

    /** AppView methods the session's permission set was signed in without: the PDS mints no service auth for them (`ScopeMissingError`). */
    val methodsNotGranted = mutableSetOf<String>()

    var onPut: ((key: String, record: JsonObject) -> Unit)? = null

    /** The `uris` of each `getComments` lookup, in order. */
    val lookups = mutableListOf<List<String>>()

    /** The charts visibility the AppView serves for each activity rkey; absent for none. */
    val streamsVisibility = mutableMapOf<String, String>()

    /** The streams the AppView serves for each activity rkey in [streamsVisibility]; a single sample at 0 when absent. */
    val streamsData = mutableMapOf<String, ActivityStreamData>()

    /** The training load the AppView serves with each activity rkey's streams; absent for none. */
    val streamsLoad = mutableMapOf<String, TrainingLoad>()

    /** Fail every `getActivityStreams` while set. */
    var failStreams = false

    /** Whether every blob [json] names carries the type it's stored under; one the fake never stored passes. */
    private fun namesStoredTypes(json: JsonElement): Boolean =
        when (json) {
            is JsonObject -> {
                val cid = ((json["ref"] as? JsonObject)?.get("\$link") as? JsonPrimitive)?.content
                val named = (json["mimeType"] as? JsonPrimitive)?.content
                (named == null || blobTypes[cid].let { it == null || it == named }) && json.values.all(::namesStoredTypes)
            }
            is JsonArray -> json.all(::namesStoredTypes)
            else -> true
        }

    /** Uploaded blobs by CID. */
    val blobs = mutableMapOf<String, ByteArray>()

    /**
     * The type each uploaded blob is stored under, by CID ([storedBlobType]): a record naming it by another is refused, as the PDS does.
     */
    private val blobTypes = mutableMapOf<String, String>()

    /** How many `uploadBlob` calls there were. */
    var uploads = 0

    /** Refuse uploads larger than this many bytes with `413 PayloadTooLarge`, while set. */
    var blobUploadLimit: Int? = null

    /**
     * Whether the PDS serves Spaces. The app's probe (`getSpace` without its `space`) gets the lexicon refusal a PDS with Spaces answers,
     * else 501 `MethodNotImplemented` as from the AppView a PDS without them forwards it to.
     */
    var spacesSupported = true

    /**
     * The PDS's write limit while set: puts and deletes cost [FakeRateLimit.putCost] and [FakeRateLimit.deleteCost], blob uploads 1. Each
     * answer states it in `RateLimit-*` headers, and a write over it gets a 429 with `Retry-After`, as the real PDS does.
     */
    var rateLimit: FakeRateLimit? = null

    /** Runs before each PDS request is answered, with its path, while set: a test acts mid-upload from it. */
    var onRequest: (suspend (String) -> Unit)? = null

    /** How many writes the PDS answered 429. */
    var rateLimited = 0

    /** The spaces probe (`getSpace` without its `space`) answers with a server error, or fails as a dropped connection would, while set. */
    var spacesProbeFailing = false
    var spacesProbeUnreachable = false

    val http =
        HttpClient(
            MockEngine(
                MockEngineConfig()
                    .apply { this@FakeAthletePds.dispatcher?.let { dispatcher = it } }
                    .apply {
                        addHandler { request ->
                            if (pdsUnreachable && request.url.host == "pds.test") throw IOException("Connection refused")
                            if (offline && request.url.host == "pds.test")
                                return@addHandler error("InternalServerError", HttpStatusCode.InternalServerError)
                            if (appViewOffline && request.url.host != "pds.test") throw IOException("Connection refused")
                            if (appViewFailing && request.url.host != "pds.test")
                                return@addHandler error("InternalServerError", HttpStatusCode.InternalServerError)
                            val path = request.url.encodedPath
                            requests += "$path ${request.url.parameters["collection"]}/${request.url.parameters["rkey"]}"
                            onRequest?.invoke(path)
                            val limit = rateLimit
                            val cost = limit?.costOf(path) ?: 0
                            if (limit != null && cost > 0 && !limit.consume(cost)) {
                                rateLimited++
                                return@addHandler respond(
                                    """{"error":"RateLimitExceeded","message":"Rate Limit Exceeded"}""",
                                    HttpStatusCode.TooManyRequests,
                                    limit.headers(retryAfter = true),
                                )
                            }
                            val limitHeaders = if (cost > 0) limit?.headers() else null
                            missingScope(path, request)?.let {
                                return@addHandler spacesProbe(
                                    HttpStatusCode.Forbidden,
                                    "ScopeMissingError",
                                    """Missing required scope \"$it\"""",
                                )
                            }
                            when {
                                path == "/xrpc/com.atproto.server.getServiceAuth" -> {
                                    // The athlete set must name every AppView method a session calls (auth/permission-sets).
                                    val lxm = request.url.parameters["lxm"].orEmpty()
                                    if (lxm in methodsNotGranted)
                                        return@addHandler spacesProbe(
                                            HttpStatusCode.Forbidden,
                                            "ScopeMissingError",
                                            """Missing required scope \"rpc:$lxm\"""",
                                        )
                                    check(!lxm.startsWith("${Nsid.NAMESPACE}.") || lxm in AppScopes.ATHLETE_APPVIEW_METHODS) {
                                        "$lxm is missing from AppScopes.ATHLETE_APPVIEW_METHODS"
                                    }
                                    json("""{"token":"service-jwt"}""")
                                }
                                path == "/xrpc/com.atproto.server.describeServer" ->
                                    json("""{"did":"did:web:pds.test","availableUserDomains":[".test"]}""")
                                path == "/xrpc/com.atproto.space.getSpace" && request.url.parameters["space"] == null -> {
                                    if (spacesProbeUnreachable) throw IOException("Connection refused")
                                    when {
                                        spacesProbeFailing -> error("InternalServerError", HttpStatusCode.InternalServerError)
                                        spacesSupported ->
                                            spacesProbe(
                                                HttpStatusCode.BadRequest,
                                                "InvalidRequest",
                                                "${Space.GetSpace.INVALID_PARAMS}: Missing required key",
                                            )
                                        else -> spacesProbe(HttpStatusCode.NotImplemented, "MethodNotImplemented", "Method Not Implemented")
                                    }
                                }
                                path == "/.well-known/did.json" ->
                                    json(
                                        """{"id":"did:web:appview.test","service":[
                               {"id":"#activitytracker_space","type":"AtprotoSpaceService","serviceEndpoint":"http://appview.test"}]}""",
                                    )
                                path == "/xrpc/com.atproto.repo.uploadBlob" -> {
                                    val bytes = (request.body as OutgoingContent.ByteArrayContent).bytes()
                                    uploads++
                                    if (bytes.size > (blobUploadLimit ?: Int.MAX_VALUE))
                                        return@addHandler error("PayloadTooLarge", HttpStatusCode.PayloadTooLarge)
                                    // Every blob gets a CID from its content, so each reads back ([blobs]); all start with "bafyblob".
                                    val cid =
                                        when {
                                            bytes.decodeToString().startsWith("<?xml") -> "bafyblobgpx${bytes.contentHashCode().toUInt()}"
                                            bytes.size >= 2 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte() ->
                                                "bafyblobgz${bytes.contentHashCode().toUInt()}"
                                            else -> "bafyblob${bytes.contentHashCode().toUInt()}"
                                        }
                                    blobs[cid] = bytes
                                    val mimeType = storedBlobType(request.body)
                                    blobTypes[cid] = mimeType
                                    json(
                                        $$"""{"blob":{"$type":"blob","ref":{"$link":"$$cid"},""" +
                                            $$""""mimeType":"$$mimeType",""" +
                                            $$""""size":$${bytes.size}}}""",
                                        limitHeaders,
                                    )
                                }
                                path == "/xrpc/com.atproto.sync.getBlob" ->
                                    blobs[request.url.parameters["cid"]]?.let {
                                        respond(it, headers = headersOf("Content-Type", "application/json"))
                                    } ?: error("BlobNotFound")
                                path == "/xrpc/com.atproto.space.getBlob" ->
                                    blobs[request.url.parameters["cid"]]?.let {
                                        respond(it, headers = headersOf("Content-Type", "application/gpx+xml"))
                                    } ?: error("BlobNotFound")
                                path == "/xrpc/com.atproto.space.getSpace" -> {
                                    val tier = request.url.parameters["space"].orEmpty().substringAfterLast('/')
                                    if (!spaceExists(tier)) return@addHandler error(SpaceErrors.SPACE_NOT_FOUND)
                                    json(
                                        """{"space":"at:space/$did/${Nsid.SPACE_ATHLETE}/$tier",""" +
                                            """"policy":{"${'$'}type":"com.atproto.managedspace.policy",""" +
                                            """"managingApp":"did:web:appview.test#activitytracker_space"}}""",
                                    )
                                }
                                path == "/xrpc/com.atproto.space.deleteSpace" -> {
                                    val tier = body(request).getValue("space").jsonPrimitive.content.substringAfterLast('/')
                                    if (!spaceExists(tier) && tier !in deletedSpaces) return@addHandler error(SpaceErrors.SPACE_NOT_FOUND)
                                    created.removeAll { it == tier }
                                    stored.remove(tier)
                                    if (tier !in deletedSpaces) deletedSpaces += tier
                                    writes += "deleteSpace $tier"
                                    json("{}")
                                }
                                path == "/xrpc/${Nsid.FEED_GET_SEGMENT}" || path == "/xrpc/${Nsid.FEED_GET_SITE}" -> {
                                    val uri = request.url.parameters["uri"].orEmpty()
                                    val status = statuses[uri] ?: return@addHandler error("NotFound")
                                    val creator = """{"did":"$did","handle":"alice.test"}"""
                                    val created = """"createdAt":"2026-10-01T00:00:00Z""""
                                    json(
                                        if (path.endsWith("getSegment"))
                                            """{"segment":{"uri":"$uri","cid":"bafysegx","creator":$creator,"distanceMeters":1000,""" +
                                                """"status":"$status","record":{"name":"Hill","sport":"run",""" +
                                                """"line":"_p~iF~ps|U_ulLnnqC",""" +
                                                """"source":"athlete","license":"CC0-1.0",$created}}}"""
                                        else
                                            """{"site":{"uri":"$uri","cid":"bafysite","creator":$creator,"status":"$status",""" +
                                                """"kind":"dive",""" +
                                                """"record":{"kind":"dive","name":"Blue Hole","lat":0,"lng":0,"radius":100,""" +
                                                """"source":"athlete",""" +
                                                """"license":"CC0-1.0",$created}}}""",
                                    )
                                }
                                path == "/xrpc/com.atproto.repo.describeRepo" -> {
                                    val collections =
                                        (stored[repo].orEmpty().keys.map { it.substringBefore('/') } + otherRepoCollections)
                                            .distinct()
                                            .sorted()
                                    val listed = collections.joinToString(",") { "\"$it\"" }
                                    json("""{"handle":"alice.test","did":"$did","collections":[$listed]}""")
                                }
                                path == "/xrpc/com.atproto.repo.applyWrites" -> {
                                    val input = body(request)
                                    val ops = input.getValue("writes").jsonArray.map { it.jsonObject }
                                    if (applyWritesRateLimited > 0) {
                                        applyWritesRateLimited--
                                        return@addHandler error("RateLimitExceeded", HttpStatusCode.TooManyRequests)
                                    }
                                    if (ops.any { it.getValue("collection").jsonPrimitive.content == failApplyWritesOf })
                                        return@addHandler error("InvalidRequest")
                                    for (op in ops) {
                                        val key =
                                            "${op.getValue("collection").jsonPrimitive.content}/${op.getValue("rkey").jsonPrimitive.content}"
                                        val value = op["value"]?.jsonObject
                                        if (value == null) {
                                            stored[repo]?.remove(key)
                                            writes += "delete $repo $key"
                                        } else {
                                            stored.getOrPut(repo) { mutableMapOf() }[key] = value
                                            writes += "put $repo $key"
                                        }
                                    }
                                    json("{}", limitHeaders)
                                }
                                path == "/xrpc/com.atproto.space.createSpace" -> {
                                    val tier = body(request).getValue("skey").jsonPrimitive.content
                                    deletedSpaces.remove(tier)
                                    created += tier
                                    json("""{"space":"at:space/$did/${Nsid.SPACE_ATHLETE}/$tier"}""")
                                }
                                path == "/xrpc/${Nsid.SPACE_NOTIFY_SPACE}" -> {
                                    announced += body(request).getValue("space").jsonPrimitive.content.substringAfterLast('/')
                                    json("{}")
                                }
                                path == "/xrpc/com.atproto.repo.putRecord" ||
                                    path == "/xrpc/com.atproto.repo.createRecord" ||
                                    path == "/xrpc/com.atproto.space.putRecord" -> {
                                    val input = body(request)
                                    val written = input.getValue("collection").jsonPrimitive.content
                                    // A create refuses an rkey already taken.
                                    val taken = "$written/${input["rkey"]?.jsonPrimitive?.contentOrNull}" in stored[repo].orEmpty()
                                    if (path == "/xrpc/com.atproto.repo.createRecord" && taken)
                                        return@addHandler error("InternalServerError", HttpStatusCode.InternalServerError)
                                    val place = placeOf(input)
                                    if (place != repo && failSpacePuts)
                                        return@addHandler error("ServiceUnavailable", HttpStatusCode.ServiceUnavailable)
                                    if (input.getValue("collection").jsonPrimitive.content == failPutsOf) {
                                        if (failPutsStatus == HttpStatusCode.Forbidden) {
                                            val scope = "repo:$failPutsOf?action=create"
                                            return@addHandler spacesProbe(
                                                failPutsStatus,
                                                "ScopeMissingError",
                                                """Missing required scope \"$scope\"""",
                                            )
                                        }
                                        val name = if (failPutsStatus == HttpStatusCode.BadRequest) "InvalidRecord" else "Failure"
                                        return@addHandler error(name, failPutsStatus)
                                    }
                                    // An original names its blob by CID; the PDS refuses one it doesn't hold (never uploaded, or
                                    // reclaimed).
                                    val source =
                                        input.getValue("record").jsonObject.takeIf {
                                            input["collection"]?.jsonPrimitive?.content == Nsid.FEED_ACTIVITY_SOURCE
                                        }
                                    val sourceCid =
                                        source?.get("file")?.jsonObject?.get("ref")?.jsonObject?.get("\$link")?.jsonPrimitive?.content
                                    if (source != null && sourceCid !in blobs) return@addHandler error("BlobNotFound")
                                    if (!namesStoredTypes(input.getValue("record"))) return@addHandler error("InvalidMimeType")
                                    val key =
                                        "${input.getValue("collection").jsonPrimitive.content}/${input.getValue("rkey").jsonPrimitive.content}"
                                    val swap = input["swapRecord"]?.jsonPrimitive?.contentOrNull
                                    if (swap != null && swap != cidOf(stored[place]?.get(key)))
                                        return@addHandler error(RepoErrors.INVALID_SWAP)
                                    val record = input.getValue("record").jsonObject
                                    stored.getOrPut(place) { mutableMapOf() }[key] = record
                                    writes += "put $place $key"
                                    onPut?.invoke(key, record)
                                    json("""{"uri":"at://$did/x/y","cid":"${cidOf(record)}"}""", limitHeaders)
                                }
                                path == "/xrpc/com.atproto.repo.deleteRecord" || path == "/xrpc/com.atproto.space.deleteRecord" -> {
                                    val input = body(request)
                                    val place = placeOf(input)
                                    if (place != repo && failSpaceDeletes)
                                        return@addHandler error("InternalServerError", HttpStatusCode.InternalServerError)
                                    val key =
                                        "${input.getValue("collection").jsonPrimitive.content}/${input.getValue("rkey").jsonPrimitive.content}"
                                    if (place != repo && place !in stored && place !in created)
                                        return@addHandler error(SpaceErrors.SPACE_NOT_FOUND)
                                    stored[place]?.remove(key)
                                    writes += "delete $place $key"
                                    json("{}", limitHeaders)
                                }
                                path == "/xrpc/com.atproto.repo.getRecord" || path == "/xrpc/com.atproto.space.getRecord" -> {
                                    val params = request.url.parameters
                                    val place = params["space"]?.substringAfterLast('/') ?: repo
                                    val key = "${params["collection"]}/${params["rkey"]}"
                                    if (key == failReadsOf)
                                        return@addHandler error("InternalServerError", HttpStatusCode.InternalServerError)
                                    val value = stored[place]?.get(key) ?: return@addHandler error("RecordNotFound")
                                    json("""{"uri":"at://$did/$key","cid":"${cidOf(value)}","value":$value}""")
                                }
                                path == "/xrpc/com.atproto.repo.listRecords" || path == "/xrpc/com.atproto.space.listRecords" -> {
                                    val params = request.url.parameters
                                    val place = params["space"]?.substringAfterLast('/') ?: repo
                                    // A space's listing without a collection lists every collection, as the PDS's does.
                                    val collection = params["collection"]
                                    // A cursor that isn't one of ours (below) is an rkey, as the PDS's are: only keys below it follow.
                                    val below = params["cursor"]?.takeIf { it.toIntOrNull() == null }
                                    val records =
                                        stored[place]
                                            .orEmpty()
                                            .filterKeys { collection == null || it.startsWith("$collection/") }
                                            .filterKeys { below == null || it.substringAfter('/') < below }
                                            .map { (key, value) ->
                                                val rkey = key.substringAfter('/')
                                                val of = key.substringBefore('/')
                                                if (place == repo) """{"uri":"at://$did/$key","cid":"bafyrecx","value":$value}"""
                                                else """{"collection":"$of","rkey":"$rkey","cid":"bafyrecx","value":$value}"""
                                            }
                                    // Pages by position when asked for a limit, the cursor the next record's index.
                                    val from = params["cursor"]?.toIntOrNull() ?: 0
                                    val limit = params["limit"]?.toInt() ?: records.size
                                    val page = records.drop(from).take(limit)
                                    val next = (from + page.size).takeIf { it < records.size }?.let { ""","cursor":"$it"""" }.orEmpty()
                                    json("""{"records":[${page.joinToString(",")}]$next}""")
                                }
                                path == "/xrpc/${Nsid.FEED_GET_AUTHOR_ACTIVITIES}" ->
                                    authorActivities?.let {
                                        json(AtJson.encodeToString(GetAuthorActivities.Output.serializer(), GetAuthorActivities.Output(it)))
                                    } ?: error("InternalServerError", HttpStatusCode.InternalServerError)
                                path.removePrefix("/xrpc/") in appViewAnswers -> {
                                    appViewAsked += request.url.encodedPathAndQuery
                                    json(appViewAnswers.getValue(path.removePrefix("/xrpc/")))
                                }
                                path == "/xrpc/${Nsid.GEAR_GET_GEAR}" -> {
                                    gearQueries += request.url.encodedPathAndQuery
                                    gearUsage[request.url.parameters["uri"]]?.let {
                                        json(AtJson.encodeToString(GetGear.Output.serializer(), it))
                                    } ?: error("NotFound")
                                }
                                path == "/xrpc/${Nsid.GEAR_GET_ACTOR_GEAR}" -> {
                                    gearQueries += request.url.encodedPathAndQuery
                                    val (items, cursor) =
                                        fakePage(actorGear, request.url.parameters["cursor"], request.url.parameters["limit"])
                                    json(
                                        AtJson.encodeToString(
                                            GetActorGear.Output.serializer(),
                                            GetActorGear.Output(items, cursor = cursor),
                                        ),
                                    )
                                }
                                path == "/xrpc/${Nsid.GEAR_GET_GEAR_ACTIVITIES}" -> {
                                    gearQueries += request.url.encodedPathAndQuery
                                    val all = gearActivities[request.url.parameters["uri"]] ?: return@addHandler error("NotFound")
                                    val (activities, cursor) =
                                        fakePage(all, request.url.parameters["cursor"], request.url.parameters["limit"])
                                    json(
                                        AtJson.encodeToString(
                                            GetGearActivities.Output.serializer(),
                                            GetGearActivities.Output(activities, cursor = cursor),
                                        ),
                                    )
                                }
                                path == "/xrpc/${Nsid.ACTOR_GET_PROFILE}" ->
                                    profiles[request.url.parameters["actor"]]?.let {
                                        json(AtJson.encodeToString(ProfileView.serializer(), it))
                                    } ?: error("ProfileNotFound")
                                path == "/xrpc/${Nsid.GRAPH_GET_BLOCKS}" ->
                                    json(AtJson.encodeToString(GetBlocks.Output.serializer(), GetBlocks.Output(blocks)))
                                path == "/xrpc/${Nsid.GRAPH_GET_MUTES}" ->
                                    json(AtJson.encodeToString(GetMutes.Output.serializer(), GetMutes.Output(mutes)))
                                path == "/xrpc/${Nsid.GRAPH_GET_FOLLOWERS}" -> {
                                    val subject =
                                        ProfileViewBasic(did = Did(request.url.parameters["actor"]!!), handle = Handle("subject.test"))
                                    val output = GetFollowers.Output(subject, followers = followers)
                                    json(AtJson.encodeToString(GetFollowers.Output.serializer(), output))
                                }
                                path == "/xrpc/${Nsid.GRAPH_GET_FOLLOWS}" -> {
                                    val subject =
                                        ProfileViewBasic(did = Did(request.url.parameters["actor"]!!), handle = Handle("subject.test"))
                                    val output = GetFollows.Output(subject, follows = follows)
                                    json(AtJson.encodeToString(GetFollows.Output.serializer(), output))
                                }
                                path == "/xrpc/${Nsid.FEED_GET_ACTIVITY_INVITES}" ->
                                    json(
                                        AtJson.encodeToString(
                                            GetActivityInvites.Output.serializer(),
                                            GetActivityInvites.Output(invitesServed),
                                        ),
                                    )
                                path == "/xrpc/${Nsid.FEED_GET_ACTIVITY_INVITE}" ->
                                    inviteServed[request.url.parameters["uri"]]?.let {
                                        json(AtJson.encodeToString(GetActivityInvite.Output.serializer(), it))
                                    } ?: error("NotFound")
                                path == "/xrpc/${Nsid.FEED_GET_ACTIVITY_INVITEES}" ->
                                    json(
                                        AtJson.encodeToString(
                                            GetActivityInvitees.Output.serializer(),
                                            GetActivityInvitees.Output(inviteesServed),
                                        ),
                                    )
                                path == "/xrpc/${Nsid.ACTOR_SEARCH_ACTORS}" ->
                                    json(AtJson.encodeToString(SearchActors.Output.serializer(), SearchActors.Output(searched)))
                                path == "/xrpc/${Nsid.FEED_GET_ACTIVITY}" ->
                                    (servedActivities[request.url.parameters["uri"]] ?: served?.activity)?.let {
                                        json(AtJson.encodeToString(GetActivity.Output.serializer(), GetActivity.Output(it)))
                                    } ?: error("NotFound")
                                path == "/xrpc/${Nsid.FEED_GET_MENTION_SUGGESTIONS}" -> {
                                    val asked = request.url.parameters.entries().associate { it.key to it.value }
                                    suggestionsAsked += asked
                                    mentionSuggestions(asked)?.let {
                                        json(AtJson.encodeToString(GetMentionSuggestions.Output.serializer(), it))
                                    } ?: error("NotFound")
                                }
                                path == "/xrpc/${Nsid.FEED_GET_COMMENTS}" -> {
                                    val output = served ?: return@addHandler error("NotFound")
                                    val params = request.url.parameters
                                    val uris = params.getAll("uris")
                                    if (uris != null) lookups += uris
                                    val page =
                                        fakeGetComments(
                                            output.activity.uri,
                                            output.comments,
                                            uris,
                                            params["root"],
                                            params["cursor"],
                                            params["limit"]?.toInt(),
                                        )
                                    json(AtJson.encodeToString(GetComments.Output.serializer(), page))
                                }
                                path == "/xrpc/${Nsid.FEED_GET_ACTIVITY_STREAMS}" -> {
                                    if (failStreams) return@addHandler error("InternalServerError", HttpStatusCode.InternalServerError)
                                    val uri = AtUri(request.url.parameters["uri"]!!)
                                    val visibility =
                                        streamsVisibility[uri.rkey]
                                            ?: return@addHandler servedFromStored(uri)?.let {
                                                json(AtJson.encodeToString(GetActivityStreams.Output.serializer(), it))
                                            } ?: error("NotFound")
                                    json(
                                        AtJson.encodeToString(
                                            GetActivityStreams.Output.serializer(),
                                            GetActivityStreams.Output(
                                                uri,
                                                visibility = visibility,
                                                channels = emptyList(),
                                                data = streamsData[uri.rkey] ?: ActivityStreamData(time = listOf(0)),
                                                trainingLoad = streamsLoad[uri.rkey],
                                            ),
                                        ),
                                    )
                                }
                                path == "/xrpc/${Nsid.FEED_GET_AUTHOR_POSTS}" -> {
                                    val posts = authorPostsServed[request.url.parameters["actor"]].orEmpty()
                                    json(AtJson.encodeToString(GetAuthorPosts.Output.serializer(), GetAuthorPosts.Output(posts)))
                                }
                                path == "/xrpc/${Nsid.FEED_GET_QUOTES}" -> {
                                    val posts = quotesServed[request.url.parameters["uri"]] ?: return@addHandler error("NotFound")
                                    json(AtJson.encodeToString(GetQuotes.Output.serializer(), GetQuotes.Output(posts)))
                                }
                                else -> respond("", HttpStatusCode.NotFound)
                            }
                        }
                    },
            ),
        ) {
            expectSuccess = false
        }

    /**
     * What the AppView serves the athlete of [uri]'s streams when the test set none ([streamsVisibility]): every place's streams record,
     * merged widest first, as the real one does for their owner.
     */
    private fun servedFromStored(uri: AtUri): GetActivityStreams.Output? {
        val parts = placesWidestFirst.mapNotNull { tier ->
            val record = stored[tier]?.get("${Nsid.FEED_ACTIVITY_STREAMS}/${uri.rkey}") ?: return@mapNotNull null
            val cid = record["data"]?.jsonObject?.get("ref")?.jsonObject?.get("\$link")?.jsonPrimitive?.content
            val bytes = blobs[cid] ?: return@mapNotNull null
            tier to AtJson.decodeFromString(ActivityStreamData.serializer(), bytes.decodeToString())
        }
        val data = mergeStreams(parts.map { it.second }) ?: return null
        val tier = { t: String -> if (t == repo) Visibility.PUBLIC else t }
        return GetActivityStreams.Output(
            uri,
            visibility = tier(parts.first().first),
            channels = data.channels,
            data = data,
            trainingLoad = streamsLoad[uri.rkey],
            parts = parts.map { (t, d) -> GetActivityStreams.StreamsPart(tier(t), channels = d.channels) },
        )
    }

    /** The athlete's tier as a place by its key; any other space (a club's discussion space) by its whole URI; else the [repo]. */
    private fun placeOf(input: JsonObject) =
        input["space"]?.jsonPrimitive?.content?.let { if ("/${Nsid.SPACE_ATHLETE}/" in it) it.substringAfterLast('/') else it } ?: repo

    private fun body(request: HttpRequestData): JsonObject =
        AtJson.parseToJsonElement((request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()).jsonObject

    private fun MockRequestHandleScope.json(body: String, extra: Headers? = null) =
        respond(
            body,
            headers =
                Headers.build {
                    append("Content-Type", "application/json")
                    extra?.let { appendAll(it) }
                },
        )

    /** A page of [all] after an index [cursor], [limit] long (30 by default), and the next page's cursor when there's more. */
    private fun <T> fakePage(all: List<T>, cursor: String?, limit: String?): Pair<List<T>, String?> {
        val from = cursor?.toInt() ?: 0
        val to = minOf(all.size, from + (limit?.toInt() ?: Paging.DEFAULT_LIMIT))
        return all.subList(from, to) to to.takeIf { it < all.size }?.toString()
    }

    private fun MockRequestHandleScope.error(name: String, status: HttpStatusCode = HttpStatusCode.BadRequest) =
        respond("""{"error":"$name"}""", status, headersOf("Content-Type", "application/json"))

    private fun MockRequestHandleScope.spacesProbe(status: HttpStatusCode, name: String, message: String) =
        respond("""{"error":"$name","message":"$message"}""", status, headersOf("Content-Type", "application/json"))

    /** Every place, widest first, as [stored] names them. */
    private val placesWidestFirst = listOf(repo, Visibility.FOLLOWERS, Visibility.MUTUALS, Visibility.SELF)

    /** The places holding [collection]/[rkey] now. */
    fun placesOf(collection: String, rkey: String): Set<String> = stored.filterValues { "$collection/$rkey" in it }.keys

    @Suppress("LongParameterList") // What each test reaches for.
    class Session(
        val db: AppDatabase,
        val clients: SessionClients,
        val feed: FeedRepository,
        val activities: ActivityRepository,
        val manager: ActivityManager,
        val streams: PdsActivityStreamsStore,
        val tracks: PdsActivityTrackStore,
        val sources: PdsActivitySourceStore,
        val devices: PdsActivityDevicesStore,
        val defaults: ActivityDefaults,
        val zones: ActivityZonesStore,
        val privacy: PrivacyZones,
        val routes: RouteTrimmer,
        val exporter: ActivityExporter,
        val blocks: BlockRepository,
        val rejected: RejectedChanges,
        val outbox: OutboxProcessor,
        /** Gear saves and deletes, which [outbox] runs (gear/gear-items). */
        val gearSaves: GearSaves,
        /** Profile saves, which [outbox] runs (profile/private-details). */
        val profileSaves: ProfileSaves,
        /** Gear defaults and links, whose changes [outbox] runs (gear/activity-gear). */
        val gearDefaults: GearDefaults,
        /** Gear collections, whose changes [outbox] runs (gear/gear-collections). */
        val gearCollections: GearCollections,
        /** Goal changes, which [outbox] runs (goals/goal-records). */
        val goalSaves: GoalSaves,
        /** Saves of the one-record settings in `self`, which [outbox] runs (data/outbox). */
        val selfRecords: SelfRecordSaves,
        /** The for-my records' queue (feed/formy-mirror), whose operations [outbox] runs. */
        val formy: FormyMirror,
        /** Whether the athlete shares with other apps (feed/formy-mirror). */
        val sharePrefs: SharePrefsRepository,
        /** The athlete's AI preference records (profile/ai-preference), sent by [outbox]. */
        val aiPreferences: AiPreferenceRepository,
        /** How far the Inbox was read (graph/inbox-updates), which [outbox] sends. */
        val inboxSeen: InboxSeenSaves,
        /** Posts to Bluesky (feed/bluesky-cross-post), which [outbox] runs. */
        val blueskyPosts: BlueskyPostOperation,
        /** Deletes of those posts, which [outbox] runs. */
        val blueskyDeletes: BlueskyPostDelete,
        /** Deletes of the athlete's comments, each held for a while first (feed/comments). */
        val commentDeletes: CommentDeletes,
    ) {
        /** Deletes [comment] on [subject] and ends its hold, so it's queued and sent. */
        suspend fun deleteComment(subject: InteractionSubject, comment: AtUri, hidden: Boolean = false) {
            commentDeletes.delete(subject, comment, hidden)
            commentDeletes.queueHeld(all = true)
        }

        suspend fun deleteComment(activity: ActivityView, comment: AtUri, hidden: Boolean = false) =
            deleteComment(activity.asSubject(), comment, hidden)

        /** A profile repository whose saves [outbox] sends. */
        fun profiles(clock: Clock = Clock.System) = ProfileRepository(clients, clock, Logger, profileSaves)
    }

    private val narrowestScope = AppScopes.athlete("did:web:appview.test", permissionSets = true)
    private var grant = GrantedWrites(narrowestScope, did.value)

    /** Allows the writes [scope] covers, for a test about another sign-in than the narrowest, the one with the permission sets. */
    fun signedInWith(scope: String) {
        grant = GrantedWrites(scope, did.value)
    }

    /**
     * The scope a write lacks, as the PDS checks it, by its kind (auth/permission-sets): against the narrowest sign-in even when the
     * session carries [AppScopes.DEFAULT_SCOPE], whose `transition:generic` would hide a write a deployment with the sets refuses.
     */
    private fun missingScope(path: String, request: HttpRequestData): String? {
        val method = path.removePrefix("/xrpc/")
        return if (request.method == HttpMethod.Post && method in RECORD_WRITES) grant.missingFor(method, body(request)) else null
    }

    suspend fun session(scope: String? = null, pacing: OutboxPacing = OutboxPacing(), clock: Clock = Clock.System): Session {
        signedInWith(scope ?: narrowestScope)
        val (db, _, clients) =
            signedInTestSession(
                http,
                did = did,
                scope = scope ?: AppScopes.DEFAULT_SCOPE,
                pacing = pacing,
                clock = clock,
                queryContext = dispatcher,
            )
        return athleteSession(db, clients, clock)
    }

    companion object {
        private val RECORD_WRITES =
            listOf("repo.putRecord", "repo.createRecord", "repo.deleteRecord", "repo.applyWrites", "space.putRecord", "space.deleteRecord")
                .map { "com.atproto.$it" }

        /** Every store a test reaches for, over [clients]: the fake's, or a live account's (feed/formy-mirror's live test). */
        @Suppress("LongMethod") // Builds every store a test reaches for.
        suspend fun athleteSession(db: AppDatabase, clients: SessionClients, clock: Clock = Clock.System): Session {
            // The operation kinds the outbox runs, each added once it's built.
            val kinds = mutableListOf<OutboxOperation>()
            val outbox = OutboxProcessor(db, clients, Logger, clock, OutboxOperations.of { kinds })
            val likes = LocalLikes()
            val feed = FeedRepository(db, clients, likes, Logger)
            val gearSaves = GearSaves(db, clients, feed.state, Clock.System).also { kinds += it }
            val writer = OutboxWriter(db, clients, Clock.System)
            val zones = ActivityZonesStore(db, writer, clients, Clock.System, Logger, ProfileTrainingVisibility(db, clients, Clock.System))
            val places = ActivityPlaces(clients, Clock.System, Logger)
            val formy = FormyMirror(db, clients, Clock.System)
            val tracks = PdsActivityTrackStore(db, writer, clients, Clock.System)
            kinds += FormySync(db, clients, tracks, places, Clock.System, Logger)
            kinds += FormyBulk(clients, tracks, places)
            val sources = PdsActivitySourceStore(db, writer, clients, Clock.System)
            val moves = ActivityMoves(db, clients, places, zones, sources, tracks, feed.state, Clock.System, formy).also { kinds += it }
            val profileSaves = ProfileSaves(db, clients, Clock.System, zones, Logger).also { kinds += it }
            val gearDefaults = GearDefaults(db, clients, Clock.System).also { kinds += it }
            val gearCollections = GearCollections(db, clients, Clock.System).also { kinds += it }
            val selfRecords = testSelfRecords(db, clients).also { kinds += it }
            val goalSaves = GoalSaves(db, clients, Clock.System).also { kinds += it }
            val inboxSeen = InboxSeenSaves(db, clients, clock, Logger).also { kinds += it }
            val blueskyPosts = BlueskyPostOperation(db, clients, Clock.System).also { kinds += it }
            val blueskyDeletes = BlueskyPostDelete(db, clients, Clock.System).also { kinds += it }
            val streams = PdsActivityStreamsStore(writer, clients, Clock.System, zones)
            val devices = PdsActivityDevicesStore(db, writer, clients, Clock.System)
            val privacy = PrivacyZones(clients, Clock.System, Logger)
            val routes = RouteTrimmer(db, clients, writer, outbox, privacy, tracks, feed.state, Clock.System, Logger, formy)
            val activities =
                ActivityRepository(
                    db,
                    clients,
                    outbox,
                    writer,
                    streams,
                    tracks,
                    sources,
                    devices,
                    zones,
                    places,
                    privacy,
                    routes,
                    feed.state,
                    likes,
                    RecentActivityTypes(db, clients, feed),
                    Clock.System,
                    testSegments(db, clients, writer, outbox, privacy, tracks).tracks,
                    testSegments(db, clients, writer, outbox, privacy, tracks).sweeper,
                    formy,
                )
            return Session(
                db,
                clients,
                feed,
                activities,
                ActivityManager(
                    db,
                    clients,
                    outbox,
                    writer,
                    streams,
                    tracks,
                    sources,
                    devices,
                    moves,
                    places,
                    feed.state,
                    feed,
                    privacy,
                    Clock.System,
                    activities,
                    testSegments(db, clients, writer, outbox, privacy, tracks).tracks,
                    formy,
                    blueskyPosts,
                ),
                streams,
                tracks,
                sources,
                devices,
                ActivityDefaults(db, clients, ClubPrefsRepository(clients, Clock.System, selfRecords), selfRecords),
                zones,
                privacy,
                routes,
                ActivityExporter(db, clients, tracks, sources, feed),
                BlockRepository(clients, writer, outbox, feed.state, Clock.System),
                RejectedChanges(db, clients, outbox, setOf(FeedDiscards(feed, likes, db)), OutboxOperations.of { kinds }),
                outbox,
                gearSaves,
                profileSaves,
                gearDefaults,
                gearCollections,
                goalSaves,
                selfRecords,
                formy,
                // Read at the start, as the app's session does, so one that knows sharing is off queues nothing for other apps.
                SharePrefsRepository(clients, Clock.System, selfRecords, formy).also {
                    val _ = runCatching { it.load() }
                },
                AiPreferenceRepository(clients, writer, outbox, clock),
                inboxSeen,
                blueskyPosts,
                blueskyDeletes,
                CommentDeletes(db, clients, writer, outbox, feed.state, clock, Logger),
            )
        }
    }
}

/**
 * A PDS write limit for [FakeAthletePds.rateLimit]: [limit] points per [window], starting at [resetAt] and refilled whenever [now] passes
 * it, as `repo-write-hour` is.
 */
class FakeRateLimit(
    val limit: Int,
    var resetAt: Instant,
    val window: Duration = 1.hours,
    val putCost: Int = 2,
    val deleteCost: Int = 1,
    val now: () -> Instant = { Clock.System.now() },
) {
    var remaining = limit

    /** Whether a 429 says `Retry-After`, as the real PDS does; without it, the client goes by `RateLimit-Reset`. */
    var sendsRetryAfter = true

    fun costOf(path: String): Int =
        when (path) {
            "/xrpc/com.atproto.repo.putRecord",
            "/xrpc/com.atproto.repo.createRecord",
            "/xrpc/com.atproto.space.putRecord" -> putCost
            "/xrpc/com.atproto.repo.deleteRecord",
            "/xrpc/com.atproto.space.deleteRecord" -> deleteCost
            "/xrpc/com.atproto.repo.uploadBlob" -> 1
            else -> 0
        }

    fun consume(cost: Int): Boolean {
        while (now() >= resetAt) {
            resetAt += window
            remaining = limit
        }
        if (remaining < cost) return false
        remaining -= cost
        return true
    }

    fun headers(retryAfter: Boolean = false): Headers = Headers.build {
        append("RateLimit-Limit", "$limit")
        append("RateLimit-Remaining", "$remaining")
        append("RateLimit-Reset", "${resetAt.epochSeconds}")
        append("RateLimit-Policy", "$limit;w=${window.inWholeSeconds}")
        if (retryAfter && sendsRetryAfter) append("Retry-After", "${(resetAt - now()).inWholeSeconds.coerceAtLeast(1)}")
    }
}

/** [view] cached in the session's feed, as a timeline item. */
suspend fun FakeAthletePds.Session.cache(view: ActivityView): ActivityView {
    db.feed().upsert(listOf(FeedItemEntity("timeline", view.uri.value, 0, AtJson.encodeToString(ActivityView.serializer(), view))))
    return view
}

/** [view] as the session's feed has it cached now. */
suspend fun FakeAthletePds.Session.cached(view: ActivityView): ActivityView =
    AtJson.decodeFromString(ActivityView.serializer(), db.feed().byUri(view.uri.value).single().json)
