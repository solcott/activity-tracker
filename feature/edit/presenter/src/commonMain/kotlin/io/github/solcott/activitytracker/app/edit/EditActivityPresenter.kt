package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.detail.CombinePickerScreen
import io.github.solcott.activitytracker.app.formContent
import io.github.solcott.activitytracker.app.invites.AddPeopleScreen
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.app.mentions.saying
import io.github.solcott.activitytracker.app.profile.rememberApprovesFollowers
import io.github.solcott.activitytracker.app.record.ActivityTypeChoice
import io.github.solcott.activitytracker.app.record.ActivityTypeChoices
import io.github.solcott.activitytracker.app.record.EntryCorrection
import io.github.solcott.activitytracker.app.record.EntryEditor
import io.github.solcott.activitytracker.app.record.EntryFields
import io.github.solcott.activitytracker.app.record.GearChoice
import io.github.solcott.activitytracker.app.record.GearChoices
import io.github.solcott.activitytracker.app.record.SetsField
import io.github.solcott.activitytracker.app.record.SuggestPool
import io.github.solcott.activitytracker.app.record.recentExercises
import io.github.solcott.activitytracker.app.record.rememberCragEditor
import io.github.solcott.activitytracker.app.record.rememberEntryEditor
import io.github.solcott.activitytracker.app.record.rememberLengthsEditor
import io.github.solcott.activitytracker.app.record.rememberRecordedDiveEditor
import io.github.solcott.activitytracker.app.record.rememberSetsEditor
import io.github.solcott.activitytracker.app.record.rememberTicksEditor
import io.github.solcott.activitytracker.app.record.rememberVenueEditor
import io.github.solcott.activitytracker.app.rememberOwnBlueskyPost
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.site.CreateRouteScreen
import io.github.solcott.activitytracker.app.site.RoutePicks
import io.github.solcott.activitytracker.app.trim.TrimScreen
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ActivityDefaults
import io.github.solcott.activitytracker.data.activity.ActivityEdit
import io.github.solcott.activitytracker.data.activity.ActivityManager
import io.github.solcott.activitytracker.data.activity.BlueskyPosting
import io.github.solcott.activitytracker.data.activity.CombineRules
import io.github.solcott.activitytracker.data.activity.CombinedRebuild
import io.github.solcott.activitytracker.data.activity.CragChange
import io.github.solcott.activitytracker.data.activity.FigureCorrections
import io.github.solcott.activitytracker.data.activity.FiguresChange
import io.github.solcott.activitytracker.data.activity.ManualEntryRule
import io.github.solcott.activitytracker.data.activity.PhotoReminderSetting
import io.github.solcott.activitytracker.data.activity.RecordingCharts
import io.github.solcott.activitytracker.data.activity.SetsChange
import io.github.solcott.activitytracker.data.activity.TicksChange
import io.github.solcott.activitytracker.data.activity.VenueChange
import io.github.solcott.activitytracker.data.activity.withFigures
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.invites.ActivityInvitesRepository
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.segments.SegmentPrefsRepository
import io.github.solcott.activitytracker.data.segments.SegmentTrackStore
import io.github.solcott.activitytracker.data.sites.RouteRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.sites.VenuePicks
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.FacetedText
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import io.github.solcott.activitytracker.lexicon.app.activityType
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.lexicon.app.heldBy
import io.github.solcott.activitytracker.location.PlaceLocator
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlin.time.Clock
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@CircuitInject(EditActivityScreen::class, SessionScope::class)
@Composable
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // Injected collaborators; one branch per event.
fun EditActivityPresenter(
    screen: EditActivityScreen,
    navigator: Navigator,
    feed: FeedRepository,
    manager: ActivityManager,
    defaults: ActivityDefaults,
    profiles: ProfileRepository,
    segmentPrefs: SegmentPrefsRepository,
    segmentTracks: SegmentTrackStore,
    gearChoices: GearChoices,
    typeChoices: ActivityTypeChoices,
    invites: ActivityInvitesRepository,
    sites: SiteRepository,
    routes: RouteRepository,
    routePicks: RoutePicks,
    venuePicks: VenuePicks,
    locator: PlaceLocator,
    auth: AuthRepository,
    photoReminder: PhotoReminderSetting,
    bluesky: BlueskyPosting,
    mentions: OwnTextMentions,
    unitsRepository: UnitsRepository,
    manualEntries: ManualEntryRule,
    clock: Clock,
): EditActivityState {
    val uri = AtUri(screen.uri)
    // Why a save failed; never a loading failure, which is [loaded]'s.
    var error by remember { mutableStateOf<UiError?>(null) }
    val discard = rememberDiscardGuard(navigator)
    val reload = rememberReload()
    val loaded =
        produceRetainedContentState<EditActivityLoad?>(null, reload.key) {
            outcomeFlow {
                val view = feed.activity(uri)
                // Charts are extra: without them (or when they can't load) only the categories its summary has are offered.
                val streams = runSuspendCatching { feed.streams(view.uri) }
                // Sets changed earlier and still queued are what the athlete last saw, whatever the streams say (feed/set-editor).
                val queuedSets = runSuspendCatching { manager.queuedSets(view.uri) }.getOrNull()
                // A manual entry's figures can be edited; whether it's one is unknown while what's stored can't be read
                // (record/manual-entry).
                val manual =
                    if (streams.isSuccess) runSuspendCatching { manualEntries.isManual(view, streams.getOrNull()?.data) }.getOrNull()
                    else manualEntries.known(view)
                val figures = runSuspendCatching { manager.queuedFigures(view.uri) }
                // Which of a recording's figures can be typed (feed/figure-corrections): unknown while anything it's judged by can't be
                // read,
                // unless its record alone leaves none.
                val correctable =
                    if (manual != false) null
                    else if (streams.isSuccess && figures.isSuccess)
                        runSuspendCatching { manualEntries.correctable(view, streams.getOrNull()?.data) }.getOrNull()
                    else FigureCorrections.offered(view.effectiveRecord(), hasTrack = false, streams = null).takeIf { it.isEmpty() }
                EditActivityLoad(
                    view,
                    streams.getOrNull(),
                    streamsAnswered = streams.isSuccess,
                    queuedSets,
                    isManual = if (manual == true && figures.isFailure) null else manual,
                    queuedFigures = figures.getOrNull(),
                    figuresRead = figures.isSuccess,
                    correctable = correctable,
                )
            }
        }
    // A trim saved from here shows as soon as it's queued, as on the activity's page, until the AppView catches up.
    val rewrite by remember(uri) { feed.rewrites.observe(uri) }.collectAsState(null)
    // The people added, read each time Edit shows (not retained), so coming back from Add people shows who's there now.
    val invitees by
        produceState<List<String>?>(null, uri, invites.canInvite) {
            value = if (invites.canInvite) runSuspendCatching { invites.invitees(uri).map { it.invitee.shownName } }.getOrNull() else null
        }
    // A visibility change saved earlier returns at once; until the outbox sends it, Who sees it says so.
    val visibilityWaiting by remember(uri) { manager.visibilityWaiting(uri) }.collectAsState(false)
    val title = rememberTextFieldState()
    val form = rememberDetailsForm(mentions, uri)
    val reminder = rememberPhotoReminder(photoReminder)
    val flights = rememberSingleFlight()
    // Read through state: the visibility holder is kept and asks for it as it changes.
    val approvesFollowers by rememberUpdatedState(rememberApprovesFollowers(profiles))
    // Whether the Routes strip lists a tick, which offers Ticks under Who sees it; filled below, once the strip is.
    val listsTicks = remember { mutableStateOf(false) }
    // Whether the Venue strip names a venue, which offers Map under Who sees it (feed/detail-visibility); filled below, once the strip is.
    val namesVenue = remember { mutableStateOf(false) }
    // Whether the Sets strip lists a set, which offers Sets under Who sees it; null while the stored ones can't be read.
    val listsSets = remember { mutableStateOf<Boolean?>(null) }
    // The categories the figures typed here are in, each offered under Who sees it from its first one; null while none can be.
    val entryHolds = remember { mutableStateOf<Set<String>?>(null) }
    val loadedType = loaded.data?.view?.record?.activityType ?: ActivityType(Sport.OTHER)
    val type = typeChoices.produce(loadedType, dives = EditSport.dives(loadedType))
    // The activity's own gear is seeded below, so the type only orders the picker.
    val gear = gearChoices.produce(type.selected)
    val visibility =
        rememberEditVisibility(
            defaults,
            { approvesFollowers },
            listsGear = { gear.selected.isNotEmpty() },
            listsTicks = { listsTicks.value },
            namesVenue = { namesVenue.value },
            listsSets = { listsSets.value },
            entryHolds = { entryHolds.value },
        )
    val exclusion = rememberLeaderboardExclusion(uri, segmentPrefs, segmentTracks)

    val units by unitsRepository.units.collectAsState()
    // A manual entry's date and figures (record/manual-entry), each saved with the visibility move, placed by its category.
    val entry = rememberEntryEditor(clock, TimeZones.device(), units)

    // The activity the form was filled from, filled again when it changes (a trim) while nothing is unsaved.
    val holders = EditHolders(title, form, visibility, gear, type, entry)
    val seed = rememberEditSeed(loaded, rewrite, feed::rewritten, holders, exclusion, reload = reload::retry)
    val shown = seed?.view
    val seededTitle = shown?.record?.title.orEmpty()
    // The gear to save, when the athlete changed it.
    val gearEdit = shown?.let { gear.changedFrom(it.effectiveRecord().gear.orEmpty()) }
    // A climb's crag (sites/crags): a Map category field, saved with the visibility move like gear.
    val crag =
        rememberCragEditor(
            shown?.uri,
            offered = shown != null && type.selected.sport == Sport.CLIMB,
            sites,
            shown?.storedCrag(),
            visited = shown?.site,
        )
    // An outdoor climb's ticks (climbing/route-ticks): a Ticks category field, saved with the visibility move like the crag.
    val ticks =
        rememberTicksEditor(
            shown?.uri,
            offered = shown != null,
            type.selected,
            crag.field,
            routes,
            routePicks,
            stored = shown?.let(::storedTicks).orEmpty().toImmutableList(),
        ) { cragUri, cragName, name ->
            navigator.goTo(CreateRouteScreen(cragUri, cragName, name))
        }
    SideEffect { listsTicks.value = ticks.listsTicks }
    // An indoor session's venue (sites/venues): a Map category field, saved with the visibility move like the crag.
    val venue =
        rememberVenueEditor(
            shown?.uri,
            offered = shown != null,
            type.selected,
            venuePicks,
            sites,
            locator,
            segmentPrefs,
            shown?.storedVenue(),
            visited = shown?.site,
        )
    SideEffect { namesVenue.value = venue.namesVenue }
    SuggestPool(entry, type.selected, venue.field?.chosen, feed)
    // Before what it changes is asked for: the sport as edited decides whether a pool counts.
    val entryFields = entry.fields(type.selected)
    // As the page shows it now, so what a trim or an earlier correction left is what's corrected.
    val saved = remember(seed) { seed?.let { SavedRecording.of(it.load, it.view, feed.localStreams.applyTo(uri, it.load.streams)?.data) } }
    // A recorded swim's lengths and pool (feed/length-editor), saved with the visibility move like the figures.
    val lengths =
        rememberLengthsEditor(
                uri,
                stored = saved?.let { seed?.load?.lengths(it) },
                unreadable = saved != null && seed?.load?.lengthsUnreadable(saved) == true,
                units,
            )
            .takeIf { type.selected.sport == Sport.SWIM }
    // What a recorded dive's computer left out or was set wrong (feed/dive-editor), saved with the visibility move too.
    val dive = rememberRecordedDiveEditor(uri, stored = saved?.let { seed?.load?.dive(it) }, units)
    // A workout's sets (feed/set-editor): a Sets category field, saved with the visibility move like the ticks.
    val storedSets = seed?.load?.sets
    val sets =
        rememberSetsEditor(
            uri,
            type.selected.sport,
            storedSets,
            units,
            holds = shown?.effectiveRecord()?.setCount != null,
            recent = feed::recentExercises,
        )
    SideEffect { listsSets.value = sets.listsSets.takeIf { storedSets != null } }
    val isManual = shown != null && seed.load.isManual == true
    val isCorrecting = shown != null && !seed.load.correctable.isNullOrEmpty()
    // A recording's start can be corrected even when its figures can't (feed/time-correction).
    val isMovable = shown != null && seed.load.canMove
    val figures = entry.change.takeIf { isManual || isCorrecting || isMovable }.with(lengths?.change, dive.change)
    SideEffect {
        entryHolds.value = shown?.let { view ->
            val load = seed.load
            when {
                isManual -> DetailCategory.heldBy(view.effectiveRecord().withFigures(load.queuedFigures).withFigures(entry.change), null)
                isCorrecting -> saved?.let { DetailCategory.heldBy(it.corrected(entry.change), it.data) }
                else -> null
            }
        }
    }
    val changes =
        EditChange.of(
            if (shown == null) {
                emptySet()
            } else {
                buildSet {
                    if (type.selected != shown.record.activityType) add(EditPart.Sport)
                    if ((isManual || isMovable) && entry.whenChanged) add(EditPart.When)
                    if ((isManual || isCorrecting) && entry.figuresChanged) add(EditPart.Figures)
                    if (title.text.toString() != seededTitle || form.descriptionChanged) add(EditPart.Title)
                    if (crag.change != null) add(EditPart.Crag)
                    if (venue.change != null) add(EditPart.Venue)
                    if (isManual && entry.poolChanged) add(EditPart.Pool)
                    if (lengths?.changed == true) add(EditPart.Lengths)
                    if (ticks.change != null) add(EditPart.Routes)
                    if (sets.change != null) add(EditPart.Sets)
                    if (form.photosChanged) add(EditPart.Photos)
                    if (gearEdit != null) add(EditPart.Gear)
                    if (shown.record.sport == Sport.DIVE && form.diveSiteChanged) add(EditPart.DiveSite)
                    if ((isManual && entry.diveChanged) || dive.changed) add(EditPart.Dive)
                    if (visibility.changed != null || visibility.clubsHiddenChanged != null) add(EditPart.Visibility)
                    if (exclusion.changed) add(EditPart.Leaderboards)
                }
            },
        )
    val locked = changes.isNotEmpty()

    // The activity's Bluesky post as this session last saw it, which the narrowing question offers to delete too.
    val ownPost = rememberOwnBlueskyPost(shown, reload.key, bluesky)
    var deletePost by remember { mutableStateOf(false) }

    fun save(current: ActivityView) {
        flights.launchAction(EditActivityEvent.Save, UiError.Kind.SaveActivity, { error = it }) {
            error = null
            val description = form.writtenDescription()
            val edit =
                ActivityEdit(
                    title = title.text.toString(),
                    description = description.text,
                    diveSite = form.diveSite.text.toString().takeIf { current.record.sport == Sport.DIVE },
                    media = form.mediaEdits(),
                    cardPreview = form.savedCardPreview(),
                    type = type.selected.takeIf { it != current.record.activityType },
                    clubsHidden = visibility.clubsHiddenChanged,
                    descriptionFacets = description.facets,
                )
            // An activity from before categories keeps its core charts with its one streams record; saving moves them to the
            // activity's tier, so a wider one is the athlete's call.
            if (visibility.asksAboutCoreCharts(current, manager)) return@launchAction
            // A combined activity it's part of is rebuilt with its new figures: read first, so a failure changes nothing.
            val rebuild = figures?.let { manager.readForRebuild(current) }
            // Rewriting the record reads it from the PDS first, so a save that leaves it as it is (only who sees it, gear or
            // leaderboards changed) doesn't, and saves offline.
            if (changes.any { it.part in RECORD_PARTS } || edit.clubsHidden != null) manager.edit(current, edit)
            saveVisibility(
                manager,
                current,
                visibility,
                PlacedEdits(
                    gearEdit,
                    crag.change,
                    ticks.change,
                    venue.change,
                    sets.change?.let { SetsChange(it, shown = seed?.load?.streams, streamsRead = seed?.load?.streamsAnswered == true) },
                    figures,
                    rebuild,
                    // As the page shows them now too.
                    recording =
                        seed
                            ?.load
                            ?.takeIf { isCorrecting || lengths?.change != null || dive.change != null }
                            ?.let { RecordingCharts(feed.localStreams.applyTo(current.uri, it.streams)) },
                ),
            )
            // The athlete chose to take the Bluesky post down with the narrowing (feed/bluesky-cross-post); queued after the move.
            ownPost.deletable?.takeIf { deletePost }?.let { bluesky.delete(current.uri, it) }
            exclusion.save()
            navigator.pop()
        }
    }

    // Opens one of the recording's screens, only with nothing unsaved: it rebuilds the record from what's stored.
    fun open(target: Screen) {
        if (shown != null && !locked) navigator.goTo(target)
    }

    val isDive = shown?.record?.sport == Sport.DIVE
    // Read in composition, so typing over or back under a limit publishes a new state.
    val textsFit = ActivityTextLimits.fits(title.text.toString(), form.description.text.toString())
    val load = seed?.load
    val audience = visibility.fields?.activity ?: Visibility.PUBLIC
    val picker = mentions.state(form.mentions, audience, uri, type.selected.sport)
    return EditActivityState(
        content = loaded.formContent(seeded = shown != null),
        sport = type.field.takeIf { shown != null },
        title = title,
        details = shown?.let { form.fields(isDive, reminder, picker) },
        saving = flights.isRunning(EditActivityEvent.Save),
        error = error,
        confirmDiscard = discard.confirming,
        visibility = visibility.fields?.saying(form.mentions),
        confirmNarrowing = visibility.confirmingNarrowing,
        narrowingPost = visibility.confirmingNarrowing && ownPost.post != null,
        canDeletePost = ownPost.canDelete,
        confirmCoreCharts = visibility.confirmingCoreCharts,
        leaderboardExclusion = exclusion.excluded.takeIf { shown != null },
        gear = gear.field.takeIf { shown != null },
        crag = crag.field,
        ticks = ticks.field,
        sets = sets.field.takeIf { shown != null },
        lengths = lengths?.field?.takeIf { shown != null },
        recordedDive = dive.field?.takeIf { shown != null },
        entry =
            shown?.let {
                val correctable = load?.correctable
                when {
                    isManual || isCorrecting -> entryFields
                    // Its charts couldn't be read, so only its start can be corrected.
                    isMovable -> entryFields.copy(unreadable = correctable == null)
                    load?.isManual == null -> EntryFields(unreadable = true)
                    correctable == null -> EntryFields(unreadable = true, correction = EntryCorrection())
                    else -> null
                }
            },
        venue = venue.field?.copy(audience = visibility.fields?.audienceOf(DetailCategory.MAP)),
        textsFit = textsFit,
        changes = changes,
        recording =
            shown?.let { view ->
                EditRecording.of(
                    view,
                    streamsAnswered = load?.streamsAnswered == true,
                    streams = load?.streams?.data,
                    canCombine = CombineRules.canCombine(view),
                    canInvite = invites.canInvite,
                    invitees = invitees,
                    locked = locked,
                )
            },
        preview =
            shown?.let { view ->
                visibility.fields?.let { fields ->
                    EditPreview.of(
                        view.withEntry(figures, saved?.takeIf { !isManual }),
                        title.text.toString(),
                        type.selected,
                        fields,
                    )
                }
            },
        visibilityWaiting = visibilityWaiting,
    ) { event ->
        val saveLoaded = { shown?.let(::save) ?: Unit }
        when (event) {
            // Narrowing a Public activity can't recall what's already been published: the athlete is asked first.
            // The start is checked again now: it can't be later than when it's saved.
            EditActivityEvent.Save -> {
                val entryFits = !(isManual || isCorrecting || isMovable) || entry.fields(type.selected).complete
                val formFits = textsFit && entryFits && lengths?.field?.blocked == null && dive.field?.blocked == null
                if (formFits && changes.isNotEmpty()) visibility.save(saveLoaded)
            }

            EditActivityEvent.ConfirmNarrowing -> {
                deletePost = false
                visibility.narrowingAnswered(confirmed = true, saveLoaded)
            }

            EditActivityEvent.ConfirmNarrowingDeletingPost -> {
                deletePost = true
                visibility.narrowingAnswered(confirmed = true, saveLoaded)
            }

            EditActivityEvent.CancelNarrowing -> visibility.narrowingAnswered(confirmed = false, saveLoaded)

            EditActivityEvent.ConfirmCoreCharts -> visibility.coreChartsAnswered(confirmed = true, saveLoaded)

            EditActivityEvent.CancelCoreCharts -> visibility.coreChartsAnswered(confirmed = false, saveLoaded)

            EditActivityEvent.SignInAgain -> flights.launch(EditActivityEvent.SignInAgain) { auth.signInAgain() }

            EditActivityEvent.Back -> discard.back(changes.isNotEmpty(), saving = flights.isRunning(EditActivityEvent.Save))

            EditActivityEvent.Discard -> discard.discard()

            EditActivityEvent.KeepEditing -> discard.keepEditing()

            EditActivityEvent.Retry -> {
                reload.retry()
            }

            is EditActivityEvent.LeaderboardExclusionChanged -> {
                exclusion.set(event.excluded)
            }

            EditActivityEvent.OpenTrim -> open(TrimScreen(uri = screen.uri))

            EditActivityEvent.OpenCombine -> open(CombinePickerScreen(screen.uri))

            EditActivityEvent.OpenPeople -> open(AddPeopleScreen(screen.uri))
        }
    }
}

