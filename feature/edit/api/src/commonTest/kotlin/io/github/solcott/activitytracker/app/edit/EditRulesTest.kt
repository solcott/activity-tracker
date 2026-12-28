package io.github.solcott.activitytracker.app.edit

import io.github.solcott.activitytracker.app.record.DiveTypes
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.visibility.CategoryVisibility
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf

class EditRulesTest {
    private val did = Did("did:plc:alice")

    private fun view(record: ActivityRecord) =
        ActivityView(
            uri = AtUri.of(did, Nsid.FEED_ACTIVITY, "3kride"),
            cid = Cid("bafyride"),
            author = ProfileViewBasic(did = did, handle = Handle("alice.test")),
            record = record,
            likeCount = 0,
            commentCount = 0,
            indexedAt = Instant.parse("2026-10-01T09:00:00Z"),
            visibility = Visibility.FOLLOWERS,
        )

    private val ride =
        ActivityRecord(
            Sport.RIDE,
            startedAt = Instant.parse("2026-10-01T07:00:00Z"),
            elapsedTime = 6130,
            createdAt = Instant.parse("2026-10-01T09:00:00Z"),
            title = "Morning ride",
            distance = 42300,
            polyline = "_p~iF~ps|U_ulLnnqC_mqNvxq`@",
            device = "Edge 840",
        )

    // Sport

    @Test
    fun aDiveIsOfferedOnlyDiveTypes() {
        val dive = ActivityType(Sport.DIVE, SubSport.SINGLE_GAS)
        assertEquals(DiveTypes.Only, EditSport.dives(dive))
        assertTrue(EditSport.offers(dive, ActivityType(Sport.DIVE, SubSport.CCR)))
        assertFalse(EditSport.offers(dive, ActivityType(Sport.SWIM)))
    }

    @Test
    fun aRunIsOfferedNoDiveType() {
        val run = ActivityType(Sport.RUN)
        assertEquals(DiveTypes.None, EditSport.dives(run))
        assertFalse(EditSport.offers(run, ActivityType(Sport.DIVE)))
        assertTrue(EditSport.offers(run, ActivityType(Sport.RIDE, SubSport.GRAVEL)))
    }

    // Save bar

    @Test
    fun changesAreCountedAndNamedInTheFormsOrder() {
        val changes = EditChange.of(setOf(EditPart.Visibility, EditPart.Title))
        assertEquals(listOf(EditPart.Title, EditPart.Visibility), changes.map { it.part })
        assertEquals(AppText.count("edit_changes", 2), EditActivityTexts.changesTitle(changes))
        assertEquals(
            AppText.named("text_list_pair", AppText.named("edit_change_title"), AppText.named("edit_change_visibility")),
            EditActivityTexts.changesLine(changes),
        )
    }

    @Test
    fun noChangesSayThereIsNothingToSave() {
        assertEquals(AppText.named("edit_no_changes"), EditActivityTexts.changesTitle(emptyList()))
        assertEquals(AppText.named("edit_nothing_to_save"), EditActivityTexts.changesLine(emptyList()))
    }

    // The recording

    @Test
    fun aRideOffersEveryRowWithItsSummaries() {
        val recording =
            assertNotNull(
                EditRecording.of(
                    view(ride),
                    streamsAnswered = true,
                    streams = ActivityStreamData(time = listOf(0, 1)),
                    canCombine = true,
                    canInvite = true,
                    invitees = listOf("Erin"),
                    locked = false,
                ),
            )
        assertTrue(recording.offersTrim && recording.offersCombine && recording.offersPeople)
        assertEquals(
            AppText.dotted(AppText.written("1:42:10"), StatText(42300.0)),
            recording.trimSummary(UnitSystem.Metric),
        )
        assertEquals(AppText.written("Edge 840"), recording.combineSummary())
        assertEquals(AppText.written("Erin"), recording.peopleSummary())
    }

