package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubPrefsHidden
import io.github.solcott.activitytracker.appview.index.ensureClub
import io.github.solcott.activitytracker.appview.index.setConfirmation
import io.github.solcott.activitytracker.appview.index.updateClubAccess
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.appview.labels.LabelStore
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubMemberListVisibility
import io.github.solcott.activitytracker.lexicon.app.ClubPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.GetClub
import io.github.solcott.activitytracker.lexicon.app.GetClubFeed
import io.github.solcott.activitytracker.lexicon.app.GetClubViews
import io.github.solcott.activitytracker.lexicon.app.GetClubs
import io.github.solcott.activitytracker.lexicon.app.GetMembers
import io.github.solcott.activitytracker.lexicon.app.SearchClubs
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** Club pages, member lists, My clubs and search (clubs/club-membership, clubs/club-search, clubs/club-page), served per viewer. */
class ClubViewsTest : SpaceSyncFixture() {
    private val now = clock.now.toEpochMilliseconds()

    /** Seeds a club as its spaces would: about, config, policies, profile, and memberships with confirmations for [confirmed]. */
    @Suppress("LongParameterList")
    private fun club(
        did: String,
        name: String,
        joinPolicy: String = JoinPolicy.APPROVAL,
        metaPublic: Boolean = true,
        membersPublic: Boolean = false,
        unlisted: Boolean = false,
        sports: List<String> = listOf("ride"),
        home: Pair<Int, Int>? = null,
        memberships: Map<String, List<String>> = emptyMap(),
        confirmed: Set<String> = memberships.keys,
        withProfile: Boolean = true,
        membersSynced: Boolean = true,
    ) =
        transaction(db) {
            val club = Did(did)
            val meta = SpaceUri.of(club, Nsid.ATGRP_META, "self")
            val members = SpaceUri.of(club, Nsid.ATGRP_MEMBERS, "self")
            val clubSpace = SpaceUri.of(club, Nsid.SPACE_CLUB, "self")
            ensureClub(club, now, "${did.substringAfterLast(':')}.clubs.test")
            upsertClubRecord(meta, Nsid.ATGRP_ABOUT, "self", json("""{"${'$'}type":"org.atgrp.about","displayName":"$name"}"""), now)
            upsertClubRecord(meta, Nsid.ATGRP_CONFIG, "self", json("""{"${'$'}type":"org.atgrp.config","joinPolicy":"$joinPolicy"}"""), now)
            upsertClubRecord(meta, POLICY, "self", policy(metaPublic), now)
            upsertClubRecord(members, POLICY, "self", policy(membersPublic), now)
            val homeJson = home?.let { (lat, lng) -> ""","homeLocation":{"lat":$lat,"lng":$lng,"name":"Somewhere"}""" }.orEmpty()
            if (withProfile) {
                upsertClubRecord(
                    clubSpace,
                    Nsid.CLUB_PROFILE,
                    "self",
                    json(
                        """{"${'$'}type":"${Nsid.CLUB_PROFILE}","sports":[${sports.joinToString { "\"$it\"" }}],""" +
                            """"createdAt":"2026-10-14T07:00:00Z","unlisted":$unlisted$homeJson}""",
                    ),
                    now,
                )
            }
            upsertClubRecord(
                members,
                Nsid.ATGRP_RULE,
                "3kr1",
                json("""{"${'$'}type":"org.atgrp.rule","title":"No drop","text":"We regroup."}"""),
                now,
            )
            memberships.forEach { (member, roles) ->
                upsertClubRecord(
                    members,
                    Nsid.ATGRP_MEMBERSHIP,
                    member,
                    json(
                        """{"${'$'}type":"org.atgrp.membership","roles":[${roles.joinToString { "\"$it\"" }}],""" +
                            """"createdAt":"2026-10-14T07:00:00Z"}""",
                    ),
                    now,
                )
            }
            confirmed.forEach { setConfirmation(club, Did(it), "3m1", present = true, now = now) }
            updateClubAccess(club, members, synced = membersSynced, now = now)
        }

