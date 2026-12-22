package io.github.solcott.activitytracker.data.sites

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.FakeAthletePds
import io.github.solcott.activitytracker.data.activity.OutboxOperations
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.DiveSiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.community.CalendarLocation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject

/** The athlete's dive sites move to sites of kind dive (sites/site-moves), through the outbox, against the fake PDS. */
class SiteMovesTest {
    private val pds = FakeAthletePds()
    private val repo = pds.repo

    private fun diveSite(rkey: String, name: String) {
        val record =
            DiveSiteRecord(
                name,
                lat = 274_000_000,
                lng = 340_000_000,
                radius = 120,
                source = "athlete",
                license = "CC0-1.0",
                createdAt = Instant.parse("2026-11-01T09:00:00Z"),
            )
        pds.stored.getOrPut(repo) { mutableMapOf() }["${Nsid.FEED_DIVE_SITE}/$rkey"] =
            AtJson.encodeToJsonElement(DiveSiteRecord.serializer(), record).jsonObject
    }

    /** A session's moves, with an outbox that runs them. */
    private suspend fun moves(): Pair<SiteMoves, OutboxProcessor> {
        val session = pds.session()
        lateinit var moves: SiteMoves
        val outbox = OutboxProcessor(session.db, session.clients, Logger, Clock.System, OutboxOperations.of { listOf(moves) })
        moves = SiteMoves(session.db, session.clients, outbox, Clock.System, Logger)
        return moves to outbox
    }

    private fun site(rkey: String): SiteRecord =
        AtJson.decodeFromJsonElement(SiteRecord.serializer(), pds.stored.getValue(repo).getValue("${Nsid.FEED_SITE}/$rkey"))

    private fun diveSites() = pds.stored.getValue(repo).keys.filter { it.startsWith(Nsid.FEED_DIVE_SITE + "/") }

    @Test
    fun eachDiveSiteBecomesASiteUnderItsKeyInOneCommit() = runTest {
        diveSite("3ka", "Blue Hole")
        diveSite("3kb", "Shark Reef")
        val (moves, _) = moves()
        assertEquals(listOf("3ka", "3kb"), moves.queueMoves())
        assertEquals(emptyList(), diveSites())
        assertEquals(SiteKind.DIVE, site("3ka").kind)
        assertEquals("Shark Reef", site("3kb").name)
        assertEquals(120, site("3kb").radius, "every field kept")
        assertEquals(
            CalendarLocation.Geo("27.4000000", longitude = "34.0000000", name = "Shark Reef"),
            site("3kb").location,
            "with its community geo",
        )
        assertEquals(
            listOf(
                "put repo ${Nsid.FEED_SITE}/3ka",
                "delete repo ${Nsid.FEED_DIVE_SITE}/3ka",
                "put repo ${Nsid.FEED_SITE}/3kb",
                "delete repo ${Nsid.FEED_DIVE_SITE}/3kb",
            ),
            pds.writes,
            "the site first, each beside its delete",
        )
    }

    @Test
    fun aFailedMoveIsTriedAgainAndDeletesNothingMeanwhile() = runTest {
        diveSite("3ka", "Blue Hole")
        val (moves, outbox) = moves()
        pds.failReadsOf = "${Nsid.FEED_SITE}/3ka"
        moves.queueMoves()
        assertEquals(listOf("${Nsid.FEED_DIVE_SITE}/3ka"), diveSites(), "nothing deleted before the site is written")
        assertEquals(emptyList(), pds.writes)
        pds.failReadsOf = null
        assertEquals(0, outbox.drain())
        assertEquals(emptyList(), diveSites())
        assertEquals("Blue Hole", site("3ka").name)
    }

    @Test
    fun aKeyAlreadyHoldingASiteOnlyLosesItsDiveSite() = runTest {
        diveSite("3ka", "Blue Hole")
        pds.stored.getValue(repo)["${Nsid.FEED_SITE}/3ka"] =
            AtJson.parseToJsonElement(
                    """{"kind":"dive","name":"Moved elsewhere","lat":0,"lng":0,"radius":100,"source":"athlete",""" +
                        """"license":"CC0-1.0","createdAt":"2026-11-01T09:00:00Z"}""",
                )
                .jsonObject
        val (moves, _) = moves()
        moves.queueMoves()
        assertEquals(listOf("delete repo ${Nsid.FEED_DIVE_SITE}/3ka"), pds.writes)
        assertEquals("Moved elsewhere", site("3ka").name, "the site there is left as it is")
    }

    @Test
    fun aDiveSiteThatDoesntDecodeIsNeverQueued() = runTest {
        pds.stored.getOrPut(repo) { mutableMapOf() }["${Nsid.FEED_DIVE_SITE}/3ka"] =
            AtJson.parseToJsonElement("""{"name":"No position"}""").jsonObject
        diveSite("3kb", "Shark Reef")
        assertEquals(listOf("3kb"), moves().first.queueMoves())
        assertEquals(listOf("${Nsid.FEED_DIVE_SITE}/3ka"), diveSites(), "left as it is")
        assertEquals(emptyList(), moves().first.queueMoves(), "and not queued again at the next sign-in")
    }

    @Test
    fun aSecondSignInQueuesNothing() = runTest {
        diveSite("3ka", "Blue Hole")
        diveSite("3kb", "Shark Reef")
        moves().first.queueMoves()
        val written = pds.writes.toList()
        assertEquals(emptyList(), moves().first.queueMoves())
        assertEquals(written, pds.writes)
    }

    @Test
    fun aMoveAlreadyQueuedIsNotQueuedTwice() = runTest {
        diveSite("3ka", "Blue Hole")
        val (moves, _) = moves()
        pds.failReadsOf = "${Nsid.FEED_SITE}/3ka"
        assertEquals(listOf("3ka"), moves.queueMoves())
        assertEquals(emptyList(), moves.queueMoves(), "still queued from the first")
    }
}
