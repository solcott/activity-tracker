package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.SpaceSync
import io.github.solcott.activitytracker.appview.index.deleteClubRecord
import io.github.solcott.activitytracker.appview.index.setConfirmation
import io.github.solcott.activitytracker.appview.index.upsertClubEvent
import io.github.solcott.activitytracker.appview.index.upsertClubEventDetails
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.appview.index.upsertClubThread
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CLUB_LABEL_REASON_KEY
import io.github.solcott.activitytracker.lexicon.app.ClubLabelReason
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.GetClub
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.GetEvents
import io.github.solcott.activitytracker.lexicon.app.GetMembers
import io.github.solcott.activitytracker.lexicon.app.GetThread
import io.github.solcott.activitytracker.lexicon.app.GetThreads
import io.github.solcott.activitytracker.lexicon.app.rkey
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** A club's own moderation (clubs/club-moderation): its labels apply only inside its spaces, and banned members are non-members. */
class ClubModerationTest : ClubFixture() {
    private val club = Did(CLUB)
    private val discussion = SpaceUri.of(club, Nsid.SPACE_CLUB_DISCUSSION, "self")
    private val events = SpaceUri.of(club, Nsid.SPACE_CLUB_EVENTS, "self")
    private val members = SpaceUri.of(club, Nsid.ATGRP_MEMBERS, "self")

    /** Lone Peak Riders: alice owns it, bob and dave are members, carol only when [carolJoins]; its discussion space is synced. */
    private fun riders(carolJoins: Boolean = false) {
        listOf(alice, bob, carol, DAVE).forEach(::profile)
        club(
            CLUB,
            "Lone Peak Riders",
            memberships =
                mapOf(alice to listOf("owner", "member"), bob to listOf("member"), DAVE to listOf("member")) +
                    if (carolJoins) mapOf(carol to listOf("member")) else emptyMap(),
        )
        transaction(db) {
            SpaceSync.insert {
                it[space] = discussion.value
                it[authorityDid] = CLUB
                it[nextAttemptAt] = now
                it[createdAt] = now
            }
        }
    }

    private fun threadUri(author: String, rkey: String) = "at://$author/${Nsid.CLUB_THREAD}/$rkey"

    private fun thread(author: String, rkey: String) =
        transaction(db) {
            upsertClubThread(
                discussion,
                Did(author),
                rkey,
                "bafy$rkey",
                json(
                    """{"${'$'}type":"${Nsid.CLUB_THREAD}","title":"Thread $rkey","text":"Meet at the trailhead",""" +
                        """"createdAt":"2026-10-14T07:00:00Z"}""",
                ),
                now,
            )
        }

    private fun comment(author: String, rkey: String, thread: String) = runBlocking {
        indexer.discussionWrite(
            discussion,
            Did(author),
            Nsid.FEED_COMMENT,
            rkey,
            "bafy$rkey",
            json(
                """{"${'$'}type":"${Nsid.FEED_COMMENT}","subject":{"uri":"$thread","cid":"bafythread"},"text":"I'm in",""" +
                    """"createdAt":"2026-10-14T08:00:00Z"}""",
            ),
        )
    }

    /** The club's label [value] at [rkey] in [space] about [subject]; false when the AppView refused it as outside the club. */
    private fun clubLabel(space: SpaceUri, rkey: String, subject: String, value: String, reason: String? = null): Boolean = runCatching {
        val why = reason?.let { ""","${CLUB_LABEL_REASON_KEY}":$it""" }.orEmpty()
        transaction(db) {
            upsertClubRecord(
                space,
                Nsid.LABEL_RECORD,
                rkey,
                json("""{"${'$'}type":"${Nsid.LABEL_RECORD}","uri":"$subject","val":"$value","cts":"2026-10-14T09:00:00Z"$why}"""),
                now,
            )
        }
    }
        .isSuccess

    /** The space URI of [author]'s record [collection]/[rkey] in [space]. */
    private fun inSpace(space: SpaceUri, author: String, collection: String, rkey: String) =
        space.record(Did(author), collection, rkey).value

