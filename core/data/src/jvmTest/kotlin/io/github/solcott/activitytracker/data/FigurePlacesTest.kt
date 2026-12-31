package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.activity.ActivityChanges
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityEdit
import io.github.solcott.activitytracker.data.activity.ActivityMoves
import io.github.solcott.activitytracker.data.activity.DiveChange
import io.github.solcott.activitytracker.data.activity.FigureEdit
import io.github.solcott.activitytracker.data.activity.FiguresChange
import io.github.solcott.activitytracker.data.activity.SetsChange
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.data.activity.withFigures
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.GoalMet
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.location.LocationSample
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** Where a manual entry's figures are stored once the athlete corrects them (record/manual-entry, feed/detail-visibility). */
class FigurePlacesTest {
    private val pds = FakeAthletePds()
    private val repo = pds.repo
    private val start = Instant.parse("2026-12-08T13:12:34Z")

    private fun entry(at: Instant = start, minutes: Int = 50, meters: Double? = 10_000.0) =
        ActivityDraft(
                type = ActivityType(Sport.RUN),
                title = "Run",
                description = null,
                startedAt = at,
                elapsed = minutes.minutes,
                distanceMeters = meters,
                movingSeconds = minutes * 60L,
                utcOffsetMinutes = -420,
            )
            .withVisibility(VisibilityChoice.PUBLIC)

    private fun record(uri: AtUri, place: String = repo): ActivityRecord? =
        pds.stored[place]?.get("${Nsid.FEED_ACTIVITY}/${uri.rkey}")?.let { AtJson.decodeFromJsonElement(ActivityRecord.serializer(), it) }

    private fun details(uri: AtUri, tier: String): ActivityDetailsRecord? =
        pds.stored[tier]?.get("${Nsid.FEED_ACTIVITY_DETAILS}/${uri.rkey}")?.let {
            AtJson.decodeFromJsonElement(ActivityDetailsRecord.serializer(), it)
        }

    private fun view(uri: AtUri, combinedInto: AtUri? = null) =
        ActivityView(
            uri = uri,
            cid = Cid("bafyrecx"),
            author = ProfileViewBasic(did = pds.did, handle = Handle("alice.test")),
            record = requireNotNull(record(uri)),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now(),
            visibility = Visibility.PUBLIC,
            combinedInto = combinedInto,
        )

    private suspend fun FakeAthletePds.Session.saved(draft: ActivityDraft = entry()): AtUri =
        activities.publish(draft).also { outbox.drain() }

    private fun only(category: String, tier: String) = VisibilityChoice(Visibility.PUBLIC, mapOf(category to tier))

    private fun title(text: String) = ActivityEdit(text, description = "", diveSite = null, media = emptyList())

    // What one change does to a record

    @Test
    fun eachFigureIsSetAndClearedAloneAndTheRestStay() {
        val stored =
            entry()
                .toRecord(start)
                .copy(elevationGain = 90, avgTemperature = 101, avgHeartRate = 140, maxHeartRate = 160, avgPower = 200, calories = 500)
        val seven = FigureEdit(7)
        val none = FigureEdit(null)
        assertEquals(stored.copy(elevationGain = 7), stored.withFigures(FiguresChange(elevationGain = seven)))
        assertEquals(stored.copy(elevationGain = null), stored.withFigures(FiguresChange(elevationGain = none)))
        assertEquals(stored.copy(avgTemperature = 7), stored.withFigures(FiguresChange(avgTemperature = seven)))
        assertEquals(stored.copy(avgTemperature = null), stored.withFigures(FiguresChange(avgTemperature = none)))
        assertEquals(stored.copy(avgHeartRate = 7), stored.withFigures(FiguresChange(avgHeartRate = seven)))
        assertEquals(stored.copy(avgHeartRate = null), stored.withFigures(FiguresChange(avgHeartRate = none)))
        assertEquals(stored.copy(maxHeartRate = 7), stored.withFigures(FiguresChange(maxHeartRate = seven)))
        assertEquals(stored.copy(maxHeartRate = null), stored.withFigures(FiguresChange(maxHeartRate = none)))
        assertEquals(stored.copy(avgPower = 7), stored.withFigures(FiguresChange(avgPower = seven)))
        assertEquals(stored.copy(avgPower = null), stored.withFigures(FiguresChange(avgPower = none)))
        assertEquals(stored.copy(calories = 7), stored.withFigures(FiguresChange(calories = seven)))
        assertEquals(stored.copy(calories = null), stored.withFigures(FiguresChange(calories = none)))
        assertEquals(stored, stored.withFigures(null))
    }