    private fun json(text: String) = AtJson.parseToJsonElement(text).jsonObject

    private fun policy(public: Boolean) =
        json("""{"${'$'}type":"$POLICY","policy":{"${'$'}type":"org.atgrp.policy","grants":[],"publicRead":$public}}""")

    private fun profile(did: String) =
        commit(did, Nsid.ACTOR_PROFILE, "self", """{"${'$'}type":"${Nsid.ACTOR_PROFILE}","displayName":"${did.substringAfterLast(':')}"}""")

    private suspend fun HttpClient.query(nsid: String, query: String, viewer: String?): HttpResponse =
        get("/xrpc/$nsid?$query") {
            viewer?.let { header(HttpHeaders.Authorization, "Bearer ${keys.getValue(it).serviceJwt(it, service, nsid)}") }
        }

    private inline fun <reified T> decode(text: String, serializer: kotlinx.serialization.KSerializer<T>): T =
        AtJson.decodeFromString(serializer, text)

    private suspend fun HttpClient.page(club: String, viewer: String?) =
        decode(query(Nsid.CLUB_GET_CLUB, "club=$club", viewer).bodyAsText(), GetClub.Output.serializer()).club

    @Test
    fun theAppViewAndLoneHalvesAreNeverMembers() = testApplication {
        application { appView(config, db, verifier) }
        listOf(alice, bob).forEach(::profile)
        club(
            CLUB,
            "Lone Peak Riders",
            memberships = mapOf(alice to listOf("owner", "member"), service to listOf("member", "app"), carol to listOf("member")),
            confirmed = setOf(alice, service, "did:plc:mallory"),
        )

        val page = client.page(CLUB, bob)
        // Alice only: the AppView's app membership, carol's lone membership and mallory's lone confirmation don't count.
        assertEquals(1, page.basic.memberCount)
        assertEquals(ClubAccess.FULL, page.basic.access)
        assertNull(page.basic.viewer)

        val aliceView = client.page(CLUB, alice).basic.viewer!!
        assertTrue(aliceView.member)
        assertEquals(listOf("owner", "member"), aliceView.roles)
        // Carol was admitted but hasn't confirmed: her client writes it.
        assertEquals(true, client.page(CLUB, carol).basic.viewer?.unconfirmed)
    }

    @Test
    fun membersOnlyListsShowTheCountButNoRows() = testApplication {
        application { appView(config, db, verifier) }
        listOf(alice, bob, carol).forEach(::profile)
        club(CLUB, "Lone Peak Riders", memberships = mapOf(alice to listOf("owner", "member"), carol to listOf("moderator", "member")))

        val outsider = client.query(Nsid.CLUB_GET_MEMBERS, "club=$CLUB", bob)
        assertEquals(HttpStatusCode.Forbidden, outsider.status)
        val page = client.page(CLUB, bob)
        assertEquals(2, page.basic.memberCount)
        assertTrue(page.rules.isEmpty(), "rules are in the members space too")

        val members = decode(client.query(Nsid.CLUB_GET_MEMBERS, "club=$CLUB", alice).bodyAsText(), GetMembers.Output.serializer())
        assertEquals(listOf(alice, carol), members.members.map { it.actor.did.value }, "owners first")
        assertEquals(listOf(listOf("owner"), listOf("moderator")), members.members.map { it.roles }, "only the labelled roles")
        assertEquals(listOf("No drop"), client.page(CLUB, alice).rules.map { it.title })
    }

    @Test
    fun aMemberWithNoProfileHereIsListedByDid() = testApplication {
        application { appView(config, db, verifier) }
        club(CLUB, "Lone Peak Riders", membersPublic = true, memberships = mapOf(alice to listOf("owner", "member")))
        val members = decode(client.query(Nsid.CLUB_GET_MEMBERS, "club=$CLUB", bob).bodyAsText(), GetMembers.Output.serializer())
        assertEquals(listOf(alice to "handle.invalid"), members.members.map { it.actor.did.value to it.actor.handle.value })
    }

