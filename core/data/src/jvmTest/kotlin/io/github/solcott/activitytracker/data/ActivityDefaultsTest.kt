package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.activity.ActivityDefaultsCleanup
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The per-category defaults (`feed/detail-visibility`: "Default visibility per category"), as `ActivityDefaults` reads and saves them. */
class ActivityDefaultsTest {
    private val pds = FakeAthletePds()

    private fun storedDefaults(json: String) {
        pds.stored.getOrPut(Visibility.SELF) { mutableMapOf() }["${Nsid.ACTOR_ACTIVITY_DEFAULTS}/self"] =
            AtJson.parseToJsonElement("""{"${'$'}type":"${Nsid.ACTOR_ACTIVITY_DEFAULTS}",$json}""").jsonObject
    }

    @Test
    fun neverSetStartsEverythingButGearPublic() = runTest {
        val choice = pds.session().defaults.load()!!
        assertEquals(Visibility.PUBLIC, choice.activity)
        assertEquals(DetailCategory.all.associateWith { Visibility.PUBLIC } + (DetailCategory.GEAR to Visibility.SELF), choice.tiers)
    }

    @Test
    fun onlyTheActivityDefaultSetStartsEveryCategoryButGearThere() = runTest {
        storedDefaults(""""visibility":"followers"""")
        assertEquals(
            DetailCategory.all.associateWith { Visibility.FOLLOWERS } + (DetailCategory.GEAR to Visibility.SELF),
            pds.session().defaults.load()!!.tiers,
        )
    }

    @Test
    fun aGearDefaultSetToPublicStartsPublic() = runTest {
        storedDefaults(""""visibility":"public","details":{"gear":"public"}""")
        assertEquals(Visibility.PUBLIC, pds.session().defaults.load()!!.tiers[DetailCategory.GEAR])
    }

    @Test
    fun anOldChartsDefaultIsIgnored() = runTest {
        storedDefaults(""""visibility":"public","chartsVisibility":"self"""")
        assertEquals(VisibilityChoice.PUBLIC, pds.session().defaults.load())
    }

    @Test
    fun aCategoryDefaultIsReadAndCappedAtTheActivity() = runTest {
        storedDefaults(""""visibility":"mutuals","details":{"calories":"public","heartRate":"self"}""")
        val tiers = pds.session().defaults.load()!!.tiers
        assertEquals(Visibility.MUTUALS, tiers[DetailCategory.CALORIES], "capped")
        assertEquals(Visibility.SELF, tiers[DetailCategory.HEART_RATE])
        assertEquals(Visibility.MUTUALS, tiers[DetailCategory.POWER], "unset: the activity's")
    }

    @Test
    fun savingWritesEveryCategoryCappedAndNoChartsDefault() = runTest {
        val s = pds.session()
        val saved = s.defaults.save(VisibilityChoice(Visibility.MUTUALS, mapOf(DetailCategory.CALORIES to Visibility.PUBLIC)))
        assertEquals(Visibility.MUTUALS, saved.tiers[DetailCategory.CALORIES])
        assertEquals(0, s.outbox.drain(), "the queued save is sent")
        val record = pds.stored.getValue(Visibility.SELF).getValue("${Nsid.ACTOR_ACTIVITY_DEFAULTS}/self")
        assertEquals(Visibility.MUTUALS, record.getValue("details").jsonObject.getValue("calories").jsonPrimitive.content)
        assertFalse("chartsVisibility" in record)
        assertEquals(saved, pds.session().defaults.load(), "another device reads the same")
    }

    @Test
    fun aChangeOfflineShowsAtOnceAndKeepsAnotherDevicesCategoryWhenSent() = runTest {
        val phone = pds.session()
        val laptop = pds.session()
        assertEquals(VisibilityChoice.PUBLIC, phone.defaults.load())
        assertEquals(VisibilityChoice.PUBLIC, laptop.defaults.load())
        pds.offline = true
        val shown = phone.defaults.save(VisibilityChoice(Visibility.PUBLIC).withCategory(DetailCategory.HEART_RATE, Visibility.SELF))
        assertEquals(Visibility.SELF, phone.defaults.load()!!.tiers[DetailCategory.HEART_RATE], "shown at once")
        assertEquals(shown, phone.defaults.current.value)
        assertEquals(1, phone.outbox.drain(), "queued until the PDS answers")
        pds.offline = false
        // Meanwhile the laptop sets Power to Followers, and that's sent first.
        laptop.defaults.save(VisibilityChoice(Visibility.PUBLIC).withCategory(DetailCategory.POWER, Visibility.FOLLOWERS))
        assertEquals(0, laptop.outbox.drain())

        assertEquals(0, phone.outbox.drain())
        val read = pds.session().defaults.load()!!
        assertEquals(Visibility.SELF, read.tiers[DetailCategory.HEART_RATE])
        assertEquals(Visibility.FOLLOWERS, read.tiers[DetailCategory.POWER], "the laptop's category is kept")
    }

    /** Every category would be sent, over whatever is stored: nothing is, until the defaults have been read. */
    @Test
    fun aSaveBeforeTheDefaultsCanBeReadQueuesNothing() = runTest {
        storedDefaults(""""visibility":"followers"""")
        val s = pds.session()
        pds.offline = true
        assertNull(s.defaults.loadIfReadable())
        assertTrue(runCatching { s.defaults.save(VisibilityChoice.PUBLIC) }.isFailure)
        assertTrue(s.db.outbox().pending(pds.did.value).isEmpty())
        pds.offline = false
        assertEquals(Visibility.FOLLOWERS, s.defaults.loadIfReadable()?.activity)
    }

    /** feed/activity-visibility, Defaults unreadable: what this device last knew, and nothing (never Public) when it never knew any. */
    @Test
    fun unreadableDefaultsAreTheLastKnownOnThisDeviceElseUnknown() = runTest {
        storedDefaults(""""visibility":"followers","details":{"map":"self"}""")
        val s = pds.session()
        val read = s.defaults.load()
        pds.offline = true

        // The app started again offline, over the same database.
        val restarted = FakeAthletePds.athleteSession(s.db, s.clients)
        assertNull(restarted.defaults.loadIfReadable(), "the record itself can't be read")
        assertEquals(read, restarted.defaults.load())
        assertEquals(Visibility.SELF, restarted.defaults.load()!!.tiers[DetailCategory.MAP])

        assertNull(pds.session().defaults.load(), "a device that never read them")
    }

    @Test
    fun aDefaultSavedHereIsLastKnownAndSigningOutForgetsIt() = runTest {
        val s = pds.session()
        s.defaults.load()
        s.defaults.save(VisibilityChoice(Visibility.MUTUALS))
        pds.offline = true
        assertEquals(Visibility.MUTUALS, FakeAthletePds.athleteSession(s.db, s.clients).defaults.load()?.activity)

        ActivityDefaultsCleanup(s.db).signedOut(pds.did)
        assertNull(FakeAthletePds.athleteSession(s.db, s.clients).defaults.load())
    }

    @Test
    fun aSessionThatCantWriteTheRecordQueuesNothing() = runTest {
        val s = pds.session(scope = "atproto transition:generic")
        assertTrue(runCatching { s.defaults.save(VisibilityChoice(Visibility.MUTUALS)) }.isFailure)
        assertTrue(s.db.outbox().pending(pds.did.value).isEmpty())
    }

    @Test
    fun narrowingTheActivityDragsWiderCategoriesAndWideningLeavesUnsetOnes() {
        val choice =
            VisibilityChoice(
                Visibility.PUBLIC,
                mapOf(DetailCategory.CALORIES to Visibility.PUBLIC, DetailCategory.POWER to Visibility.FOLLOWERS),
            )
        val narrowed = choice.withActivity(Visibility.MUTUALS)
        assertEquals(Visibility.MUTUALS, narrowed.tiers[DetailCategory.CALORIES])
        assertEquals(Visibility.MUTUALS, narrowed.tiers[DetailCategory.POWER])

        val widened = VisibilityChoice(Visibility.FOLLOWERS).withActivity(Visibility.PUBLIC)
        assertEquals(Visibility.FOLLOWERS, widened.tiers[DetailCategory.HEART_RATE])
        assertEquals(Visibility.PUBLIC, widened.activity)
    }

    @Test
    fun wideningAgainGivesEachCategoryBackItsOwnChoice() {
        val choice = VisibilityChoice(Visibility.PUBLIC).withCategory(DetailCategory.POWER, Visibility.FOLLOWERS)
        val roundTrip = choice.withActivity(Visibility.MUTUALS).withActivity(Visibility.PUBLIC)
        assertEquals(choice, roundTrip)
        assertEquals(Visibility.PUBLIC, roundTrip.tiers[DetailCategory.CALORIES])
        assertEquals(Visibility.FOLLOWERS, roundTrip.tiers[DetailCategory.POWER])

        // Part of the way back: each category is capped at the activity, never wider than its own choice.
        val partWay = choice.withActivity(Visibility.SELF).withActivity(Visibility.FOLLOWERS)
        assertEquals(Visibility.FOLLOWERS, partWay.tiers[DetailCategory.CALORIES])
        assertEquals(Visibility.FOLLOWERS, partWay.tiers[DetailCategory.POWER])
    }

    @Test
    fun choosingACategoryWhileNarrowedKeepsTheOthersChoices() {
        val narrowed = VisibilityChoice(Visibility.PUBLIC).withActivity(Visibility.MUTUALS)
        val widened = narrowed.withCategory(DetailCategory.HEART_RATE, Visibility.SELF).withActivity(Visibility.PUBLIC)
        assertEquals(Visibility.SELF, widened.tiers[DetailCategory.HEART_RATE])
        assertEquals(Visibility.PUBLIC, widened.tiers[DetailCategory.MAP])
    }
}