/** This activity with its figures as edited, for the preview: a manual entry's, or [recording]'s, when it is one. */
private fun ActivityView.withEntry(figures: FiguresChange?, recording: SavedRecording?): ActivityView =
    when {
        figures == null -> this
        recording != null -> copy(record = recording.corrected(figures), details = null)
        else -> copy(record = effectiveRecord().withFigures(figures), details = null)
    }

/** The parts of Edit saved in the activity's record itself, rewritten by [ActivityManager.edit]. */
private val RECORD_PARTS = setOf(EditPart.Sport, EditPart.Title, EditPart.Photos, EditPart.DiveSite)

/**
 * The edits to fields placed by their category, each null when unchanged: the gear, the crag pick, the ticks, the venue pick, the sets and
 * the figures typed, with what rebuilding the combined activity it's in needs and, for a [recording], its charts.
 */
@Suppress("LongParameterList") // One per field a category places.
private class PlacedEdits(
    val gear: List<AtUri>?,
    val crag: CragChange?,
    val ticks: TicksChange?,
    val venue: VenueChange?,
    val sets: SetsChange?,
    val figures: FiguresChange?,
    val rebuild: CombinedRebuild?,
    val recording: RecordingCharts?,
) {
    val any: Boolean
        get() = gear != null || crag != null || ticks != null || venue != null || sets != null || figures != null
}