    private suspend fun HttpClient.threads(viewer: String): GetThreads.Output {
        val response = query(Nsid.CLUB_GET_THREADS, "club=$CLUB", viewer)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return decode(response.bodyAsText(), GetThreads.Output.serializer())
    }

    private suspend fun HttpClient.thread(viewer: String, uri: String) =
        decode(query(Nsid.CLUB_GET_THREAD, "uri=${uri.encodeURLParameter()}", viewer).bodyAsText(), GetThread.Output.serializer()).thread

    private suspend fun HttpClient.comments(viewer: String, uri: String) =
        decode(query(Nsid.FEED_GET_COMMENTS, "uri=${uri.encodeURLParameter()}", viewer).bodyAsText(), GetComments.Output.serializer())

    private suspend fun HttpClient.page(viewer: String) =
        decode(query(Nsid.CLUB_GET_CLUB, "club=$CLUB", viewer).bodyAsText(), GetClub.Output.serializer()).club

    @Test
    fun aTakenDownThreadKeepsItsPlaceBlankForMembersAndWholeForItsAuthor() = testApplication {
        application { appView(config, db, verifier) }
        riders()
        thread(bob, "3t1")
        assertTrue(clubLabel(discussion, "3l1", inSpace(discussion, bob, Nsid.CLUB_THREAD, "3t1"), "!takedown"))

        val seen = client.threads(alice).threads.single()
        assertEquals("", seen.title)
        assertNull(seen.text)
        assertEquals(listOf("!takedown"), seen.labels?.map { it.value })
        assertEquals(CLUB, seen.labels?.single()?.src?.value)
        assertEquals("", client.thread(alice, threadUri(bob, "3t1")).title)

        val own = client.thread(bob, threadUri(bob, "3t1"))
        assertEquals("Thread 3t1", own.title)
        assertEquals("Meet at the trailhead", own.text)
        assertEquals(listOf("!takedown"), own.labels?.map { it.value }, "the author sees what happened")

        // Deleting the label serves it whole again.
        transaction(db) { deleteClubRecord(discussion, Nsid.LABEL_RECORD, "3l1", now) }
        assertEquals("Thread 3t1", client.thread(alice, threadUri(bob, "3t1")).title)
    }

    @Test
    fun theReasonAndRuleTheClubWroteOnItsLabelAreServedWithIt() = testApplication {
        application { appView(config, db, verifier) }
        riders()
        thread(bob, "3t1")
        thread(bob, "3t2")
        val reason = """{"reasonType":"org.atgrp.mod.defs#reasonSpam","rule":"No selling"}"""
        assertTrue(clubLabel(discussion, "3l1", inSpace(discussion, bob, Nsid.CLUB_THREAD, "3t1"), "!takedown", reason))
        assertTrue(clubLabel(discussion, "3l2", inSpace(discussion, bob, Nsid.CLUB_THREAD, "3t2"), "!hide"))
        assertTrue(clubLabel(discussion, "3l3", inSpace(discussion, bob, Nsid.CLUB_THREAD, "3t2"), "!takedown", reason))

        val toMember = client.threads(alice).threads.associateBy { it.uri.rkey }
        assertEquals(listOf("!takedown"), toMember.getValue("3t1").labels?.map { it.value })
        assertTrue(toMember.values.flatMap { it.labels.orEmpty() }.all { it.reason == null }, "only the author is told why")

        val label = client.thread(bob, threadUri(bob, "3t1")).labels?.single()
        assertEquals(ClubLabelReason("org.atgrp.mod.defs#reasonSpam", rule = "No selling"), label?.reason)
        val second = client.thread(bob, threadUri(bob, "3t2")).labels.orEmpty().associateBy { it.value }
        assertNull(second.getValue("!hide").reason, "a label that says no reason carries none")
        assertEquals("No selling", second.getValue("!takedown").reason?.rule)
    }