    @Test
    fun durationAndDistanceGiveTheMovingTimeAndSpeed() {
        val stored = entry().toRecord(start).copy(maxSpeed = 5000)
        val longer = stored.withFigures(FiguresChange(elapsedTime = 4000))
        assertEquals(listOf(4000L, 4000L, 2500L), listOf(longer.elapsedTime, longer.movingTime, longer.avgSpeed))
        assertEquals(start, longer.startedAt, "the end moves, not the start")
        val shorter = stored.withFigures(FiguresChange(distance = FigureEdit(6000)))
        assertEquals(listOf(3000L, 2000L), listOf(shorter.movingTime, shorter.avgSpeed))
        val without = stored.withFigures(FiguresChange(distance = FigureEdit(null)))
        assertNull(without.distance)
        assertNull(without.avgSpeed)
        assertNull(without.maxSpeed)
    }

    @Test
    fun anotherFigureLeavesACopysOwnMovingTimeAndSpeed() {
        val copy = entry().toRecord(start).copy(movingTime = 2700, avgSpeed = 3703)
        val changed = copy.withFigures(FiguresChange(startedAt = start - 1.minutes, calories = FigureEdit(400)))
        assertEquals(listOf(2700L, 3703L), listOf(changed.movingTime, changed.avgSpeed))
        assertEquals(start - 1.minutes, changed.startedAt, "to the second")
        assertEquals(2700, copy.withFigures(FiguresChange(distance = FigureEdit(5000))).movingTime, "the duration didn't change")
    }

    // Where each is stored

    @Test
    fun aFigureNarrowerThanTheActivityNeverReachesTheRepo() = runTest {
        val cases =
            listOf(
                Triple(DetailCategory.HEART_RATE, FiguresChange(avgHeartRate = FigureEdit(150), maxHeartRate = FigureEdit(170)), "150,170"),
                Triple(DetailCategory.POWER, FiguresChange(avgPower = FigureEdit(210)), "210"),
                Triple(DetailCategory.CALORIES, FiguresChange(calories = FigureEdit(640)), "640"),
                Triple(DetailCategory.SPEED, FiguresChange(distance = FigureEdit(6000)), "2000"),
            )
        for ((category, change, expected) in cases) {
            val s = pds.session()
            val uri = s.saved()
            s.manager.setVisibility(view(uri), only(category, Visibility.SELF), ActivityChanges(figures = change))
            s.outbox.drain()
            fun of(hr: Int?, max: Int?, power: Int?, kcal: Int?, speed: Long?) =
                when (category) {
                    DetailCategory.HEART_RATE -> listOfNotNull(hr, max)
                    DetailCategory.POWER -> listOfNotNull(power)
                    DetailCategory.CALORIES -> listOfNotNull(kcal)
                    else -> listOfNotNull(speed)
                }.joinToString(",")
            val public = assertNotNull(record(uri))
            assertEquals("", of(public.avgHeartRate, public.maxHeartRate, public.avgPower, public.calories, public.avgSpeed), category)
            val own = assertNotNull(details(uri, Visibility.SELF), category)
            assertEquals(expected, of(own.avgHeartRate, own.maxHeartRate, own.avgPower, own.calories, own.avgSpeed), category)
        }
    }