/**
 * Saves who sees [activity] when the athlete changed it, or its gear, crag pick, ticks, venue pick sets or figures ([edits]) changed: each
 * moves with its category, so a change to any rewrites every place the activity is stored.
 */
private suspend fun saveVisibility(manager: ActivityManager, activity: ActivityView, visibility: EditVisibility, edits: PlacedEdits) {
    val choice = visibility.changed ?: visibility.current?.takeIf { edits.any } ?: return
    manager.setVisibility(
        activity,
        choice,
        gear = edits.gear,
        widenCoreCharts = visibility.mayWidenCoreCharts,
        crag = edits.crag,
        ticks = edits.ticks,
        venue = edits.venue,
        sets = edits.sets,
        figures = edits.figures,
        rebuild = edits.rebuild,
        recording = edits.recording,
    )
}

/** What Edit fills from the activity it shows. */
private class EditHolders(
    val title: TextFieldState,
    val form: DetailsForm,
    val visibility: EditVisibility,
    val gear: GearChoice,
    val type: ActivityTypeChoice,
    val entry: EntryEditor,
)

/** The activity Edit's form was filled from: its [load], with [view] as shown, a local rewrite laid over it when [rewritten]. */
private class EditSeed(val load: EditActivityLoad, val view: ActivityView, val rewritten: Boolean)