    @Test
    fun aDiveOffersNoTrim() {
        val dive = ride.copy(sport = Sport.DIVE, dive = ActivityDive(maxDepth = 1800))
        val recording =
            assertNotNull(
                EditRecording.of(view(dive), true, ActivityStreamData(time = listOf(0)), canCombine = true, canInvite = false, null, false),
            )
        assertFalse(recording.offersTrim)
        assertNull(recording.peopleSummary())
    }

    @Test
    fun onlyAnActivityWithSomethingRecordedOffersATrim() {
        fun offers(record: ActivityRecord, streams: ActivityStreamData?) =
            EditRecording.of(view(record), true, streams, canCombine = true, canInvite = false, null, false)?.offersTrim
        assertEquals(true, offers(ride, null), "a track alone")
        val typed = ride.copy(polyline = null, device = null)
        assertEquals(true, offers(typed, ActivityStreamData(time = listOf(0, 60), heartRate = listOf(90, 95))))
        assertEquals(false, offers(typed, null), "a manual entry")
        val sets = ActivityStreamData(time = emptyList(), sets = listOf(WorkoutSet(category = "squat", reps = 10)))
        assertEquals(false, offers(typed, sets), "typed sets aren't a recording")
    }

    @Test
    fun aManualEntryWithNothingToOpenHasNoRecordingRows() {
        val manual = ride.copy(polyline = null, device = null, combined = null, dive = ActivityDive())
        assertNull(EditRecording.of(view(manual), true, null, canCombine = false, canInvite = false, invitees = null, locked = false))
    }

    @Test
    fun aCombinedActivityNamesItsRecordingsAndNoOneAdded() {
        val recording =
            EditRecording(
                offersTrim = false,
                offersCombine = true,
                offersPeople = true,
                elapsedSeconds = 60,
                distanceMeters = null,
                device = "Edge 840",
                members = 2,
                invitees = persistentListOf(),
            )
        assertEquals(AppText.count("edit_recordings", 2), recording.combineSummary())
        assertEquals(AppText.named("edit_people_none"), recording.peopleSummary())
        assertEquals(AppText.written("1:00"), recording.trimSummary(UnitSystem.Metric))
    }

    // Preview

    private fun fields(map: String = Visibility.FOLLOWERS, start: String = Visibility.FOLLOWERS) =
        VisibilityFields(
            activity = Visibility.FOLLOWERS,
            categories =
                persistentListOf(CategoryVisibility(DetailCategory.START_TIME, start), CategoryVisibility(DetailCategory.MAP, map)),
        )

    @Test
    fun thePreviewShowsTheMapWhileItIsAsWideAsTheActivity() {
        val preview = EditPreview.of(view(ride), "Gravel loop", ActivityType(Sport.RIDE, SubSport.GRAVEL), fields())
        assertTrue(preview.showsMap)
        assertNotNull(preview.routeMap)
        assertEquals(AppText.written("Gravel loop"), preview.title())
        assertEquals(ActivityType(Sport.RIDE, SubSport.GRAVEL), preview.type)
        assertEquals(AppText.named("edit_preview_followers"), preview.heading)
        assertTrue(preview.stats(UnitSystem.Metric).size <= 3)
    }

    @Test
    fun mapNarrowedToOnlyMeDropsTheMapAndKeepsTheTitle() {
        val preview = EditPreview.of(view(ride), "", ActivityType(Sport.RIDE), fields(map = Visibility.SELF, start = Visibility.SELF))
        assertFalse(preview.showsMap)
        assertNull(preview.routeMap)
        assertFalse(preview.showsStart)
        assertNull(preview.start(Instant.parse("2026-10-02T00:00:00Z"), kotlinx.datetime.TimeZone.UTC))
        assertEquals(LabelText.activityType(ActivityType(Sport.RIDE)), preview.title())
    }

    private fun StatText(meters: Double) = io.github.solcott.activitytracker.app.text.StatText.distance(meters, UnitSystem.Metric)
}
