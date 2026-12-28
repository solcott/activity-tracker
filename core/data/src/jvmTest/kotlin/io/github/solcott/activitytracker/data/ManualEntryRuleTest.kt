package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.activityfile.ActivityFileFormat
import io.github.solcott.activitytracker.activityfile.SourceFile
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.DraftSource
import io.github.solcott.activitytracker.data.activity.ManualEntryRule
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
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import io.github.solcott.activitytracker.location.LocationSample
import kotlin.test.Test
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** What a manual entry is (record/manual-entry), read from what the athlete's `self` space and the outbox hold. */
class ManualEntryRuleTest {
    private val pds = FakeAthletePds()
    private val start = Instant.parse("2026-12-08T13:12:00Z")

    private fun draft(source: DraftSource? = null, route: List<LocationSample> = emptyList(), streams: ActivityStreamData? = null) =
        ActivityDraft(
                type = ActivityType(Sport.RUN),
                title = "Run",
                description = null,
                startedAt = start,
                elapsed = 30.minutes,
                source = source,
                route = route,
                streams = streams,
            )
            .withVisibility(VisibilityChoice.PUBLIC)

    private fun file(): DraftSource =
        DraftSource(
            SourceFile(
                stored = byteArrayOf(1, 2, 3),
                compressed = false,
                format = ActivityFileFormat.FIT,
                fileName = "run.fit",
                size = 3,
                key = "run",
            ),
        )

    private suspend fun FakeAthletePds.Session.view(uri: AtUri): ActivityView {
        val queued = db.outbox().pending(pds.did.value, uri.rkey!!).lastOrNull { it.collection == Nsid.FEED_ACTIVITY }?.recordJson
        val json = queued ?: pds.stored.getValue(pds.repo)["${Nsid.FEED_ACTIVITY}/${uri.rkey}"].toString()
        return ActivityView(
            uri = uri,
            cid = Cid("bafyrecx"),
            author = ProfileViewBasic(did = pds.did, handle = Handle("alice.test")),
            record = AtJson.decodeFromString(ActivityRecord.serializer(), json),
            likeCount = 0,
            commentCount = 0,
            indexedAt = start,
            visibility = Visibility.PUBLIC,
        )
    }

    private suspend fun FakeAthletePds.Session.isManual(draft: ActivityDraft): Boolean {
        val view = view(activities.publish(draft))
        return ManualEntryRule(sources, tracks).isManual(view, draft.streams)
    }

    @Test fun typedByHand() = runTest { assertTrue(pds.session().isManual(draft())) }

    @Test
    fun typedSetsAreNotARecording() = runTest {
        val sets = ActivityStreamData(time = emptyList(), sets = listOf(WorkoutSet(category = "squat", reps = 10)))
        assertTrue(pds.session().isManual(draft(streams = sets)))
    }

    @Test fun aWatchFileWithNothingButTotalsIsARecording() = runTest { assertFalse(pds.session().isManual(draft(source = file()))) }

    @Test
    fun aPhoneRecordingHasATrackOrSamples() = runTest {
        val route = List(20) { LocationSample(40.0 + it * 0.001, -111.0, null, null, null, start + it.minutes) }
        assertFalse(pds.session().isManual(draft(route = route)))
        assertFalse(pds.session().isManual(draft(streams = ActivityStreamData(time = listOf(0, 60), heartRate = listOf(90, 100)))))
    }

    @Test
    fun oneStillInTheOutboxAnswersFromWhatIsQueued() = runTest {
        val s = pds.session()
        pds.offline = true
        val imported = s.view(s.activities.publish(draft(source = file())))
        assertFalse(ManualEntryRule(s.sources, s.tracks).isManual(imported, null))
    }

    @Test
    fun aCombinedActivityIsNotOne() = runTest {
        val s = pds.session()
        val view = s.view(s.activities.publish(draft()))
        val members = listOf(view.uri, AtUri("${view.uri.value}b"))
        val combined = view.copy(record = view.record.copy(combined = CombinedActivity(members = members)))
        assertFalse(ManualEntryRule(s.sources, s.tracks).isManual(combined, null))
    }

    @Test
    fun aFailedReadIsNeverAYesAndAnAnswerIsKept() = runTest {
        val s = pds.session()
        val view = s.view(s.activities.publish(draft()))
        s.outbox.drain()
        val rule = ManualEntryRule(s.sources, s.tracks)
        pds.offline = true
        assertFails { rule.isManual(view, null) }
        pds.offline = false
        assertTrue(rule.isManual(view, null))
        pds.offline = true
        assertTrue(rule.isManual(view, null), "once answered, it needs no connection")
    }
}