    @Test
    fun aBlockHidesAMemberButNotFromTheCount() = testApplication {
        application { appView(config, db, verifier) }
        listOf(alice, bob, carol).forEach(::profile)
        club(
            CLUB,
            "Lone Peak Riders",
            membersPublic = true,
            memberships = mapOf(alice to listOf("owner", "member"), bob to listOf("member")),
        )
        commit(
            alice,
            Nsid.BSKY_GRAPH_BLOCK,
            "3kb1",
            """{"${'$'}type":"app.bsky.graph.block","subject":"$bob","createdAt":"2026-10-14T07:00:00Z"}""",
        )

        val members = decode(client.query(Nsid.CLUB_GET_MEMBERS, "club=$CLUB", alice).bodyAsText(), GetMembers.Output.serializer())
        assertEquals(listOf(alice), members.members.map { it.actor.did.value })
        assertEquals(2, client.page(CLUB, alice).basic.memberCount)
        // Anyone may list a club that shows its members to anyone.
        assertEquals(HttpStatusCode.OK, client.query(Nsid.CLUB_GET_MEMBERS, "club=$CLUB", carol).status)
    }

    @Test
    fun aPrivateClubShowsOutsidersOnlyItsHandle() = testApplication {
        application { appView(config, db, verifier) }
        club(
            CLUB,
            "Secret Squad",
            joinPolicy = JoinPolicy.OPEN,
            metaPublic = false,
            membersPublic = true,
            memberships = mapOf(alice to listOf("owner", "member")),
        )

        val outsider = client.page(CLUB, bob)
        assertEquals("club.clubs.test", outsider.basic.displayName)
        // Nothing the club holds: its join policy reads as invite-only and its member list as members-only.
        assertEquals(JoinPolicy.INVITE, outsider.basic.joinPolicy)
        assertEquals(ClubMemberListVisibility.MEMBERS, outsider.memberListVisibility)
        assertEquals(JoinPolicy.OPEN, client.page(CLUB, alice).basic.joinPolicy)
        assertEquals(ClubVisibility.PRIVATE, outsider.basic.visibility)
        assertEquals(0, outsider.basic.memberCount)
        assertEquals("Secret Squad", client.page(CLUB, alice).basic.displayName)
        assertEquals(HttpStatusCode.BadRequest, client.query(Nsid.CLUB_GET_CLUB, "club=did:plc:nobody", bob).status)
    }

    @Test
    fun anUnknownJoinPolicyReadsAsInviteOnly() = testApplication {
        application { appView(config, db, verifier) }
        club(CLUB, "Lone Peak Riders", joinPolicy = "lottery")
        assertEquals(JoinPolicy.INVITE, client.page(CLUB, bob).basic.joinPolicy)
    }

    @Test
    fun myClubsListOnlyConfirmedMemberships() = testApplication {
        application { appView(config, db, verifier) }
        club(CLUB, "Lone Peak Riders", memberships = mapOf(alice to listOf("owner", "member")))
        club(OTHER, "Draper Dirt", memberships = mapOf(alice to listOf("member")), confirmed = emptySet())
        val mine = decode(client.query(Nsid.CLUB_GET_CLUBS, "", alice).bodyAsText(), GetClubs.Output.serializer())
        assertEquals(listOf(CLUB), mine.clubs.map { it.did.value })
    }

