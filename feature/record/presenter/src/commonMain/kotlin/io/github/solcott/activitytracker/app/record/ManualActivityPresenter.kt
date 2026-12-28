package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import io.github.solcott.activitytracker.app.visibility.rememberNewActivityVisibility
import io.github.solcott.activitytracker.data.activity.ActivityDefaults
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.PhotoReminderSetting
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.units.DistanceFieldValue
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.data.units.parseDecimal
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt

@CircuitInject(ManualActivityScreen::class, SessionScope::class)
@Composable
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
): ManualActivityState {
    val type = typeChoices.produce(ActivityType(Sport.RUN))
    val gear = gearChoices.produce(type.selected)
    val title = rememberTextFieldState()
    val form = rememberDetailsForm(mentions)
    val reminder = rememberPhotoReminder(photoReminder)
    val description = form.description
    val distance = rememberTextFieldState()
    val duration = rememberTextFieldState()
    val temperature = rememberTextFieldState()
    var units by rememberSaveable { mutableStateOf(unitsRepository.units.value) }
    var error by remember { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    val saving = flights.isRunning(ManualActivityEvent.Save)
    // Sets typed by hand (feed/set-editor), in the units this form is filled in.
    val sets = rememberSetsEditor(ManualActivityScreen, type.selected.sport, persistentListOf(), units, recent = feed::recentExercises)
    // Read in composition, so the categories offered follow the fields: Pace and speed once a distance is entered, Gear once picked, Sets
    // from the first one.
    val offered =
        manualDraft(type.selected, title.text, distance.text, parseDecimal(duration.text.toString()) ?: 0.0, temperature.text, units, clock)
            .copy(gear = gear.selected, streams = sets.streams())
            .heldCategories()
            .toImmutableSet()
    val visibility = rememberNewActivityVisibility(defaults, offered)

    // Read in composition, so typing a duration, or over or back under a limit, publishes a new state.
    val durationEntered = (parseDecimal(duration.text.toString()) ?: 0.0) > 0
    val textsFit = ActivityTextLimits.fits(title.text.toString(), description.text.toString())
    return ManualActivityState(
        type.field,
        title,
        form.fields(isDive = false, reminder, mentions.state(form.mentions, visibility.fields.activity)),
        distance,
        duration,
        temperature,
        units,
        saving,
        error,
        visibility.fields.saying(form.mentions),
        gear.field,
        sets.field,
        durationEntered,
        textsFit,
    ) { event ->
        when (event) {
            is ManualActivityEvent.UnitsChanged -> {
                units = event.value
            }

            ManualActivityEvent.SignInAgain -> flights.launch(ManualActivityEvent.SignInAgain) { auth.signInAgain() }

            ManualActivityEvent.Back -> {
                navigator.pop()
            }

            ManualActivityEvent.Save -> {
                if (!textsFit) return@ManualActivityState
                val minutes = parseDecimal(duration.text.toString()) ?: return@ManualActivityState
                flights.launchAction(ManualActivityEvent.Save, UiError.Kind.SaveActivity, { error = it }) {
                    val saved =
                        activities.publish(
                            visibility.applyTo(
                                manualDraft(type.selected, title.text, distance.text, minutes, temperature.text, units, clock)
                                    .copy(gear = gear.selected, streams = sets.streams())
                                    .withDetails(form.writtenDescription(), diveSite = null, photos = form.newPhotos()),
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

/** The activity the manual entry's fields describe, ending now and lasting [minutes]. */
@Suppress("LongParameterList") // One per field of the form.
private fun manualDraft(
    type: ActivityType,
    title: CharSequence,
    distance: CharSequence,
    minutes: Double,
    temperature: CharSequence,
    units: UnitSystem,
    clock: Clock,
    zone: TimeZone = TimeZones.device(),
): ActivityDraft {
    val startedAt = clock.now() - minutes.minutes
    return ActivityDraft(
        type = type,
        title = title.toString().ifBlank { null },
        description = null,
        startedAt = startedAt,
        // The device's offset at the start, so the AppView dates it by the athlete's day rather than UTC's, as a recording is.
        utcOffsetMinutes = zone.offsetAt(startedAt).totalSeconds / SECONDS_PER_MINUTE,
        elapsed = minutes.minutes,
        movingSeconds = (minutes * 60).toLong(),
        distanceMeters = DistanceFieldValue.parse(distance.toString(), units),
        avgTemperatureCelsius = parseDecimal(temperature.toString())?.let { UnitConversions.fromTemperatureUnit(it, units) },
    )
}