    @Test
    fun hiddenAndCustomValuesAreCarriedWithTheClubsDefinitionsToMembers() = testApplication {
        application { appView(config, db, verifier) }
        riders()
        thread(bob, "3t1")
        thread(DAVE, "3t2")
        transaction(db) {
            upsertClubRecord(
                members,
                Nsid.ATGRP_LABELER,
                "self",
                json(
                    """{"${'$'}type":"${Nsid.ATGRP_LABELER}","policies":{"labelValues":["!hide","off-topic"],""" +
                        """"labelValueDefinitions":[{"identifier":"off-topic","severity":"inform","blurs":"none","locales":[]}]}}""",
                ),
                now,
            )
        }
        clubLabel(discussion, "3l1", inSpace(discussion, bob, Nsid.CLUB_THREAD, "3t1"), "!hide")
        clubLabel(discussion, "3l2", inSpace(discussion, DAVE, Nsid.CLUB_THREAD, "3t2"), "off-topic")

        val byRkey = client.threads(alice).threads.associateBy { it.uri.rkey }
        assertEquals(listOf("!hide"), byRkey.getValue("3t1").labels?.map { it.value })
        assertEquals("Thread 3t1", byRkey.getValue("3t1").title, "hidden is collapsed by the client, not blanked")
        assertEquals(listOf("off-topic"), byRkey.getValue("3t2").labels?.map { it.value })
        assertEquals("inform", client.page(alice).labelValueDefinitions?.single()?.severity)
        assertNull(client.page(carol).labelValueDefinitions, "not to a non-member")
    }

    @Test
    fun aTakenDownCommentIsListedOnlyToItsAuthor() = testApplication {
        application { appView(config, db, verifier) }
        riders()
        thread(alice, "3t1")
        comment(bob, "3c1", threadUri(alice, "3t1"))
        comment(DAVE, "3c2", threadUri(alice, "3t1"))
        clubLabel(discussion, "3l1", inSpace(discussion, bob, Nsid.FEED_COMMENT, "3c1"), "!takedown")
        clubLabel(discussion, "3l2", inSpace(discussion, DAVE, Nsid.FEED_COMMENT, "3c2"), "!hide")

        val forAlice = client.comments(alice, threadUri(alice, "3t1")).comments
        assertEquals(listOf("3c2"), forAlice.map { it.uri.rkey })
        assertEquals(listOf("!hide"), forAlice.single().labels?.map { it.value })
        assertEquals(listOf("3c1", "3c2"), client.comments(bob, threadUri(alice, "3t1")).comments.map { it.uri.rkey })
    }

    @Test
    fun labelsOutsideTheClubsSpacesAreIgnored() = testApplication {
        application { appView(config, db, verifier) }
        riders()
        thread(bob, "3t1")
        val elsewhere = SpaceUri.of(Did(OTHER), Nsid.SPACE_CLUB_DISCUSSION, "self")
        // About bob's activity in his own repo, a record in another club's space, and an account from the discussion space.
        assertTrue(!clubLabel(discussion, "3l1", "at://$bob/${Nsid.FEED_ACTIVITY}/3a1", "!takedown"))
        assertTrue(!clubLabel(discussion, "3l2", inSpace(elsewhere, bob, Nsid.CLUB_THREAD, "3t1"), "!takedown"))
        assertTrue(!clubLabel(discussion, "3l3", bob, "!takedown"))
        // A label in the members space about the thread, which isn't held there.
        assertTrue(!clubLabel(members, "3l4", inSpace(discussion, bob, Nsid.CLUB_THREAD, "3t1"), "!takedown"))

        assertEquals("Thread 3t1", client.threads(alice).threads.single().title)
        assertNull(client.threads(alice).threads.single().labels)
    }