    @Test
    fun searchListsPublicClubsBySportAndDistance() = testApplication {
        application { appView(config, db, verifier) }
        // Salt Lake City is at about 40.76, -111.89; Draper is 25 km south, Park City 40 km east.
        club(CLUB, "Lone Péak Riders", home = 405_200_000 to -1_118_600_000, memberships = mapOf(alice to listOf("owner", "member")))
        club(OTHER, "Park City Pedalers", home = 406_500_000 to -1_114_900_000)
        club("did:plc:runners", "Wasatch Runners", sports = listOf("run"), home = 407_600_000 to -1_118_900_000)
        club("did:plc:hidden", "Lone Peak Unlisted", unlisted = true)
        club("did:plc:private", "Lone Peak Private", metaPublic = false)

        suspend fun search(query: String, viewer: String = bob) =
            decode(client.query(Nsid.CLUB_SEARCH_CLUBS, query, viewer).bodyAsText(), SearchClubs.Output.serializer()).clubs

        assertEquals(listOf(CLUB), search("q=lone%20peak").map { it.did.value }, "accents ignored; unlisted and private left out")
        val near = search("sports=ride&lat=407600000&lng=-1118900000")
        assertEquals(listOf(CLUB, OTHER), near.map { it.did.value }, "ride clubs, nearest first")
        assertTrue(near.first().distance!! in 20_000..30_000, "${near.first().distance}")

        // A block between the viewer and a club's owner leaves the club out.
        profile(alice)
        commit(
            alice,
            Nsid.BSKY_GRAPH_BLOCK,
            "3kb1",
            """{"${'$'}type":"app.bsky.graph.block","subject":"$bob","createdAt":"2026-10-14T07:00:00Z"}""",
        )
        assertEquals(emptyList(), search("q=lone%20peak").map { it.did.value })
        assertEquals(listOf(CLUB), search("q=lone%20peak", viewer = carol).map { it.did.value })
    }

    @Test
    fun searchLeavesOutTakenDownClubsAndTheViewersOwn() = testApplication {
        application { appView(config, db, verifier) }
        club(CLUB, "Lone Peak Riders", memberships = mapOf(alice to listOf("owner", "member")))
        club(OTHER, "Lone Peak Rollers")
        suspend fun search(viewer: String) =
            decode(client.query(Nsid.CLUB_SEARCH_CLUBS, "q=lone%20peak", viewer).bodyAsText(), SearchClubs.Output.serializer()).clubs.map {
                it.did.value
            }

        assertEquals(listOf(OTHER), search(alice), "her own club is in My clubs instead")
        assertEquals(setOf(CLUB, OTHER), search(bob).toSet())
        label(OTHER, "!takedown")
        assertEquals(listOf(CLUB), search(bob))
    }

    @Test
    fun clubViewsLeaveOutClubsInABlockWithTheViewer() = testApplication {
        application { appView(config, db, verifier) }
        listOf(alice, bob, carol).forEach(::profile)
        club(CLUB, "Lone Peak Riders", memberships = mapOf(alice to listOf("owner", "member")))
        club(OTHER, "Draper Dirt")
        suspend fun views(viewer: String) =
            decode(
                    client.query(Nsid.CLUB_GET_CLUB_VIEWS, "clubs=$CLUB&clubs=$OTHER", viewer).bodyAsText(),
                    GetClubViews.Output.serializer(),
                )
                .clubs
                .map { it.did.value }

        assertEquals(setOf(CLUB, OTHER), views(bob).toSet())
        // Bob blocks Lone Peak's owner; Carol blocks Draper Dirt's own account.
        commit(
            bob,
            Nsid.BSKY_GRAPH_BLOCK,
            "3kb1",
            """{"${'$'}type":"app.bsky.graph.block","subject":"$alice","createdAt":"2026-10-14T07:00:00Z"}""",
        )
        commit(
            carol,
            Nsid.BSKY_GRAPH_BLOCK,
            "3kb2",
            """{"${'$'}type":"app.bsky.graph.block","subject":"$OTHER","createdAt":"2026-10-14T07:00:00Z"}""",
        )
        assertEquals(listOf(OTHER), views(bob))
        assertEquals(listOf(CLUB), views(carol))
    }

