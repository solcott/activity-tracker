package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.edit.ActivityTextLimits
import io.github.solcott.activitytracker.app.edit.rememberDetailsForm
import io.github.solcott.activitytracker.app.edit.rememberPhotoReminder
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.app.mentions.saying
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.site.CreateRouteScreen
import io.github.solcott.activitytracker.app.site.RoutePicks
import io.github.solcott.activitytracker.app.visibility.rememberNewActivityVisibility
import io.github.solcott.activitytracker.data.activity.ActivityDefaults
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.PhotoReminderSetting
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.segments.SegmentPrefsRepository
import io.github.solcott.activitytracker.data.sites.RouteRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.sites.VenuePicks
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.location.PlaceLocator
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import kotlin.time.Clock
import kotlin.time.Duration
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableSet

@CircuitInject(ManualActivityScreen::class, SessionScope::class)
@Composable
@Suppress("LongParameterList", "LongMethod") // Injected collaborators, and one form built from its editors.
fun ManualActivityPresenter(
    navigator: Navigator,
    activities: ActivityRepository,
    unitsRepository: UnitsRepository,
    typeChoices: ActivityTypeChoices,
    gearChoices: GearChoices,
    defaults: ActivityDefaults,
    clock: Clock,
    auth: AuthRepository,
    photoReminder: PhotoReminderSetting,
    mentions: OwnTextMentions,
    feed: FeedRepository,
    sites: SiteRepository,
    routes: RouteRepository,
    routePicks: RoutePicks,
    venuePicks: VenuePicks,
    locator: PlaceLocator,
    segmentPrefs: SegmentPrefsRepository,
): ManualActivityState {
    val type = typeChoices.produce(ActivityType(Sport.RUN))
    val gear = gearChoices.produce(type.selected)
    val title = rememberTextFieldState()
    val form = rememberDetailsForm(mentions)
    val reminder = rememberPhotoReminder(photoReminder)
    val description = form.description
    val entry = rememberEntryEditor(clock, TimeZones.device(), unitsRepository.units.value)
    // Read in composition, so typing any figure publishes a new state, for a native form and Save.
    val figures = entry.fields(type.selected)
    var error by remember { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    val saving = flights.isRunning(ManualActivityEvent.Save)
    // Sets typed by hand (feed/set-editor), in the units this form is filled in.
    val sets =
        rememberSetsEditor(ManualActivityScreen, type.selected.sport, persistentListOf(), figures.units, recent = feed::recentExercises)
    val sport = type.selected.sport
    // Where it was and what was climbed, by the sport (record/manual-entry): Edit activity's strips, with nothing stored under them.
    val crag = rememberCragEditor(uri = null, offered = sport == Sport.CLIMB, sites)
    val ticks =
        rememberTicksEditor(uri = null, offered = true, type.selected, crag.field, routes, routePicks) { cragUri, cragName, name ->
            navigator.goTo(CreateRouteScreen(cragUri, cragName, name))
        }
    val venue = rememberVenueEditor(uri = null, offered = true, type.selected, venuePicks, sites, locator, segmentPrefs)
    SuggestPool(entry, type.selected, venue.field?.chosen, feed)
    // A strip the sport doesn't bring changes nothing, so what it held isn't saved; None is no pick.
    fun draft(): ActivityDraft =
        manualDraft(type.selected, title.text, entry, clock)
            .copy(
                gear = gear.selected,
                streams = sets.streams(),
                crag = crag.change?.site?.let(::AtUri),
                venue = venue.change?.site?.let(::AtUri),
                ticks = ticks.change?.ticks.orEmpty(),
            )
    // Read in composition, so the categories offered follow the fields: each figure's from the first one, Gear once picked, Sets
    // from the first one, Map from a crag or venue and Ticks from the first route.
    val offered = draft().heldCategories().toImmutableSet()
    val visibility = rememberNewActivityVisibility(defaults, offered)

    // Read in composition, so typing over or back under a limit publishes a new state.
    val textsFit = ActivityTextLimits.fits(title.text.toString(), description.text.toString())
    return ManualActivityState(
        type.field,
        title,
        form.fields(isDive = sport == Sport.DIVE, reminder, mentions.state(form.mentions, visibility.fields.mentionsAudience)),
        figures,
        saving,
        error,
        visibility.fields.saying(form.mentions),
        gear.field,
        sets.field,
        crag.field,
        ticks.field,
        venue.field?.copy(audience = visibility.fields.audienceOf(DetailCategory.MAP)),
        textsFit,
    ) { event ->
        when (event) {
            ManualActivityEvent.SignInAgain -> flights.launch(ManualActivityEvent.SignInAgain) { auth.signInAgain() }

            ManualActivityEvent.Back -> {
                navigator.pop()
            }

            ManualActivityEvent.Save -> {
                // Asked again now, since a start that was in the future as it was picked may have come, and the other way round.
                if (!textsFit || visibility.mustChoose || !entry.fields(type.selected).complete) return@ManualActivityState
                flights.launchAction(ManualActivityEvent.Save, UiError.Kind.SaveNewActivity, { error = it }) {
                    val saved =
                        activities.publish(
                            visibility.applyTo(
                                draft()
                                    .withDetails(
                                        form.writtenDescription(),
                                        diveSite = form.diveSite.text.toString().takeIf { sport == Sport.DIVE && it.isNotBlank() },
                                        photos = form.newPhotos(),
                                    ),
                            ),
                        )
                    // The saved activity opens, asking whether to combine it with another of the athlete's.
                    navigator.pop()
                    navigator.goTo(ActivityDetailScreen(saved.value, suggestOnOpen = true))
                }
            }
        }
    }
}

/** The streams of an activity typed by hand: its sets and no samples; null without a set. */
private fun SetsEditor.streams(): ActivityStreamData? = if (listsSets) ActivityStreamData(time = emptyList(), sets = sets) else null

/** The activity the form's [entry] describes. */
private fun manualDraft(type: ActivityType, title: CharSequence, entry: EntryEditor, clock: Clock): ActivityDraft =
    entry.applyTo(
        ActivityDraft(
            type = type,
            title = title.toString().ifBlank { null },
            description = null,
            startedAt = clock.now(),
            elapsed = Duration.ZERO,
        ),
    )
