package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.activity.ActivityChanges
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityEdit
import io.github.solcott.activitytracker.data.activity.ActivityMoves
import io.github.solcott.activitytracker.data.activity.ActivityStreams
import io.github.solcott.activitytracker.data.activity.DataKind
import io.github.solcott.activitytracker.data.activity.SetsChange
import io.github.solcott.activitytracker.data.activity.SourceChoice
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Where a workout's sets are stored once the athlete typed or corrected them (feed/set-editor, feed/detail-visibility): in the streams
 * record of the Sets category's tier, their summaries beside them, kept through later edits, moves and a combined activity's rebuilds.
 */
class SetPlacesTest {
    private val pds = FakeAthletePds()
    private val repo = pds.repo
    private val stored = pds.stored

    private val squats = List(2) { WorkoutSet(category = "squat", exercise = "barbell_back_squat", reps = 10, weight = 60_000) }
    private val row = WorkoutSet(category = "row", reps = 8, weight = 40_000)
    private val recorded =
        listOf(
            WorkoutSet(0, elapsed = 40, category = "squat", reps = 10, weight = 60_000),
            WorkoutSet(40, elapsed = 90, rest = true),
            WorkoutSet(130, elapsed = 40, category = "squat", reps = 9, weight = 60_000),
        )

    private fun workout(start: String = "2026-12-12T09:00:00Z", streams: ActivityStreamData? = null) =
        ActivityDraft(
                type = ActivityType(Sport.STRENGTH),
                title = "Leg day",
                description = null,
                startedAt = Instant.parse(start),
                elapsed = 1.hours,
                distanceMeters = null,
                utcOffsetMinutes = 0,
                streams = streams,
            )
            .withVisibility(VisibilityChoice.PUBLIC)

    private fun record(place: String, collection: String, uri: AtUri): JsonObject? = stored[place]?.get("$collection/${uri.rkey}")

    private fun view(uri: AtUri) =
        ActivityView(
            uri = uri,
            cid = Cid("bafyrecx"),
            author = ProfileViewBasic(did = pds.did, handle = Handle("alice.test")),
            record = AtJson.decodeFromJsonElement(ActivityRecord.serializer(), requireNotNull(record(repo, Nsid.FEED_ACTIVITY, uri))),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now(),
            visibility = Visibility.PUBLIC,
        )

    /** The stream data stored for [uri] at [place], or null when it has no streams there. */
    private fun data(place: String, uri: AtUri): ActivityStreamData? {
        val blob = record(place, Nsid.FEED_ACTIVITY_STREAMS, uri)?.getValue("data")?.jsonObject ?: return null
        val cid = blob.getValue("ref").jsonObject.getValue("\$link").jsonPrimitive.content
        return AtJson.decodeFromString(ActivityStreamData.serializer(), pds.blobs.getValue(cid).decodeToString())
    }