    @Test
    fun aClubWithNoProfileStillShowsAndRanksAfterHomedClubs() = testApplication {
        application { appView(config, db, verifier) }
        club(CLUB, "Lone Peak Riders", withProfile = false, memberships = mapOf(alice to listOf("owner", "member")))
        club(OTHER, "Lone Peak Rollers", home = 405_200_000 to -1_118_600_000)

        val page = client.page(CLUB, bob)
        assertEquals("Lone Peak Riders", page.basic.displayName)
        assertTrue(page.basic.sports.isEmpty())
        assertNull(page.basic.homeLocation)
        val near =
            decode(
                    client.query(Nsid.CLUB_SEARCH_CLUBS, "q=lone%20peak&lat=407600000&lng=-1118900000", bob).bodyAsText(),
                    SearchClubs.Output.serializer(),
                )
                .clubs
        assertEquals(listOf(OTHER, CLUB), near.map { it.did.value }, "a club with no home follows the ones near the point")
        assertNull(near.last().distance)
    }

    @Test
    fun aLimitedClubIsLeftOutOfSearch() = testApplication {
        application { appView(config, db, verifier) }
        club(CLUB, "Lone Peak Riders", membersSynced = false, memberships = mapOf(alice to listOf("owner", "member")))
        club(OTHER, "Lone Peak Rollers")

        assertEquals(ClubAccess.LIMITED, client.page(CLUB, bob).basic.access)
        val found = decode(client.query(Nsid.CLUB_SEARCH_CLUBS, "q=lone%20peak", bob).bodyAsText(), SearchClubs.Output.serializer())
        assertEquals(listOf(OTHER), found.clubs.map { it.did.value })
    }

    @Test
    fun appHalvesCountInNeitherTheCountNorTheList() = testApplication {
        application { appView(config, db, verifier) }
        listOf(alice, bob, carol).forEach(::profile)
        club(
            CLUB,
            "Lone Peak Riders",
            membersPublic = true,
            memberships = mapOf(alice to listOf("owner", "member"), carol to listOf("member", "app"), bob to listOf("member")),
        )

        val members = decode(client.query(Nsid.CLUB_GET_MEMBERS, "club=$CLUB", bob).bodyAsText(), GetMembers.Output.serializer())
        assertEquals(listOf(alice, bob), members.members.map { it.actor.did.value })
        assertEquals(2, client.page(CLUB, bob).basic.memberCount)
    }

    @Test
    fun aTakenDownClubIsServedNowhere() = testApplication {
        application { appView(config, db, verifier) }
        club(CLUB, "Lone Peak Riders", memberships = mapOf(alice to listOf("owner", "member")))
        club(OTHER, "Draper Dirt", memberships = mapOf(alice to listOf("member")))
        assertEquals(HttpStatusCode.OK, client.query(Nsid.CLUB_GET_CLUB, "club=$CLUB", alice).status)
        label(CLUB, "!takedown")

        assertEquals(HttpStatusCode.BadRequest, client.query(Nsid.CLUB_GET_CLUB, "club=$CLUB", alice).status)
        val mine = decode(client.query(Nsid.CLUB_GET_CLUBS, "", alice).bodyAsText(), GetClubs.Output.serializer())
        assertEquals(listOf(OTHER), mine.clubs.map { it.did.value })
    }

    /** [author]'s activity [rkey] started on October [day]: in their repo when public, else in their [tier] space. */
    private fun post(author: String, rkey: String, day: Int, tier: String = Visibility.PUBLIC, clubsHidden: Boolean = false) {
        val date = "2026-10-${day.toString().padStart(2, '0')}"
        val json =
            """{"${'$'}type":"${Nsid.FEED_ACTIVITY}","sport":"run","startedAt":"${date}T07:00:00Z","elapsedTime":1800,""" +
                """"createdAt":"${date}T07:31:00Z"${if (clubsHidden) ""","clubsHidden":true""" else ""}}"""
        if (tier == Visibility.PUBLIC) commit(author, Nsid.FEED_ACTIVITY, rkey, json)
        else selfWrite(SpaceUri.of(Did(author), Nsid.SPACE_ATHLETE, tier), Nsid.FEED_ACTIVITY, rkey, json)
    }

    private fun selfWrite(space: SpaceUri, collection: String, rkey: String, json: String) = runBlocking {
        indexer.spaceWrite(space, collection, rkey, "bafy$rkey", AtJson.parseToJsonElement(json).jsonObject)
    }

