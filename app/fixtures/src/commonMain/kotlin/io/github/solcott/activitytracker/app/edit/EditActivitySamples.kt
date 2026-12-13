package io.github.solcott.activitytracker.app.edit

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.fakeActivity
import io.github.solcott.activitytracker.app.fixtures.fakeActivityRecord
import io.github.solcott.activitytracker.app.media.MediaItem
import io.github.solcott.activitytracker.app.record.ActivityTypeField
import io.github.solcott.activitytracker.app.record.CragField
import io.github.solcott.activitytracker.app.record.CragOption
import io.github.solcott.activitytracker.app.record.CragSource
import io.github.solcott.activitytracker.app.record.DiveTypes
import io.github.solcott.activitytracker.app.record.FormSamples
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.persistentListOf

object EditActivitySamples {
    private val ride = ActivityType(Sport.RIDE)

    private fun sport(selected: ActivityType, dives: DiveTypes = DiveTypes.None) =
        ActivityTypeField(
            selected,
            persistentListOf(ride, ActivityType(Sport.RIDE, SubSport.GRAVEL), ActivityType(Sport.RUN), ActivityType(Sport.HIKE)),
            dives = dives,
        )

    private fun state(content: ContentState<Unit>, loaded: Boolean = true) =
        EditActivityState(
            content = content,
            sport = if (loaded) sport(ride) else null,
            title = textFieldStateOf(if (loaded) "Morning Ride" else ""),
            details =
                if (loaded) {
                    ActivityDetailsFields(textFieldStateOf(), diveSite = null, media = persistentListOf(), maxMedia = 4, eventSink = {})
                } else {
                    null
                },
            saving = false,
            error = null,
            confirmDiscard = false,
            visibility = if (loaded) VisibilityFields(clubsShown = false) else null,
            eventSink = {},
        )

    val all: Map<String, EditActivityState>
        get() =
            mapOf(
                SampleKind.LOADING to state(ContentStates.loading(Unit), loaded = false),
                SampleKind.FAILED to state(ContentStates.failed(Unit), loaded = false),
                SampleKind.LOADED to full,
            )

    /** The ride's recording rows: trimmed, from one device, with one person added. */
    private fun recording(locked: Boolean = false) =
        EditRecording(
            offersTrim = true,
            offersCombine = true,
            offersPeople = true,
            elapsedSeconds = 3_900,
            distanceMeters = 32_400,
            device = "Edge 840",
            members = 0,
            invitees = persistentListOf("Carol"),
            locked = locked,
        )

    /**
     * A ride with everything the form offers and nothing changed: a description, a saved and a picked photo, gear, its categories, the
     * recording's rows and the leaderboards, and what its followers would see.
     */
    private val full: EditActivityState
        get() =
            state(ContentStates.loaded(Unit))
                .copy(
                    details =
                        ActivityDetailsFields(
                            textFieldStateOf("Easy spin along the river, legs still heavy from Saturday."),
                            diveSite = null,
                            media =
                                persistentListOf(
                                    EditMedia.Existing("bafysaved", MediaItem.Photo("https://cdn.test/photo/1.jpg", 1.5f, null)),
                                    EditMedia.Picked(FormSamples.pickedPhoto),
                                ),
                            maxMedia = 4,
                            eventSink = {},
                        ),
                    gear = FormSamples.gear,
                    visibility = FormSamples.visibility,
                    leaderboardExclusion = false,
                    recording = recording(),
                    preview =
                        EditPreview.of(
                            fakeActivity(record = fakeActivityRecord(device = "Edge 840"), visibility = Visibility.FOLLOWERS),
                            "Morning Ride",
                            ride,
                            FormSamples.visibility,
                        ),
                )

