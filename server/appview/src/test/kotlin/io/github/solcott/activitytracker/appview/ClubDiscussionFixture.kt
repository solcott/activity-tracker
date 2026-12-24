package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.SpaceSync
import io.github.solcott.activitytracker.appview.index.upsertClubThread
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** A club with a synced discussion space, and threads and comments in it as its members' writes would be indexed. */
open class ClubDiscussionFixture : ClubFixture() {
    protected val discussion = SpaceUri.of(Did(CLUB), Nsid.SPACE_CLUB_DISCUSSION, "self")

    /** Lone Peak Riders: alice owns it, bob and dave are members, carol only when [carolJoins]; its discussion space is synced. */
    protected fun riders(membersShown: Boolean = false, carolJoins: Boolean = false) {
        listOf(alice, bob, carol, DAVE).forEach(::profile)
        club(
            CLUB,
            "Lone Peak Riders",
            membersShown = membersShown,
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

    protected fun threadUri(author: String, rkey: String) = "at://$author/${Nsid.CLUB_THREAD}/$rkey"

    /** [author]'s thread [rkey], indexed [minutesIn] minutes after the fixture's start. */
    protected fun thread(author: String, rkey: String, minutesIn: Int = 0, text: String = "Meet at the trailhead", extra: String = "") =
        transaction(db) {
            upsertClubThread(
                discussion,
                Did(author),
                rkey,
                "bafy$rkey",
                json(
                    """{"${'$'}type":"${Nsid.CLUB_THREAD}","title":"Thread $rkey","text":"$text",""" +
                        """"createdAt":"2026-10-14T07:00:00Z"$extra}""",
                ),
                now + minutesIn * 60_000L,
            )
        }

    /** [author]'s comment [rkey] on the thread, indexed [minutesIn] minutes after the fixture's start. */
    protected fun threadComment(author: String, rkey: String, thread: String, minutesIn: Int, extra: String = "") {
        clock.now = Instant.fromEpochMilliseconds(now) + minutesIn.minutes
        runBlocking {
            indexer.discussionWrite(
                discussion,
                Did(author),
                Nsid.FEED_COMMENT,
                rkey,
                "bafy$rkey",
                json(
                    """{"${'$'}type":"${Nsid.FEED_COMMENT}","subject":{"uri":"$thread","cid":"bafythread"},"text":"I'm in",""" +
                        """"createdAt":"2026-10-14T08:00:00Z"$extra}""",
                ),
            )
        }
    }
}