    private fun follow(author: String, subject: String) =
        commit(
            author,
            Nsid.GRAPH_FOLLOW,
            "3kf${author.last()}${subject.last()}",
            """{"subject":"$subject","createdAt":"2026-10-01T09:00:00Z"}""",
        )

    private fun mute(author: String, subject: String) =
        selfWrite(
            space(author, AthleteSpace.INTERACTIONS),
            Nsid.GRAPH_MUTE,
            subject,
            """{"${'$'}type":"${Nsid.GRAPH_MUTE}","subject":"$subject","createdAt":"2026-10-01T09:00:00Z"}""",
        )

    private fun clubPrefs(author: String, hidden: List<String>, tier: String = AthleteSpace.SELF) =
        selfWrite(
            space(author, tier),
            Nsid.ACTOR_CLUB_PREFS,
            ClubPrefsRecord.RKEY,
            """{"${'$'}type":"${Nsid.ACTOR_CLUB_PREFS}","hiddenClubs":[${hidden.joinToString { "\"$it\"" }}],""" +
                """"updatedAt":"2026-10-01T09:00:00Z"}""",
        )

    private suspend fun HttpClient.feed(club: String, viewer: String, query: String = ""): GetClubFeed.Output =
        decode(query(Nsid.CLUB_GET_CLUB_FEED, "club=$club$query", viewer).bodyAsText(), GetClubFeed.Output.serializer())

    private fun GetClubFeed.Output.rkeys() = activities.map { it.uri.rkey }

    private fun ridersClub(membersPublic: Boolean = false, membersSynced: Boolean = true) =
        club(
            CLUB,
            "Lone Peak Riders",
            membersPublic = membersPublic,
            membersSynced = membersSynced,
            memberships = mapOf(alice to listOf("owner", "member"), bob to listOf("member"), carol to listOf("member")),
        )

    @Test
    fun aClubFeedShowsEachMemberOnlyWhatTheyMayAlreadySee() = testApplication {
        application { appView(config, db, verifier) }
        listOf(alice, bob, carol, DAVE).forEach(::profile)
        ridersClub()
        follow(carol, alice)
        post(alice, "3ka1", day = 1)
        post(alice, "3ka2", day = 2, tier = AthleteSpace.FOLLOWERS)
        post(bob, "3kb1", day = 3)
        post(DAVE, "3kd1", day = 4)

        assertEquals(listOf("3kb1", "3ka2", "3ka1"), client.feed(CLUB, carol).rkeys())
        assertEquals(listOf("3kb1", "3ka1"), client.feed(CLUB, bob).rkeys(), "bob doesn't follow alice")
    }

    @Test
    fun keptOffActivitiesAndHiddenClubsStayOut() = testApplication {
        application { appView(config, db, verifier) }
        listOf(alice, bob, carol).forEach(::profile)
        ridersClub()
        club(OTHER, "Draper Dirt", memberships = mapOf(bob to listOf("owner", "member"), carol to listOf("member")))
        post(alice, "3ka1", day = 1, clubsHidden = true)
        post(alice, "3ka2", day = 2)
        post(bob, "3kb1", day = 3)
        clubPrefs(bob, listOf(CLUB))

        assertEquals(listOf("3ka2"), client.feed(CLUB, carol).rkeys())
        assertEquals(listOf("3kb1"), client.feed(OTHER, carol).rkeys(), "bob turned only Lone Peak off")
        clubPrefs(bob, emptyList())
        assertEquals(listOf("3kb1", "3ka2"), client.feed(CLUB, carol).rkeys())
    }

