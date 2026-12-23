package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.selfSpace
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.RaceResultsOptInRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * The racer's choice to be shown on a race's results (segments/race-boards): a `feed.raceResultsOptIn` in their own `self` space, put and
 * deleted through the outbox, shown at once and sent when the outbox drains.
 */
class RaceOptInRepositoryTest : ClubRepositoryFixture() {
    private val event = AtUri.of(club, Nsid.CALENDAR_EVENT, "3krace")

    private suspend fun optIns(): Pair<RaceOptInRepository, OutboxProcessor> {
        repository()
        val writer = OutboxWriter(test.db, test.clients, Clock.System)
        return RaceOptInRepository(test.clients, writer, Clock.System) to OutboxProcessor(test.db, test.clients, Logger)
    }

    private fun spaceCalls(method: String): List<JsonObject> =
        calls
            .filter { it.first == "pds.test" && it.second == method }
            .map { AtJson.parseToJsonElement(it.third).jsonObject }
            .filter { it.str("collection") == Nsid.FEED_RACE_RESULTS_OPT_IN }

    @Test
    fun turningTheChoiceOnPutsTheRecordInSelfAndOffDeletesIt() = runTest {
        val (races, outbox) = optIns()
        assertTrue(races.canChoose)

        races.setShown(event, shown = true, current = null)
        val chosen = races.shownOn(event, served = false)
        assertTrue(chosen.shown, "shown at once, ahead of the AppView")
        val record = assertNotNull(chosen.record)
        assertEquals(0, outbox.drain())

        val put = spaceCalls("com.atproto.space.putRecord").single()
        assertEquals(test.clients.selfSpace.value, put.str("space"))
        assertEquals(record.rkey, put.str("rkey"))
        val written = AtJson.decodeFromJsonElement(RaceResultsOptInRecord.serializer(), put.getValue("record"))
        assertEquals(event, written.event)
        assertTrue(spaceCalls("com.atproto.repo.putRecord").isEmpty())

        // The AppView now agrees: the session forgets its own choice.
        assertEquals(RaceChoice(true, record), races.shownOn(event, served = true, servedRecord = record))
        assertTrue(races.choices.value.isEmpty())

        races.setShown(event, shown = false, current = record)
        assertFalse(races.shownOn(event, served = true, servedRecord = record).shown, "off at once")
        assertEquals(0, outbox.drain())
        val delete = spaceCalls("com.atproto.space.deleteRecord").single()
        assertEquals(record.rkey, delete.str("rkey"))
        assertEquals(test.clients.selfSpace.value, delete.str("space"))
    }

    @Test
    fun aChoiceMadeOfflineIsSentOnALaterDrain() = runTest {
        val (races, outbox) = optIns()
        failing += "com.atproto.space.putRecord" to Nsid.FEED_RACE_RESULTS_OPT_IN

        races.setShown(event, shown = true, current = null)
        assertTrue(races.shownOn(event, served = false).shown)
        assertEquals(1, outbox.drain(), "kept for the next drain")

        failing.clear()
        calls.clear()
        assertEquals(0, outbox.drain())
        assertEquals(1, spaceCalls("com.atproto.space.putRecord").size)
    }

    @Test
    fun turningItOffDeletesTheRecordQueuedThisSession() = runTest {
        val (races, outbox) = optIns()
        races.setShown(event, shown = true, current = null)
        val queued = assertNotNull(races.shownOn(event, served = false).record)

        // The AppView hasn't caught up, so the screen knows of no record; the one queued here is the one deleted.
        races.setShown(event, shown = false, current = null)
        assertEquals(0, outbox.drain())
        assertEquals(queued.rkey, spaceCalls("com.atproto.space.deleteRecord").single().str("rkey"))
    }

    @Test
    fun aDiscardedChoiceIsForgottenEitherWay() = runTest {
        val (races, _) = optIns()
        races.setShown(event, shown = true, current = null)
        races.discarded(assertNotNull(races.shownOn(event, served = false).record))
        assertFalse(races.shownOn(event, served = false).shown)

        val stored = AtUri.of(test.clients.did, Nsid.FEED_RACE_RESULTS_OPT_IN, "3kstored")
        races.setShown(event, shown = false, current = stored)
        races.discarded(stored)
        assertTrue(races.shownOn(event, served = true, servedRecord = stored).shown, "the refused delete left it")
    }
}
