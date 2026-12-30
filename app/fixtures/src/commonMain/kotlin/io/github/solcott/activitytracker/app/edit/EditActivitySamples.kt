package io.github.solcott.activitytracker.app.edit

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.fakeActivity
import io.github.solcott.activitytracker.app.fixtures.fakeActivityRecord
import io.github.solcott.activitytracker.app.fixtures.fakeAliceTicks
import io.github.solcott.activitytracker.app.fixtures.fakeTickedRoute
import io.github.solcott.activitytracker.app.media.MediaItem
import io.github.solcott.activitytracker.app.mentions.MentionPickerState
import io.github.solcott.activitytracker.app.mentions.MentionSamples
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.record.ActivityTypeField
import io.github.solcott.activitytracker.app.record.AddRouteList
import io.github.solcott.activitytracker.app.record.CragField
import io.github.solcott.activitytracker.app.record.CragOption
import io.github.solcott.activitytracker.app.record.CragSource
import io.github.solcott.activitytracker.app.record.DiveSamples
import io.github.solcott.activitytracker.app.record.DiveTypes
import io.github.solcott.activitytracker.app.record.EntrySamples
import io.github.solcott.activitytracker.app.record.FormSamples
import io.github.solcott.activitytracker.app.record.LengthsSamples
import io.github.solcott.activitytracker.app.record.SetsSamples
import io.github.solcott.activitytracker.app.record.TickRow
import io.github.solcott.activitytracker.app.record.TickSheet
import io.github.solcott.activitytracker.app.record.TicksField
import io.github.solcott.activitytracker.app.record.VenueField
import io.github.solcott.activitytracker.app.record.VenueNearby
import io.github.solcott.activitytracker.app.record.VenueNoun
import io.github.solcott.activitytracker.app.record.VenueOption
import io.github.solcott.activitytracker.app.segment.RouteTick
import io.github.solcott.activitytracker.app.visibility.CategoryVisibility
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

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
                details =
                    full.details?.copy(description = textFieldStateOf("Finally clipped the chains on Snyder; the shade held all morning.")),
                crag = cragField,
                changes = EditChange.of(setOf(EditPart.Crag)),
                recording = recording(locked = true),
            )

    /**
     * Morning laps at Northwest Aquatics (sites/venues): the Venue strip offers the pool the track starts in, the athlete's other pools by
     * sessions, the Nearby ask, None and the search; the athlete picked Northwest Aquatics.
     */
    private val venuePicker: EditActivityState
        get() =
            full.copy(
                sport = sport(ActivityType(Sport.SWIM, SubSport.POOL)),
                title = textFieldStateOf("Morning laps"),
                venue = venueField,
                changes = EditChange.of(setOf(EditPart.Venue)),
                recording = recording(locked = true),
            )

    private val northwest =
        VenueOption("at://did:plc:importer/app.activitytracker.feed.site/northwest", "Northwest Aquatics", persistentListOf("pool"))
    private val eastside =
        VenueOption("at://did:plc:importer/app.activitytracker.feed.site/eastside", "Eastside Pool", persistentListOf("pool"))

    /** A pool swim's Venue strip: its track starts at Northwest Aquatics, picked; two pools of the athlete's; the Nearby ask. */
    val venueField: VenueField
        get() =
            VenueField(
                chosen = northwest,
                trackStart = northwest.copy(trackStart = true),
                yours = persistentListOf(northwest.copy(sessions = 14), eastside.copy(sessions = 3)),
                nearby = VenueNearby.Offer,
                noun = VenueNoun.Pools,
                audience = Visibility.FOLLOWERS,
            )

    /**
     * The strip after Use my location: the pools within 25 km that aren't already listed above, nearest first, under Near you, with
     * matching off.
     */
    val venueFieldNearby: VenueField
        get() =
            venueField.copy(
                nearby = VenueNearby.Found,
                near =
                    persistentListOf(
                        VenueOption(
                            "at://did:plc:importer/app.activitytracker.feed.site/ballard",
                            "Ballard Pool",
                            persistentListOf("pool"),
                            distance = 1_800,
                        ),
                        VenueOption(
                            "at://did:plc:importer/app.activitytracker.feed.site/queenanne",
                            "Queen Anne Pool",
                            persistentListOf("pool"),
                            distance = 4_300,
                        ),
                    ),
                matchingOff = true,
            )

    /** The strip after a refusal: location is off, search by name, never asked again; nothing picked. */
    val venueFieldDenied: VenueField
        get() = venueField.copy(chosen = null, nearby = VenueNearby.Off)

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

    /**
     * A day at Left Flank with three ticks (climbing/route-ticks): the Routes strip under Crag reads "3 routes · hardest 5.11c", and the
     * Save bar names Routes.
     */
    private val ticked: EditActivityState
        get() =
            cragPicker.copy(
                crag = cragField.copy(chosen = cragField.nearby.first(), source = CragSource.Track),
                ticks = ticksField,
                changes = EditChange.of(setOf(EditPart.Routes)),
            )

    /** A strength session whose sets the athlete corrected (feed/set-editor), named in the save bar. */
    private val strength: EditActivityState
        get() =
            full.copy(
                sport = sport(ActivityType(Sport.STRENGTH)),
                title = textFieldStateOf("Legs and push"),
                sets = SetsSamples.three,
                visibility =
                    FormSamples.visibility.copy(
                        categories =
                            (FormSamples.visibility.categories + CategoryVisibility(DetailCategory.SETS, Visibility.FOLLOWERS))
                                .toImmutableList(),
                    ),
                changes = EditChange.of(setOf(EditPart.Sets)),
                recording = recording(locked = true),
                preview = null,
            )

    /** A recorded pool swim with two likely miscounts (feed/length-editor). */
    private val swim: EditActivityState
        get() =
            full.copy(
                sport = sport(ActivityType(Sport.SWIM, SubSport.POOL)),
                title = textFieldStateOf("Morning laps"),
                venue = venueField,
                lengths = LengthsSamples.toCheck,
                preview = null,
            )

    /** Alice's three ticks at Left Flank, in the order climbed. */
    val ticksField: TicksField
        get() = TicksField(fakeAliceTicks().map { TickRow(it.tick, it.route) }.toImmutableList())

    /**
     * Add route open at Left Flank: its routes by grade under the search, the three already ticked showing their results, Add a missing
     * route at the foot.
     */
    val ticksAdding: TicksField
        get() =
            ticksField.copy(
                add =
                    AddRouteList(
                        cragName = "Left Flank",
                        cragRoutes =
                            persistentListOf(
                                fakeTickedRoute("Bathtub Mary", "5.10a", length = 18),
                                fakeTickedRoute("Breakfast Burrito", "5.10d"),
                                fakeTickedRoute("Return of Chris Snyder", "5.11c", length = 25),
                                fakeTickedRoute("Kaleidoscope", "5.12a", length = 22),
                            ),
                        cragSystem = GradeSystem.YDS,
                        offersMissing = true,
                        ticked = ticksField.ticks.map { RouteTick(it.route, it.tick.result) }.toImmutableList(),
                    ),
            )

    /** The tick sheet for a new tick of Return of Chris Snyder: Redpoint chosen, felt a grade soft, a note. */
    val tickSheetNew: TickSheet
        get() =
            TickSheet(
                route = fakeTickedRoute("Return of Chris Snyder", "5.11c", length = 25),
                existing = false,
                result = TickResult.REDPOINT,
                felt = "5.11b",
                note = textFieldStateOf("Clipped the chains at last"),
            )

    /** The tick sheet over a tick already in the strip, a pinkpoint, so More… is open; it offers Remove. */
    val tickSheetExisting: TickSheet
        get() =
            tickSheetNew.copy(existing = true, result = TickResult.PINKPOINT, moreOpen = true, felt = "5.11c", note = textFieldStateOf())

    /** The tick sheet for a V4 boulder problem: Flash, Send, Repeat and Attempt, Felt like in V grades. */
    val tickSheetBoulder: TickSheet
        get() =
            TickSheet(
                route = fakeTickedRoute("Mercy the Huff", "V4", style = ClimbingStyle.BOULDER, system = GradeSystem.V_SCALE, length = null),
                existing = false,
                felt = "V4",
            )

    /** A manual entry with nothing to trim, combine, add people to or rank: no The recording card. */
    private val noRecording: EditActivityState
        get() = full.copy(entry = EntrySamples.run, recording = null, leaderboardExclusion = null, preview = null)

    /** [noRecording] as a run whose date and figures changed (record/manual-entry). */
    private val figuresChanged: EditActivityState
        get() =
            noRecording.copy(
                sport = sport(ActivityType(Sport.RUN)),
                title = textFieldStateOf("Morning Run"),
                entry = EntrySamples.more,
                changes = EditChange.of(setOf(EditPart.When, EditPart.Figures)),
            )

    /** A dive typed by hand whose figures changed (feed/dive-editor). */
    private val typedDive: EditActivityState
        get() =
            noRecording.copy(
                sport = sport(ActivityType(Sport.DIVE)),
                title = textFieldStateOf("Ballroom and back"),
                details = noRecording.details?.copy(diveSite = textFieldStateOf("Ginnie Springs")),
                entry = EntrySamples.dive(),
                changes = EditChange.of(setOf(EditPart.DiveSite, EditPart.Dive)),
            )

    /** A recorded dive its athlete completed (feed/dive-editor). */
    private val recordedDive: EditActivityState
        get() =
            typedDive.copy(
                entry = null,
                recordedDive = DiveSamples.recordedCorrected,
                changes = EditChange.of(setOf(EditPart.Dive)),
                recording = recording(locked = true),
            )

    /** A treadmill run whose recorded distance is corrected and calories added (feed/figure-corrections). */
    private val corrected: EditActivityState
        get() =
            full.copy(
                sport = sport(ActivityType(Sport.RUN, SubSport.TREADMILL)),
                title = textFieldStateOf("Treadmill"),
                entry = EntrySamples.corrected,
                changes = EditChange.of(setOf(EditPart.Figures)),
                recording = recording(locked = true),
                preview = null,
            )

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
                "figuresChanged" to figuresChanged,
                "figuresWrong" to figuresChanged.copy(entry = EntrySamples.wrong),
                "figuresUnreadable" to noRecording.copy(entry = EntrySamples.unreadable),
                "typedDive" to typedDive,
                "typedDiveTank" to typedDive.copy(entry = EntrySamples.dive(DiveSamples.twoTanks.copy(sheet = DiveSamples.sheet))),
                "recordedDive" to recordedDive.copy(recordedDive = DiveSamples.recorded, changes = EditChange.of(emptySet())),
                "recordedDiveCorrected" to recordedDive,
                "corrected" to corrected,
                "correctedUnreadable" to full.copy(entry = EntrySamples.unreadableRecording),
                "pastLimit" to pastLimit,
                "cragPicker" to cragPicker,
                "venuePicker" to venuePicker,
                "venuePickerNearby" to venuePicker.copy(venue = venueFieldNearby),
                "venuePickerDenied" to venuePicker.copy(venue = venueFieldDenied, changes = EditChange.of(emptySet())),
                "ticked" to ticked,
                "strength" to strength,
                "strengthSheet" to strength.copy(sets = SetsSamples.three.copy(sheet = SetsSamples.sheet)),
                "strengthUnreadable" to strength.copy(sets = SetsSamples.unreadable, changes = EditChange.of(emptySet())),
                "swim" to swim,
                "swimCorrected" to
                    swim.copy(
                        lengths = LengthsSamples.corrected,
                        changes = EditChange.of(setOf(EditPart.Lengths)),
                        recording = recording(locked = true),
                    ),
                "swimSheet" to swim.copy(lengths = LengthsSamples.toCheck.copy(sheet = LengthsSamples.sheetOpened)),
                "swimUnreadable" to swim.copy(lengths = LengthsSamples.unreadable),
                "saving" to twoChanges.copy(saving = true),
                "saveFailed" to twoChanges.copy(error = UiError(UiError.Kind.SaveActivity)),
                // A save the PDS refused for a permission the session lacks: the notice with Sign in again.
                "permissionsSignInAgain" to twoChanges.copy(error = UiError(UiError.Kind.PermissionsSignInAgain)),
                "confirmDiscard" to twoChanges.copy(confirmDiscard = true),
                "confirmNarrowing" to twoChanges.copy(confirmNarrowing = true),
                "confirmCoreCharts" to twoChanges.copy(confirmCoreCharts = Visibility.FOLLOWERS),
                "visibilityWaiting" to full.copy(visibilityWaiting = true),
                // Brought in from Kimbia, whose public copy stays whatever is chosen here (feed/formy-adoption).
                "keptPublic" to full.copy(visibility = full.visibility?.copy(keptPublicBy = "Kimbia")),
            ) + mentions

    /** [description] on the form, whose field shows what [picker] says of it. */
    private fun describing(description: String, picker: MentionPickerState): EditActivityState =
        full.copy(
            details = full.details?.copy(description = textFieldStateOf(description), mentions = picker),
            changes = EditChange.of(setOf(EditPart.Title)),
            recording = recording(locked = true),
        )

    /**
     * Mentions in the description (feed/mentions): the list open over the form's foot, and a ride for mutuals that mentions Dana, who isn't
     * one, said under the description and under the choices of who sees it (feed/activity-visibility).
     */
    val mentions: Map<String, EditActivityState>
        get() {
            val typing = "Dry all the way up. Back next week with @wi"
            val dana = MentionSamples.text("Dry all the way up Wiggly Woods with @dana.test.", MentionSamples.dana)
            val unseen = listOf(MentionSamples.dana)
            return mapOf(
                "mentionList" to describing(typing, MentionSamples.picker(MentionText(typing), MentionSamples.found)),
                "mentionUnseen" to
                    describing(dana.text, MentionSamples.picker(dana, unseen = unseen, audience = Visibility.MUTUALS))
                        .copy(
                            visibility =
                                FormSamples.visibility.copy(
                                    activity = Visibility.MUTUALS,
                                    unseenMentions = MentionSamples.belowChoices(unseen, Visibility.MUTUALS),
                                ),
                        ),
            )
        }

    private const val LONG_REPEATS = 80
}