    @Test
    fun mutedLeftAndAppMembersAddNothing() = testApplication {
        application { appView(config, db, verifier) }
        listOf(alice, bob, carol).forEach(::profile)
        club(
            CLUB,
            "Lone Peak Riders",
            memberships =
                mapOf(
                    alice to listOf("owner", "member"),
                    bob to listOf("member"),
                    carol to listOf("member"),
                    DAVE to listOf("member", "app"),
                ),
        )
        post(alice, "3ka1", day = 1)
        post(bob, "3kb1", day = 2)
        post(DAVE, "3kd1", day = 3)
        mute(carol, bob)

        assertEquals(listOf("3ka1"), client.feed(CLUB, carol).rkeys())
        assertEquals(listOf("3kb1", "3ka1"), client.feed(CLUB, alice).rkeys())
        transaction(db) { ClubMembers.deleteWhere { (clubDid eq CLUB) and (memberDid eq bob) } }
        assertEquals(listOf("3ka1"), client.feed(CLUB, alice).rkeys(), "bob left")
    }

    @Test
    fun aClubFeedIsRefusedToWhomItsMembersArent() = testApplication {
        application { appView(config, db, verifier) }
        listOf(alice, bob).forEach(::profile)
        club(CLUB, "Lone Peak Riders", memberships = mapOf(alice to listOf("owner", "member")))
        assertEquals(HttpStatusCode.Forbidden, client.query(Nsid.CLUB_GET_CLUB_FEED, "club=$CLUB", bob).status)
        assertEquals(HttpStatusCode.OK, client.query(Nsid.CLUB_GET_CLUB_FEED, "club=$CLUB", alice).status)

        club(OTHER, "Draper Dirt", membersPublic = true, memberships = mapOf(alice to listOf("owner", "member")))
        post(alice, "3ka1", day = 1)
        assertEquals(listOf("3ka1"), client.feed(OTHER, bob).rkeys(), "members listed to anyone")
    }

    @Test
    fun aLimitedClubsFeedIsRefused() = testApplication {
        application { appView(config, db, verifier) }
        profile(alice)
        ridersClub(membersSynced = false)
        assertEquals(HttpStatusCode.Forbidden, client.query(Nsid.CLUB_GET_CLUB_FEED, "club=$CLUB", alice).status)
    }

    @Test
    fun aClubFeedPagesWithoutRepeats() = testApplication {
        application { appView(config, db, verifier) }
        listOf(alice, bob).forEach(::profile)
        ridersClub()
        post(alice, "3ka1", day = 1)
        post(bob, "3kb1", day = 2)
        post(alice, "3ka3", day = 3)

        val first = client.feed(CLUB, bob, "&limit=2")
        assertEquals(listOf("3ka3", "3kb1"), first.rkeys())
        val second = client.feed(CLUB, bob, "&limit=2&cursor=${first.cursor}")
        assertEquals(listOf("3ka1"), second.rkeys())
        assertNull(second.cursor)
    }

    @Test
    fun clubPrefsAreIndexedFromSelfOnly() = testApplication {
        application { appView(config, db, verifier) }
        clubPrefs(alice, listOf(CLUB), tier = AthleteSpace.FOLLOWERS)
        assertTrue(transaction(db) { ClubPrefsHidden.selectAll().empty() })
        clubPrefs(alice, listOf(CLUB))
        assertEquals(listOf(CLUB), transaction(db) { ClubPrefsHidden.selectAll().map { it[ClubPrefsHidden.clubDid] } })
        runBlocking { indexer.spaceDelete(space(alice, AthleteSpace.SELF), Nsid.ACTOR_CLUB_PREFS, ClubPrefsRecord.RKEY) }
        assertTrue(transaction(db) { ClubPrefsHidden.selectAll().empty() })
    }

    private fun label(uri: String, value: String) = runBlocking {
        LabelSources.trusted = listOf(LABELER)
        LabelStore(db, LABELER, null).apply(LABELER, 1, listOf(testLabel(LABELER, uri, value)))
    }

    @AfterTest fun forgetLabelers() = run { LabelSources.trusted = emptyList() }

    private companion object {
        const val LABELER = "did:plc:labeler"
        const val CLUB = "did:plc:club"
        const val OTHER = "did:plc:other"
        const val DAVE = "did:plc:dave"
        const val POLICY = "com.atproto.space.policy"
    }
}