    @Test
    fun aTakenDownEventIsServedToNoOne() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        riders()
        listOf("3e1", "3e2").forEach { rkey ->
            transaction(db) {
                upsertClubEvent(
                    club,
                    rkey,
                    "bafy$rkey",
                    json(
                        """{"${'$'}type":"${Nsid.CALENDAR_EVENT}","name":"Ride $rkey","createdAt":"2026-10-01T07:00:00Z",""" +
                            """"startsAt":"${clock.now + 2.hours}","endsAt":"${clock.now + 4.hours}"}""",
                    ),
                    indexer.segmentJobs,
                    now,
                )
                upsertClubEventDetails(
                    club,
                    rkey,
                    json(
                        """{"${'$'}type":"${Nsid.CLUB_EVENT_DETAILS}","kind":"workout","timeZone":"America/Denver",""" +
                            """"sportGroup":"ride","createdAt":"2026-10-01T07:00:00Z"}""",
                    ),
                    indexer.segmentJobs,
                    now,
                )
            }
        }
        clubLabel(events, "3l1", inSpace(events, CLUB, Nsid.CALENDAR_EVENT, "3e1"), "!takedown")
        clubLabel(events, "3l2", inSpace(events, CLUB, Nsid.CALENDAR_EVENT, "3e2"), "!hide")
        assertTrue(events.value.contains("/community.lexicon.calendar.collection/self"), "the club's calendar space")
        // The same label from the club's discussion space names a record not held there.
        assertTrue(!clubLabel(discussion, "3l9", inSpace(events, CLUB, Nsid.CALENDAR_EVENT, "3e2"), "!takedown"))

        val listed = decode(client.query(Nsid.CLUB_GET_EVENTS, "club=$CLUB", alice).bodyAsText(), GetEvents.Output.serializer()).events
        assertEquals(listOf("3e2"), listed.map { it.rkey })
        assertEquals(listOf("!hide"), listed.single().labels?.map { it.value })
        val one = client.query(Nsid.CLUB_GET_EVENT, "uri=${"at://$CLUB/${Nsid.CALENDAR_EVENT}/3e1".encodeURLParameter()}", alice)
        assertTrue(one.bodyAsText().contains("NotFound"), one.bodyAsText())
    }

    @Test
    fun aBannedMemberIsANonMemberEvenAfterTheirMembershipGoes() = testApplication {
        application { appView(config, db, verifier) }
        riders(carolJoins = true)
        thread(alice, "3t1")
        transaction(db) {
            upsertClubRecord(
                members,
                Nsid.ATGRP_MEMBERSHIP,
                bob,
                json("""{"${'$'}type":"org.atgrp.membership","roles":["banned"],"createdAt":"2026-10-14T07:00:00Z"}"""),
                now,
            )
        }
        clubLabel(members, "3lb", bob, "banned")

        val viewer = client.page(bob).basic.viewer
        assertEquals(true, viewer?.banned)
        assertEquals(false, viewer?.member)
        assertEquals(HttpStatusCode.Forbidden, client.query(Nsid.CLUB_GET_THREADS, "club=$CLUB", bob).status)
        val listed = decode(client.query(Nsid.CLUB_GET_MEMBERS, "club=$CLUB", alice).bodyAsText(), GetMembers.Output.serializer())
        assertTrue(listed.members.none { it.actor.did.value == bob })

        // He leaves from another client and the open club admits him again: still no member.
        transaction(db) { deleteClubRecord(members, Nsid.ATGRP_MEMBERSHIP, bob, now) }
        assertEquals(true, client.page(bob).basic.viewer?.banned, "the label outlives the membership")
        transaction(db) {
            upsertClubRecord(
                members,
                Nsid.ATGRP_MEMBERSHIP,
                bob,
                json("""{"${'$'}type":"org.atgrp.membership","roles":["member"],"createdAt":"2026-10-15T07:00:00Z"}"""),
                now,
            )
            setConfirmation(club, Did(bob), "3m2", present = true, now = now)
        }
        assertEquals(true, client.page(bob).basic.viewer?.banned)
        assertEquals(HttpStatusCode.Forbidden, client.query(Nsid.CLUB_GET_THREADS, "club=$CLUB", bob).status)

        // The owner sees who's banned; members are refused.
        val banned =
            decode(client.query(Nsid.CLUB_GET_MEMBERS, "club=$CLUB&banned=true", alice).bodyAsText(), GetMembers.Output.serializer())
        assertEquals(listOf(bob), banned.members.map { it.actor.did.value })
        assertEquals(listOf(ClubRole.BANNED), banned.members.single().roles)
        assertEquals(HttpStatusCode.Forbidden, client.query(Nsid.CLUB_GET_MEMBERS, "club=$CLUB&banned=true", carol).status)

        // Unbanning deletes the label: he's a member again.
        transaction(db) { deleteClubRecord(members, Nsid.LABEL_RECORD, "3lb", now) }
        assertEquals(true, client.page(bob).basic.viewer?.member)
    }