    @Test
    fun aHiddenStartKeepsOnlyItsNewDayInTheRepo() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val moved = Instant.parse("2026-12-07T14:10:00Z")
        s.manager.setVisibility(
            view(uri),
            only(DetailCategory.START_TIME, Visibility.SELF),
            ActivityChanges(figures = FiguresChange(startedAt = moved)),
        )
        s.outbox.drain()
        assertEquals(Instant.parse("2026-12-07T07:00:00Z"), record(uri)?.startedAt, "midnight on its own clock")
        assertEquals(moved, details(uri, Visibility.SELF)?.startedAt)
        assertEquals(-420, record(uri)?.utcOffset)
    }

    // Through the outbox

    @Test
    fun aTitleChangedBehindAQueuedFigureKeepsIt() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val before = view(uri)
        s.manager.setVisibility(before, VisibilityChoice.PUBLIC, ActivityChanges(figures = FiguresChange(distance = FigureEdit(1020))))
        s.manager.edit(before, title("Hills"))
        s.outbox.drain()
        assertEquals(1020, record(uri)?.distance)
        assertEquals("Hills", record(uri)?.title)
        assertNull(s.manager.queuedFigures(uri))
    }

    @Test
    fun twoOfflineEditsOfDifferentFiguresBothLast() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val before = view(uri)
        pds.offline = true
        val hidden = only(DetailCategory.HEART_RATE, Visibility.SELF)
        s.manager.setVisibility(
            before,
            hidden,
            ActivityChanges(figures = FiguresChange(distance = FigureEdit(1020), avgHeartRate = FigureEdit(150))),
        )
        s.manager.setVisibility(
            before,
            hidden,
            ActivityChanges(figures = FiguresChange(distance = FigureEdit(1030), calories = FigureEdit(90))),
        )
        assertEquals(
            FiguresChange(distance = FigureEdit(1030), avgHeartRate = FigureEdit(150), calories = FigureEdit(90)),
            s.manager.queuedFigures(uri),
            "the form opens from both",
        )
        val shown = s.feed.state.rewrites.applyTo(before).effectiveRecord()
        assertEquals("1030 150 90", "${shown.distance} ${shown.avgHeartRate} ${shown.calories}", "her own page, private ones too")

        pds.offline = false
        s.outbox.drain()
        assertEquals("1030 null 90", record(uri)?.let { "${it.distance} ${it.avgHeartRate} ${it.calories}" })
        assertEquals(150, details(uri, Visibility.SELF)?.avgHeartRate)
    }

    @Test
    fun aGoalTheOldFiguresMetIsNotSaidOfTheNewOnes() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val met = view(uri).copy(goalsMet = listOf(GoalMet(kind = "volume", measure = "distance", every = "week")))
        s.manager.edit(met, title("Hills"))
        assertEquals(met.goalsMet, s.feed.state.rewrites.applyTo(met).goalsMet, "a title changes nothing a goal counts")
        s.manager.setVisibility(met, VisibilityChoice.PUBLIC, ActivityChanges(figures = FiguresChange(distance = FigureEdit(1020))))
        assertNull(s.feed.state.rewrites.applyTo(met).goalsMet)
    }

    // A typed dive's figures and its site, saved by two paths (feed/dive-editor)

    private val dive = entry(meters = null).copy(type = ActivityType(Sport.DIVE), dive = ActivityDive(maxDepth = 1800, site = "Blue Hole"))

    private fun site(name: String) = ActivityEdit("Dive", description = "", diveSite = name, media = emptyList())

    private fun depths(max: Long? = null, avg: Long? = null) =
        FiguresChange(dive = DiveChange(maxDepth = max?.let(::FigureEdit), avgDepth = avg?.let(::FigureEdit)))

    @Test
    fun aDivesSiteAndFiguresBothLastInEitherOrder() = runTest {
        for (siteFirst in listOf(true, false)) {
            for (cut in listOf(false, true)) {
                val s = pds.session()
                val uri = s.saved(dive)
                val before = view(uri)
                // Only the figures can be changed offline: a site's edit reads the record first.
                suspend fun figures() {
                    pds.offline = cut
                    s.manager.setVisibility(before, VisibilityChoice.PUBLIC, ActivityChanges(figures = depths(max = 3020)))
                    pds.offline = false
                }
                if (!siteFirst) figures()
                s.manager.edit(before, site("Dean's"))
                if (siteFirst) figures()
                s.outbox.drain()
                assertEquals(ActivityDive(maxDepth = 3020, site = "Dean's"), record(uri)?.dive, "site first $siteFirst, cut $cut")
            }
        }
    }

    @Test
    fun twoOfflineDiveEditsBothLast() = runTest {
        val s = pds.session()
        val uri = s.saved(dive)
        val before = view(uri)
        pds.offline = true
        s.manager.setVisibility(before, VisibilityChoice.PUBLIC, ActivityChanges(figures = depths(max = 3020)))
        s.manager.setVisibility(before, VisibilityChoice.PUBLIC, ActivityChanges(figures = depths(avg = 1450)))
        pds.offline = false
        s.outbox.drain()
        assertEquals(ActivityDive(maxDepth = 3020, avgDepth = 1450, site = "Blue Hole"), record(uri)?.dive)
    }

    @Test
    fun aDiscardedEditIsNoLongerShown() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val before = view(uri)
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        val choice = only(DetailCategory.CALORIES, Visibility.SELF)
        s.manager.setVisibility(
            before,
            choice,
            ActivityChanges(figures = FiguresChange(distance = FigureEdit(1), calories = FigureEdit(90))),
        )
        s.outbox.drain()
        s.rejected.discard(s.rejected.changes.first().single())
        assertEquals(before.record, s.feed.state.rewrites.applyTo(before).effectiveRecord())
        assertNull(s.manager.queuedFigures(uri))
    }

    @Test
    fun aMoveQueuedBeforeFiguresMeansWhatItDid() = runTest {
        val s = pds.session()
        val uri = s.saved()
        pds.offline = true
        s.manager.setVisibility(view(uri), VisibilityChoice.PUBLIC)
        val payload = s.db.outbox().pending(pds.did.value).single { it.operation == ActivityMoves.KIND }.payload!!
        assertTrue("figures" !in payload && "edited" !in payload, "the same row an earlier version wrote: $payload")
        val before = record(uri)
        pds.offline = false
        s.outbox.drain()
        assertEquals(before, record(uri))
    }

    @Test
    fun aRecordingItTurnsOutToBeKeepsItsFigures() = runTest {
        val s = pds.session()
        val route = List(20) { LocationSample(40.0 + it * 0.001, -111.0, null, null, null, start + it.minutes) }
        // A track in `self` alone, as when the map is hidden: nothing on the record shows it.
        val hidden = VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.MAP to Visibility.SELF))
        val uri = s.saved(entry().copy(route = route, gpx = "<gpx/>".encodeToByteArray()).withVisibility(hidden))
        s.manager.setVisibility(
            view(uri),
            only(DetailCategory.CALORIES, Visibility.SELF),
            ActivityChanges(figures = FiguresChange(elapsedTime = 60)),
        )
        s.outbox.drain()
        assertEquals(3000, record(uri)?.elapsedTime)
        assertEquals(0, s.db.outbox().pending(pds.did.value).size, "the rest of the move was applied")
    }

    // In a combined activity

    private suspend fun FakeAthletePds.Session.combined(): Pair<AtUri, AtUri> {
        val warmUp = saved(entry(meters = 5_000.0, minutes = 25))
        val race = saved(entry(at = start + 40.minutes, meters = 10_000.0, minutes = 45))
        val both = manager.combine(view(race), view(warmUp))
        outbox.drain()
        return warmUp to both
    }

    @Test
    fun aMembersFiguresRebuildItsCombinedActivity() = runTest {
        val s = pds.session()
        val (warmUp, both) = s.combined()
        assertEquals(15_000, record(both)?.distance)
        s.manager.edit(view(both), title("Race day"))
        s.manager.setVisibility(view(both), only(DetailCategory.SPEED, Visibility.FOLLOWERS))
        s.outbox.drain()

        val entry = view(warmUp, combinedInto = both)
        val rebuild = assertNotNull(s.manager.readForRebuild(entry))
        val change = FiguresChange(startedAt = start - 10.minutes, distance = FigureEdit(3_000))
        s.manager.setVisibility(entry, VisibilityChoice.PUBLIC, ActivityChanges(figures = change, rebuild = rebuild))
        s.outbox.drain()

        assertEquals(3_000, record(warmUp)?.distance)
        val rebuilt = assertNotNull(record(both))
        assertEquals(13_000, rebuilt.distance)
        assertEquals(start - 10.minutes, rebuilt.startedAt)
        assertEquals("Race day", rebuilt.title)
        assertNull(rebuilt.avgSpeed, "its details stay where they were")
        assertNotNull(details(both, Visibility.FOLLOWERS)?.avgSpeed)
    }

    @Test
    fun aRebuildKeepsEditedSetsAndChosenSources() = runTest {
        val s = pds.session()
        val (warmUp, both) = s.combined()
        val sets = listOf(WorkoutSet(category = "squat", reps = 10))
        s.manager.setVisibility(view(both), VisibilityChoice.PUBLIC, ActivityChanges(sets = SetsChange(sets)))
        s.outbox.drain()
        val sources = record(both)?.combined?.sources

        val entry = view(warmUp, combinedInto = both)
        val rebuild = s.manager.readForRebuild(entry)
        s.manager.setVisibility(
            entry,
            VisibilityChoice.PUBLIC,
            ActivityChanges(figures = FiguresChange(distance = FigureEdit(3_000)), rebuild = rebuild),
        )
        s.outbox.drain()
        assertEquals(1, record(both)?.setCount)
        assertEquals(sources, record(both)?.combined?.sources)
    }

    @Test
    fun offlineAMembersEditQueuesNothing() = runTest {
        val s = pds.session()
        val (warmUp, both) = s.combined()
        val entry = view(warmUp, combinedInto = both)
        pds.offline = true
        assertFails { s.manager.readForRebuild(entry) }
        assertTrue(s.db.outbox().pending(pds.did.value).isEmpty())
        assertNull(s.manager.queuedFigures(warmUp))
    }
}