/**
 * Fills [holders] from the first activity [loaded] answers, kept while the screen is: null until they're filled. The title is saved with
 * the screen, so it's filled once; the other holders are retained, so only a screen the process died under fills them again, and nothing
 * typed is lost to another page on top. When the activity changes under the form ([rewrite], a trim queued from here, laid over the load by
 * [rewritten]) while the athlete has changed nothing, everything is filled again from it. Once that rewrite is no longer laid over (the
 * AppView caught up, or the write was refused), the load under it is stale: [onRewriteCleared] loads the activity again, and the form keeps
 * what it shows until that answers.
 */
@Composable
@Suppress("LongParameterList") // What it fills, from what, and how it asks for a fresh load.
private fun rememberEditSeed(
    loaded: ContentState<EditActivityLoad?>,
    rewrite: ActivityRecord?,
    rewritten: (ActivityView, ActivityRecord) -> ActivityView,
    holders: EditHolders,
    exclusion: LeaderboardExclusion,
    reload: () -> Unit,
): EditSeed? {
    var seed by rememberRetained { mutableStateOf<EditSeed?>(null) }
    var titleFilled by rememberSaveable { mutableStateOf(false) }
    var holdersFilled by rememberRetained { mutableStateOf(false) }
    val data = loaded.data
    SideEffect(data to rewrite) {
        val current = seed
        val load = data ?: current?.load ?: return@SideEffect
        if (current.outlivedItsRewrite(load, rewrite)) {
            // The load is from before the rewrite: showing it would undo a trim on screen and in the next save.
            reload()
            return@SideEffect
        }
        val view = rewrite?.let { rewritten(load.view, it) } ?: load.view
        val refill = holdersFilled && holders.refills(current, view, exclusion)
        if (!titleFilled || refill) {
            holders.title.setTextAndPlaceCursorAtEnd(view.record.title.orEmpty())
            titleFilled = true
        }
        if (!holdersFilled || refill) {
            holders.form.seed(view.record.writtenDescription, view.record.dive?.site, existingMedia(view))
            // The owner sees every tier's previews (feed/feed-cards); the choice is core, on the record itself.
            holders.form.seedPreview(view.effectiveRecord(), view.record.cardPreview, view.tickSummary)
            holders.visibility.seed(view, load.streams)
            holders.gear.seed(view.effectiveRecord().gear.orEmpty())
            holders.type.select(view.record.activityType)
            holders.entry.seed(load, view, refill)
            holdersFilled = true
        }
        if (current == null || refill) seed = EditSeed(load, view, rewritten = rewrite != null)
    }
    return seed?.takeIf { holdersFilled }
}