    @Test
    fun anExpiredBanLabelBansNoOne() = testApplication {
        application { appView(config, db, verifier) }
        riders()
        transaction(db) {
            upsertClubRecord(
                members,
                Nsid.LABEL_RECORD,
                "3lb",
                json(
                    """{"${'$'}type":"${Nsid.LABEL_RECORD}","uri":"$bob","val":"banned","cts":"2019-10-14T09:00:00Z",""" +
                        """"exp":"2020-01-01T00:00:00Z"}""",
                ),
                now,
            )
        }
        assertEquals(true, client.page(bob).basic.viewer?.member)
        assertNull(client.page(bob).basic.viewer?.banned)
    }

    @Test
    fun aMemberTheClubTookDownIsLeftOutOfItsMemberList() = testApplication {
        application { appView(config, db, verifier) }
        riders()
        clubLabel(members, "3l1", DAVE, "!takedown")
        clubLabel(members, "3l2", bob, "!hide")

        val listed = decode(client.query(Nsid.CLUB_GET_MEMBERS, "club=$CLUB", alice).bodyAsText(), GetMembers.Output.serializer())
        assertTrue(listed.members.none { it.actor.did.value == DAVE })
        assertEquals(listOf("!hide"), listed.members.single { it.actor.did.value == bob }.labels?.map { it.value })
    }

    @Test
    fun aMembershipThatHeldBannedFreesItsAccountWhenItGoes() = testApplication {
        application { appView(config, db, verifier) }
        riders()
        transaction(db) {
            upsertClubRecord(
                members,
                Nsid.ATGRP_MEMBERSHIP,
                bob,
                json("""{"${'$'}type":"org.atgrp.membership","roles":["banned"],"createdAt":"2026-10-14T07:00:00Z"}"""),
                now,
            )
        }
        assertEquals(true, client.page(bob).basic.viewer?.banned)

        // The club deletes the banned membership and wrote no label: nothing bans him any more.
        transaction(db) { deleteClubRecord(members, Nsid.ATGRP_MEMBERSHIP, bob, now) }
        assertNull(client.page(bob).basic.viewer?.banned)
        val banned =
            decode(client.query(Nsid.CLUB_GET_MEMBERS, "club=$CLUB&banned=true", alice).bodyAsText(), GetMembers.Output.serializer())
        assertEquals(emptyList(), banned.members.map { it.actor.did.value })
    }

    @Test
    fun anAccountTheClubTookDownIsLeftOutOfThreadsAndCommentsButNotForItself() = testApplication {
        application { appView(config, db, verifier) }
        riders()
        thread(alice, "3t1")
        thread(bob, "3t2")
        comment(bob, "3c1", threadUri(alice, "3t1"))
        comment(DAVE, "3c2", threadUri(alice, "3t1"))
        clubLabel(members, "3l1", bob, "!takedown")

        assertEquals(listOf("3t1"), client.threads(alice).threads.map { it.uri.rkey })
        assertEquals(listOf("3c2"), client.comments(alice, threadUri(alice, "3t1")).comments.map { it.uri.rkey })
        assertTrue("3t2" in client.threads(bob).threads.map { it.uri.rkey }, "his own thread is whole to him")
        assertEquals(listOf("3c1", "3c2"), client.comments(bob, threadUri(alice, "3t1")).comments.map { it.uri.rkey })
    }
}