    /** Two changes: the title, and who sees it. The recording's rows wait for a save. */
    private val twoChanges: EditActivityState
        get() =
            full.copy(
                title = textFieldStateOf("River loop"),
                visibility = FormSamples.visibility.copy(activity = Visibility.MUTUALS),
                changes = EditChange.of(setOf(EditPart.Title, EditPart.Visibility)),
                recording = recording(locked = true),
            )

    /** A dive, whose form names its site and offers only dive types, holding all the photos it can; nothing to trim. */
    private val dive: EditActivityState
        get() =
            state(ContentStates.loaded(Unit))
                .copy(
                    sport = sport(ActivityType(Sport.DIVE, SubSport.SINGLE_GAS), DiveTypes.Only),
                    title = textFieldStateOf("Shark Reef"),
                    details =
                        ActivityDetailsFields(
                            textFieldStateOf(),
                            diveSite = textFieldStateOf("Ras Mohammed"),
                            media = persistentListOf(EditMedia.Picked(FormSamples.pickedPhoto), EditMedia.Picked(FormSamples.pickedPhoto)),
                            maxMedia = 2,
                            eventSink = {},
                        ),
                    recording = recording().copy(offersTrim = false, offersCombine = false, invitees = persistentListOf()),
                )

    /**
     * A day at the Red: Crag offers the crags near the track, Left Flank picked by its time, Drive-By Crag next, and the athlete picked
     * Drive-By Crag (sites/crags).
     */
    private val cragPicker: EditActivityState
        get() =
            full.copy(
                sport = sport(ActivityType(Sport.CLIMB), DiveTypes.None),
                title = textFieldStateOf("Red River weekend"),
                crag = cragField,
                changes = EditChange.of(setOf(EditPart.Crag)),
                recording = recording(locked = true),
            )

    /** The crags near a climb's track, the athlete's pick of the second. */
    val cragField: CragField
        get() {
            val leftFlank =
                CragOption("at://did:plc:importer/app.activitytracker.feed.site/leftflank", "Left Flank", distance = 40, fromTrack = true)
            val driveBy = CragOption("at://did:plc:importer/app.activitytracker.feed.site/driveby", "Drive-By Crag", distance = 310)
            return CragField(
                nearby = persistentListOf(leftFlank, driveBy),
                chosen = driveBy,
                source = CragSource.Pick,
                hasTrack = true,
            )
        }

    /** A manual entry with nothing to trim, combine, add people to or rank: no The recording card. */
    private val noRecording: EditActivityState
        get() = full.copy(recording = null, leaderboardExclusion = null, preview = null)

    /** A description past its limit: its strip stays open, and Save waits. */
    private val pastLimit: EditActivityState
        get() =
            full.copy(
                details = full.details?.copy(description = textFieldStateOf("Long day out. ".repeat(LONG_REPEATS))),
                textsFit = false,
                changes = EditChange.of(setOf(EditPart.Title)),
                recording = recording(locked = true),
            )

    /** The states beyond loading the native form draws: each question it asks, a save running and one failing. */
    val variants: Map<String, EditActivityState>
        get() =
            mapOf(
                "full" to full,
                "twoChanges" to twoChanges,
                "dive" to dive,
                "noRecording" to noRecording,
                "pastLimit" to pastLimit,
                "cragPicker" to cragPicker,
                "saving" to twoChanges.copy(saving = true),
                "saveFailed" to twoChanges.copy(error = UiError(UiError.Kind.SaveActivity)),
                "confirmDiscard" to twoChanges.copy(confirmDiscard = true),
                "confirmNarrowing" to twoChanges.copy(confirmNarrowing = true),
                "confirmCoreCharts" to twoChanges.copy(confirmCoreCharts = Visibility.FOLLOWERS),
                "visibilityWaiting" to full.copy(visibilityWaiting = true),
                // Brought in from Kimbia, whose public copy stays whatever is chosen here (feed/formy-adoption).
                "keptPublic" to full.copy(visibility = full.visibility?.copy(keptPublicBy = "Kimbia")),
            )

    private const val LONG_REPEATS = 80
}