/** Fills these fields from [view] as last saved, a change still waiting to upload included, with those of [load] the athlete may type. */
private fun EntryEditor.seed(load: EditActivityLoad, view: ActivityView, refill: Boolean) {
    if (load.isManual == true) seed(view.effectiveRecord().withFigures(load.queuedFigures), refill)
    else if (load.canMove || !load.correctable.isNullOrEmpty())
        seedRecording(SavedRecording.of(load, view, load.streams?.data).record, load.correctable.orEmpty(), refill)
}

/** The description as its author wrote it, with every mention in it, whether or not each counts just now (feed/mentions). */
private val ActivityRecord.writtenDescription: FacetedText?
    get() = description?.let { FacetedText(it, descriptionFacets) }

/** Whether this seed showed a rewrite that has since gone while [load] is still the one read before it. */
private fun EditSeed?.outlivedItsRewrite(load: EditActivityLoad, rewrite: ActivityRecord?): Boolean =
    rewrite == null && this?.rewritten == true && load === this.load

/**
 * Whether a rewrite since the form was filled from [current] should refill it: only while it holds nothing unsaved, else keep what the
 * athlete typed.
 */
private fun EditHolders.refills(current: EditSeed?, view: ActivityView, exclusion: LeaderboardExclusion): Boolean =
    current != null && current.view.record != view.record && !unsaved(current.view, exclusion)