    private fun setsAt(tier: String) = VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.SETS to tier))

    private fun count(place: String, collection: String, uri: AtUri): Int? =
        record(place, collection, uri)?.get("setCount")?.jsonPrimitive?.content?.toInt()

    @Test
    fun aManualEntrysFirstSetsMakeItsStreamsAndRemovingThemAllTakesThemAway() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(workout())
        s.outbox.drain()
        assertNull(data(repo, uri))

        s.manager.setVisibility(view(uri), VisibilityChoice.PUBLIC, ActivityChanges(sets = SetsChange(squats + row)))
        s.outbox.drain()
        assertEquals(squats + row, data(repo, uri)?.sets)
        assertEquals(3, count(repo, Nsid.FEED_ACTIVITY, uri))
        assertEquals("1520000", record(repo, Nsid.FEED_ACTIVITY, uri)!!.getValue("setVolume").jsonPrimitive.content)

        s.manager.setVisibility(view(uri), VisibilityChoice.PUBLIC, ActivityChanges(sets = SetsChange(emptyList())))
        s.outbox.drain()
        assertNull(data(repo, uri))
        assertFalse("setPreview" in record(repo, Nsid.FEED_ACTIVITY, uri)!!)
    }

    @Test
    fun aCorrectedRecordedSetKeepsItsTimesAndTheOtherCharts() = runTest {
        val s = pds.session()
        val charts = ActivityStreamData(time = listOf(0, 60, 120), heartRate = listOf(100, 120, 110), sets = recorded)
        val uri = s.activities.publish(workout(streams = charts))
        s.outbox.drain()

        val corrected = recorded.toMutableList().also { it[2] = it[2].copy(reps = 12, weight = 70_000) }
        s.manager.setVisibility(view(uri), VisibilityChoice.PUBLIC, ActivityChanges(sets = SetsChange(corrected)))
        s.outbox.drain()
        assertEquals(charts.copy(sets = corrected), data(repo, uri))
    }

    @Test
    fun narrowerSetsLeaveNothingInTheRepoAndComeBackWhole() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(workout())
        s.outbox.drain()
        s.manager.setVisibility(view(uri), setsAt(Visibility.FOLLOWERS), ActivityChanges(sets = SetsChange(squats)))
        s.outbox.drain()
        assertNull(data(repo, uri))
        assertNull(count(repo, Nsid.FEED_ACTIVITY, uri))
        assertEquals(squats, data(Visibility.FOLLOWERS, uri)?.sets)
        assertEquals(2, count(Visibility.FOLLOWERS, Nsid.FEED_ACTIVITY_DETAILS, uri))

        // A change of who sees something else, with no sets in it, moves them nowhere.
        s.manager.setVisibility(view(uri), setsAt(Visibility.FOLLOWERS))
        s.outbox.drain()
        assertEquals(squats, data(Visibility.FOLLOWERS, uri)?.sets)

        s.manager.setVisibility(view(uri), VisibilityChoice.PUBLIC)
        s.outbox.drain()
        assertEquals(squats, data(repo, uri)?.sets)
        assertEquals(2, count(repo, Nsid.FEED_ACTIVITY, uri))
        assertNull(data(Visibility.FOLLOWERS, uri))
    }

    @Test
    fun anEditCutShortNeverPutsTheNewSetsWiderThanTheirTier() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(workout(streams = ActivityStreamData(time = emptyList(), sets = listOf(row))))
        s.outbox.drain()
        // The repo record's rewrite fails after the followers' copies were written.
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        s.manager.setVisibility(view(uri), setsAt(Visibility.FOLLOWERS), ActivityChanges(sets = SetsChange(squats)))
        assertEquals(1, s.outbox.drain())
        assertEquals(squats, data(Visibility.FOLLOWERS, uri)?.sets)
        assertEquals(listOf(row), data(repo, uri)?.sets, "what was public already, not yet taken away")

        pds.failPutsOf = null
        assertEquals(0, s.rejected.retry(s.rejected.changes.first().single()))
        assertNull(data(repo, uri))
        assertNull(count(repo, Nsid.FEED_ACTIVITY, uri))
        assertEquals(squats, data(Visibility.FOLLOWERS, uri)?.sets)
    }

    @Test
    fun twoOfflineEditsLeaveTheLastAndATitleChangeKeepsThem() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(workout())
        s.outbox.drain()
        val before = view(uri)
        pds.offline = true
        assertNull(s.manager.queuedSets(uri))
        s.manager.setVisibility(before, VisibilityChoice.PUBLIC, ActivityChanges(sets = SetsChange(squats)))
        s.manager.setVisibility(before, VisibilityChoice.PUBLIC, ActivityChanges(sets = SetsChange(squats + row)))
        assertEquals(squats + row, s.manager.queuedSets(uri), "the editor opens on the last")
        // A change of who sees it, and then of its title: neither knows of the sets.
        s.manager.setVisibility(before, setsAt(Visibility.FOLLOWERS))
        assertEquals(squats + row, s.manager.queuedSets(uri))
        pds.offline = false
        s.manager.edit(before, ActivityEdit("Heavy day", description = "", diveSite = null, media = emptyList()))
        assertEquals(0, s.outbox.drain())

        assertEquals("Heavy day", record(repo, Nsid.FEED_ACTIVITY, uri)!!.getValue("title").jsonPrimitive.content)
        assertNull(count(repo, Nsid.FEED_ACTIVITY, uri), "the put is sent after the move, and must not undo it")
        assertEquals(3, count(Visibility.FOLLOWERS, Nsid.FEED_ACTIVITY_DETAILS, uri))
        assertEquals(squats + row, data(Visibility.FOLLOWERS, uri)?.sets)
        assertNull(s.manager.queuedSets(uri))
    }

    @Test
    fun aTitleChangeBehindAQueuedSetEditKeepsItsSummary() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(workout())
        s.outbox.drain()
        val before = view(uri)
        s.manager.setVisibility(before, VisibilityChoice.PUBLIC, ActivityChanges(sets = SetsChange(squats)))
        s.manager.edit(before, ActivityEdit("Heavy day", description = "", diveSite = null, media = emptyList()))
        s.outbox.drain()
        assertEquals(2, count(repo, Nsid.FEED_ACTIVITY, uri))
        assertEquals("Heavy day", record(repo, Nsid.FEED_ACTIVITY, uri)!!.getValue("title").jsonPrimitive.content)
    }

    @Test
    fun anEditShowsAtOnceAndADiscardedOneNoLonger() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(workout())
        s.outbox.drain()
        val before = view(uri)
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        s.manager.setVisibility(before, VisibilityChoice.PUBLIC, ActivityChanges(sets = SetsChange(squats)))
        assertEquals(2, s.feed.state.rewrites.applyTo(before).record.setCount)
        assertEquals(squats, s.feed.localStreams.applyTo(uri, null)?.data?.sets)

        s.outbox.drain()
        s.rejected.discard(s.rejected.changes.first().single())
        assertNull(s.feed.state.rewrites.applyTo(before).record.setCount)
        assertNull(s.feed.localStreams.applyTo(uri, null))
        assertNull(s.manager.queuedSets(uri))
    }

    /** An edit that opened on queued sets, its streams unread: the page keeps the recording's other charts, whatever it shows now. */
    @Test
    fun anEditThatCouldntReadTheStreamsHidesNoOtherChart() = runTest {
        val s = pds.session()
        val charts = ActivityStreamData(time = listOf(0, 60, 120), heartRate = listOf(100, 120, 110), sets = recorded)
        val uri = s.activities.publish(workout(streams = charts))
        s.outbox.drain()
        val served = GetActivityStreams.Output(uri, visibility = Visibility.PUBLIC, channels = listOf("heartRate", "sets"), data = charts)
        val unread = SetsChange(squats + row, streamsRead = false)

        s.manager.setVisibility(view(uri), VisibilityChoice.PUBLIC, ActivityChanges(sets = unread))
        assertEquals(charts, s.feed.localStreams.applyTo(uri, served)?.data, "nothing to lay the sets over")

        s.manager.setVisibility(view(uri), VisibilityChoice.PUBLIC, ActivityChanges(sets = SetsChange(squats, shown = served)))
        s.manager.setVisibility(view(uri), VisibilityChoice.PUBLIC, ActivityChanges(sets = unread))
        assertEquals(charts.copy(sets = squats + row), s.feed.localStreams.applyTo(uri, served)?.data)
    }

    /** Queued by a version whose Sets weren't a category: the move names no tier for them, and must not drop them. */
    @Test
    fun aMoveQueuedBeforeSetsWereACategoryKeepsThem() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(workout(streams = ActivityStreamData(time = emptyList(), sets = squats)))
        s.outbox.drain()
        pds.offline = true
        s.manager.setVisibility(view(uri), VisibilityChoice.PUBLIC)
        val move = s.db.outbox().pending(pds.did.value, requireNotNull(uri.rkey)).single { it.operation == ActivityMoves.KIND }
        val older = requireNotNull(move.payload).replace(""","sets":"public"""", "")
        assertNotEquals(move.payload, older)
        s.db.outbox().insert(move.copy(id = 0, payload = older))
        pds.offline = false
        s.outbox.drain()
        assertEquals(squats, data(repo, uri)?.sets)
        assertEquals(2, count(repo, Nsid.FEED_ACTIVITY, uri))
    }

    /** Two workouts an hour apart, combined, with the second's sets recorded. */
    private suspend fun FakeAthletePds.Session.combined(): AtUri {
        val first = activities.publish(workout("2026-12-12T09:00:00Z", ActivityStreamData(time = emptyList(), sets = squats)))
        val second =
            activities.publish(workout("2026-12-12T11:00:00Z", ActivityStreamData(time = (0..3600 step 10).toList(), sets = recorded)))
        outbox.drain()
        return manager.combine(view(first), view(second)).also { outbox.drain() }
    }

    @Test
    fun aCombinedActivitysEditedSetsStayWhenAMemberJoinsAndMoveWithItsStart() = runTest {
        val s = pds.session()
        val uri = s.combined()
        assertEquals(squats + recorded.map { it.copy(start = it.start!! + 7200) }, data(repo, uri)?.sets)
        assertNull(data(repo, uri)?.setsEdited)

        val edited = listOf(row, recorded[0].copy(start = 7200, reps = 12))
        s.manager.setVisibility(view(uri), VisibilityChoice.PUBLIC, ActivityChanges(sets = SetsChange(edited)))
        s.outbox.drain()
        assertEquals(true, data(repo, uri)?.setsEdited)

        val earlier = s.activities.publish(workout("2026-12-12T08:00:00Z", ActivityStreamData(time = emptyList(), sets = listOf(row))))
        s.outbox.drain()
        s.manager.combine(view(uri), view(earlier))
        s.outbox.drain()
        assertEquals(listOf(row, edited[1].copy(start = 10_800)), data(repo, uri)?.sets, "an hour later in it, as it starts an hour sooner")
        assertEquals(true, data(repo, uri)?.setsEdited)
        assertEquals(2, count(repo, Nsid.FEED_ACTIVITY, uri))
    }

    @Test
    fun aCombinedActivityWithEverySetRemovedStaysWithout() = runTest {
        val s = pds.session()
        val uri = s.combined()
        s.manager.setVisibility(view(uri), VisibilityChoice.PUBLIC, ActivityChanges(sets = SetsChange(emptyList())))
        s.outbox.drain()
        val later = s.activities.publish(workout("2026-12-12T13:00:00Z", ActivityStreamData(time = emptyList(), sets = listOf(row))))
        s.outbox.drain()
        s.manager.combine(view(uri), view(later))
        s.outbox.drain()
        assertEquals(emptyList(), data(repo, uri)?.sets.orEmpty())
        assertEquals(true, data(repo, uri)?.setsEdited)
        assertNull(count(repo, Nsid.FEED_ACTIVITY, uri))
    }

    @Test
    fun aCombinedActivitysEditedSetsStayWhenItsSourcesChange() = runTest {
        val s = pds.session()
        val uri = s.combined()
        s.manager.setVisibility(view(uri), VisibilityChoice.PUBLIC, ActivityChanges(sets = SetsChange(listOf(row))))
        s.outbox.drain()
        s.manager.setSources(view(uri), DataKind.HeartRate, SourceChoice.Exclude)
        assertEquals(listOf(row), data(repo, uri)?.sets)
        assertEquals(true, data(repo, uri)?.setsEdited)
        assertEquals(1, count(repo, Nsid.FEED_ACTIVITY, uri))
    }

    /** From before categories: a Public workout whose one streams record, its sets with it, is Only me. */
    @Test
    fun anOlderWorkoutsSetsStayWhereItsChartsWereUntilTheAthleteWidensThem() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(workout())
        val onlyMe = DetailCategory.all.associateWith { Visibility.SELF }
        val charts = ActivityStreamData(time = listOf(0, 60, 120), heartRate = listOf(100, 120, 110), sets = recorded)
        s.streams.put(uri, ActivityStreams(charts, Visibility.PUBLIC, onlyMe, core = Visibility.SELF))
        s.activities.sync()

        s.manager.setVisibility(view(uri), VisibilityChoice(Visibility.PUBLIC, onlyMe))
        s.outbox.drain()
        assertNull(data(repo, uri)?.sets)
        assertNull(count(repo, Nsid.FEED_ACTIVITY, uri))
        assertEquals(recorded, data(Visibility.SELF, uri)?.sets)

        s.manager.setVisibility(view(uri), VisibilityChoice(Visibility.PUBLIC, onlyMe + (DetailCategory.SETS to Visibility.PUBLIC)))
        s.outbox.drain()
        assertEquals(recorded, data(repo, uri)?.sets)
        assertNull(data(Visibility.SELF, uri)?.sets)
    }

    @Test
    fun anUneditedCombinedActivityTakesANewMembersSets() = runTest {
        val s = pds.session()
        val uri = s.combined()
        val later = s.activities.publish(workout("2026-12-12T13:00:00Z", ActivityStreamData(time = emptyList(), sets = listOf(row))))
        s.outbox.drain()
        s.manager.combine(view(uri), view(later))
        s.outbox.drain()
        assertEquals(6, data(repo, uri)?.sets?.size)
        assertEquals(row, data(repo, uri)?.sets?.last())
    }

    @Test
    fun aMembersFollowersSetsNeverReachAPublicCombination() = runTest {
        val s = pds.session()
        val plain = s.activities.publish(workout("2026-12-12T09:00:00Z"))
        val other = s.activities.publish(workout("2026-12-12T13:00:00Z"))
        val withSets = s.activities.publish(workout("2026-12-12T11:00:00Z"))
        s.manager.setVisibility(view(withSets), setsAt(Visibility.FOLLOWERS), ActivityChanges(sets = SetsChange(squats)))
        s.outbox.drain()
        val uri = s.manager.combine(view(plain), view(other)).also { s.outbox.drain() }
        // Built with no sets, so it has no tier of its own for them: the member's holds.
        s.manager.combine(view(uri), view(withSets))
        s.outbox.drain()
        assertNull(data(repo, uri)?.sets)
        assertNull(count(repo, Nsid.FEED_ACTIVITY, uri))
        assertEquals(squats, data(Visibility.FOLLOWERS, uri)?.sets)
    }
}
