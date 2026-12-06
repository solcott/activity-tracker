package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.data.FakeAthletePds
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.ClubPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.RKEY
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/**
 * The athlete's club feed choices (clubs/club-feed): kept in their `self` space only, each save keeping what another device saved since, a
 * failed save keeping the earlier choice, and nothing written for a session whose grant predates the record.
 */
class ClubPrefsRepositoryTest {
    private val pds = FakeAthletePds()
    private val key = "${Nsid.ACTOR_CLUB_PREFS}/${ClubPrefsRecord.RKEY}"
    private val clock =
        object : Clock {
            override fun now() = Instant.parse("2026-12-03T12:00:00Z")
        }
    private val lonePeak = Did("did:plc:lonepeak")
    private val nordic = Did("did:plc:nordic")

    /** Every session [prefs] opened, each a device whose queued saves [sent] sends. */
    private val sessions = mutableListOf<FakeAthletePds.Session>()

    /** A device's choices, opened once what the others queued is sent, as when they're online. */
    private suspend fun prefs(scope: String? = null): ClubPrefsRepository {
        sent()
        val session = pds.session(scope).also { sessions += it }
        return ClubPrefsRepository(session.clients, clock, session.selfRecords)
    }

    /** Sends what every device queued, and says it all went. */
    private suspend fun sent() = sessions.forEach { assertEquals(0, it.outbox.drain()) }

    /** The record as stored once every device's queued saves are sent. */
    private suspend fun stored(): ClubPrefsRecord? = sent().let { storedNow() }

    private fun storedNow(): ClubPrefsRecord? =
        pds.stored[AthleteSpace.SELF]?.get(key)?.let { AtJson.decodeFromJsonElement(ClubPrefsRecord.serializer(), it) }

    @Test
    fun noRecordShowsEveryClubByDefault() = runTest {
        val choices = prefs().load()
        assertEquals(ClubFeedChoices.DEFAULT, choices)
        assertTrue(choices.shownIn(lonePeak))
    }

    @Test
    fun oneClubOffIsKeptInSelfOnly() = runTest {
        val repo = prefs()
        repo.setShownIn(lonePeak, false)

        assertEquals(listOf(lonePeak), stored()?.hiddenClubs)
        assertNull(pds.stored[pds.repo]?.get(key), "never in the public repo")
        assertFalse(prefs().load().shownIn(lonePeak), "another session reads it")
        assertTrue(prefs().load().shownIn(nordic), "other clubs unchanged")

        repo.setShownIn(lonePeak, true)
        assertNull(stored()?.hiddenClubs, "back on leaves no list")
    }

    @Test
    fun aSaveKeepsWhatAnotherDeviceSavedSince() = runTest {
        val here = prefs()
        here.load()
        prefs().setShowByDefault(false)

        here.setShownIn(nordic, false)
        assertEquals(true, stored()?.hideByDefault, "the other device's default stays")
        assertEquals(listOf(nordic), stored()?.hiddenClubs)
    }

    @Test
    fun aChoiceOfflineShowsAtOnceAndIsSentLater() = runTest {
        val repo = prefs()
        repo.load()
        pds.offline = true

        repo.setShownIn(lonePeak, false)
        assertFalse(repo.current.value!!.shownIn(lonePeak), "shown at once")
        assertEquals(1, sessions.single().outbox.drain(), "queued until the PDS answers")
        pds.offline = false
        assertNull(storedNow(), "not sent yet")
        assertEquals(listOf(lonePeak), stored()?.hiddenClubs)
    }

    @Test
    fun aClubAnotherDeviceTurnedOffStaysOffWhenAnOlderViewTurnsOneOn() = runTest {
        val here = prefs()
        here.setShownIn(nordic, false)
        sent()
        // This device last saw only Nordic off; another turns Lone Peak off meanwhile.
        prefs().setShownIn(lonePeak, false)
        sent()
        here.setShownIn(nordic, true)
        assertEquals(listOf(lonePeak), stored()?.hiddenClubs, "only Nordic changed: Lone Peak stays hidden")
    }

    @Test
    fun leavingStatsIsSavedBesideTheFeedChoices() = runTest {
        val repo = prefs()
        repo.setShownIn(nordic, false)
        repo.setClubStatsHidden(lonePeak, true)

        assertEquals(listOf(lonePeak), stored()?.statsHiddenClubs)
        assertEquals(listOf(nordic), stored()?.hiddenClubs, "the feed choice stays")
        assertFalse(prefs().load().listedInStats(lonePeak))
        assertTrue(prefs().load().listedInStats(nordic))

        repo.setStatsHidden(true)
        assertEquals(true, stored()?.statsHidden)
        assertFalse(prefs().load().listedInStats(nordic), "off for every club")

        repo.setStatsHidden(false)
        repo.setClubStatsHidden(lonePeak, false)
        assertNull(stored()?.statsHidden, "back on leaves no flag")
        assertNull(stored()?.statsHiddenClubs)
        assertEquals(listOf(nordic), stored()?.hiddenClubs)
    }

    @Test
    fun aFeedSaveKeepsStatsChoicesFromAnotherDevice() = runTest {
        val here = prefs()
        here.load()
        prefs().setStatsHidden(true)

        here.setShownIn(lonePeak, false)
        assertEquals(true, stored()?.statsHidden)
    }

    @Test
    fun aGrantWithoutTheRecordCantUseIt() = runTest {
        val scope = "atproto transition:generic space:${Nsid.SPACE_ATHLETE}?collection=${Nsid.ACTOR_SEGMENT_PREFS}"
        val repo = prefs(scope)

        assertFalse(repo.canUse)
        assertEquals(ClubFeedChoices.DEFAULT, repo.load())
        assertTrue(runCatching { repo.setShownIn(lonePeak, false) }.isFailure)
        assertTrue(sessions.single().db.outbox().pending(pds.did.value).isEmpty(), "nothing queued")
        assertNull(stored())
    }

    @Test
    fun beingListedIsSavedBesideTheOtherChoices() = runTest {
        val repo = prefs()
        repo.setShownIn(nordic, false)
        assertFalse(prefs().load().shownToNonMembers(lonePeak), "nobody is listed without choosing to be")

        repo.setListedIn(lonePeak, true)
        assertEquals(listOf(lonePeak), stored()?.listedClubs)
        assertEquals(listOf(nordic), stored()?.hiddenClubs, "the feed choice stays")
        assertNull(pds.stored[pds.repo]?.get(key), "never in the public repo")
        assertTrue(prefs().load().shownToNonMembers(lonePeak), "another session reads it")

        prefs().setStatsHidden(true)
        repo.setListedIn(lonePeak, false)
        assertNull(stored()?.listedClubs, "off leaves no list")
        assertEquals(true, stored()?.statsHidden, "another device's choice kept")
    }

    @Test
    fun theListingQuestionIsAskedOncePerAccountAndClub() = runTest {
        val db = inMemoryDatabase()
        val asks = ClubListingAsks(db)
        val athlete = Did("did:plc:alice")
        assertFalse(asks.asked(athlete, lonePeak))

        asks.markAsked(athlete, lonePeak)
        assertTrue(ClubListingAsks(db).asked(athlete, lonePeak), "kept on the device")
        assertFalse(asks.asked(athlete, nordic))
        assertFalse(asks.asked(Did("did:plc:bob"), lonePeak), "per account")
        assertNull(storedNow(), "Not now writes no record")
        db.close()
    }
}