/** [view] with [record] laid over it, as the activity's page shows a local rewrite. */
private fun FeedRepository.rewritten(view: ActivityView, record: ActivityRecord): ActivityView = rewrites.rewritten(view, record)

/** Whether the form holds anything the athlete changed since it was filled from [view]. */
private fun EditHolders.unsaved(view: ActivityView, exclusion: LeaderboardExclusion): Boolean =
    title.text.toString() != view.record.title.orEmpty() ||
        form.isChanged ||
        visibility.changed != null ||
        visibility.clubsHiddenChanged != null ||
        exclusion.changed ||
        gear.changedFrom(view.effectiveRecord().gear.orEmpty()) != null ||
        type.selected != view.record.activityType ||
        entry.whenChanged ||
        entry.figuresChanged ||
        entry.diveChanged ||
        entry.poolChanged

/**
 * The activity being edited and, when they could be read ([streamsAnswered]), its streams: which detail categories it has data for. Its
 * [queuedSets] are those of a change of sets still waiting to upload.
 */
@Immutable
@Suppress("LongParameterList") // Everything the form is filled from, read together.
internal class EditActivityLoad(
    val view: ActivityView,
    val streams: GetActivityStreams.Output?,
    val streamsAnswered: Boolean,
    queuedSets: List<WorkoutSet>?,
    /** Whether it's a manual entry; null when that, or its figures, can't be read. */
    val isManual: Boolean?,
    /** The figures and start changed earlier and still waiting to upload; [figuresRead] says whether that could be read. */
    val queuedFigures: FiguresChange?,
    val figuresRead: Boolean,
    /** A recording's figures the athlete may type (feed/figure-corrections); null for a manual entry, or when that can't be read. */
    val correctable: Set<String>?,
) {
    /**
     * Whether it's a recording whose start can be corrected (feed/time-correction): not a combined activity, whose recordings are, and
     * known with what is still waiting to upload.
     */
    val canMove: Boolean
        get() = isManual == false && figuresRead && view.effectiveRecord().combined == null

    /**
     * Its sets as last saved, rests included; null when they can't be read. A save replaces the whole list, so an answer with fewer or more
     * sets than the record counts isn't one: the AppView leaves out a part it can't fetch, serves none it hasn't indexed yet and stops at
     * [SetsField.MAX_SETS].
     */
    val sets: ImmutableList<WorkoutSet>? =
        (queuedSets ?: streams?.data?.sets.orEmpty().takeIf { streamsAnswered && isWhole(it) })?.toImmutableList()

    private fun isWhole(served: List<WorkoutSet>): Boolean {
        val counted = view.effectiveRecord().setCount
        return if (counted == null) served.size < SetsField.MAX_SETS else counted == served.count { it.rest != true }
    }
}
