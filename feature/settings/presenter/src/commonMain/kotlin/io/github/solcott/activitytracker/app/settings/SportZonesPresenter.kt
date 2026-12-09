package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.rememberDiscardGuard
import io.github.solcott.activitytracker.app.formContent
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.rememberFormSeed
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.profile.OwnProfile
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.profile.updateTraining
import io.github.solcott.activitytracker.data.training.PaceText
import io.github.solcott.activitytracker.data.training.PaceUnit
import io.github.solcott.activitytracker.data.training.SportZones
import io.github.solcott.activitytracker.data.training.ThresholdInput
import io.github.solcott.activitytracker.data.training.ZoneKind
import io.github.solcott.activitytracker.data.training.ZoneModels
import io.github.solcott.activitytracker.data.training.Zones
import io.github.solcott.activitytracker.data.training.forSport
import io.github.solcott.activitytracker.data.training.override
import io.github.solcott.activitytracker.data.training.withOverride
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.app.SportTraining
import io.github.solcott.activitytracker.lexicon.app.TrainingDetails
import io.github.solcott.activitytracker.lexicon.app.TrainingSetAt
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.collections.immutable.toImmutableList

@CircuitInject(SportZonesScreen::class, SessionScope::class)
@Composable
fun SportZonesPresenter(
    screen: SportZonesScreen,
    navigator: Navigator,
    profiles: ProfileRepository,
    units: UnitsRepository,
    clock: Clock,
): SportZonesState {
    val sport = screen.sport
    val paceUnit = SportZones.paceUnit(sport, units.units.collectAsState().value)
    val form = rememberSportForm()
    val reload = rememberReload()
    val loaded = produceRetainedContentState<OwnProfile?>(null, reload.key) { profiles.ownProfileOutcome() }
    // Why a save failed; never a loading failure, which is [loaded]'s.
    var error by remember { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    val saving = flights.isRunning(SportZonesEvent.Save) || flights.isRunning(SportZonesEvent.Remove)
    val discard = rememberDiscardGuard(navigator)
    var confirmRemove by remember { mutableStateOf(false) }

    // As saved when the form was filled, for the defaults.
    val saved =
        rememberFormSeed(loaded, formIsSaveable = true) { form.fill(it.trainingOrNone().override(sport), paceUnit) }?.trainingOrNone()

    // Saves [transform] of the training as saved now, then leaves; once loaded, and one write at a time.
    fun write(key: SportZonesEvent, transform: (TrainingDetails) -> TrainingDetails) {
        if (saved == null || saving) return
        error = null
        flights.launchAction(key, UiError.Kind.SaveZones, { error = it }) {
            profiles.updateTraining(transform = transform)
            navigator.pop()
        }
    }

    val base = saved ?: TrainingDetails()
    val defaults = base.forSport(null)
    // Reading the typed text here keeps the zones live as the athlete types.
    val effective = base.withOverride(sport, form.entry(sport, paceUnit)).forSport(sport)
    val heartRateModel = ZoneModels.heartRate(effective.heartRateZoneModel)
    val powerModel = ZoneModels.power(effective.powerZoneModel)
    val speedModel = ZoneModels.speed(effective.speedZoneModel, sport)
    // Against the saved values as the form enters them, so a pace rounded through its m:ss text isn't a change.
    val changes =
        saved?.let { ZoneChanges.of(SportForm.entered(it.override(sport), sport, paceUnit), form.entry(sport, paceUnit)) }.orEmpty()

    return SportZonesState(
        sport = sport,
        kinds = ZoneKindOption.forSport(sport),
        thresholdHeartRate = form.thresholdHeartRate,
        maxHeartRate = form.maxHeartRate,
        functionalThresholdPower = form.functionalThresholdPower,
        thresholdPace = form.thresholdPace,
        paceUnit = paceUnit,
        defaults = defaults,
        heartRateModel = heartRateModel,
        heartRateModels = ZoneModels.heartRate.toImmutableList(),
        heartRateZones = Zones.compute(heartRateModel, effective)?.toImmutableList(),
        powerModel = powerModel,
        powerModels = ZoneModels.power.toImmutableList(),
        powerZones = Zones.compute(powerModel, effective)?.toImmutableList(),
        speedModel = speedModel,
        speedModels = ZoneModels.speed.toImmutableList(),
        speedZones = Zones.compute(speedModel, effective)?.toImmutableList(),
        saved = saved?.override(sport) != null,
        content = loaded.formContent(seeded = saved != null),
        saving = saving,
        error = error,
        changes = changes.toImmutableList(),
        confirmDiscard = discard.confirming,
        confirmRemove = confirmRemove,
    ) { event ->
        when (event) {
            SportZonesEvent.Back -> {
                discard.back(changes.isNotEmpty(), saving = saving)
            }

            SportZonesEvent.Discard,
            SportZonesEvent.KeepEditing -> {
                discard.answer(discarding = event == SportZonesEvent.Discard)
            }

            SportZonesEvent.Retry -> {
                reload.retry()
            }

            is SportZonesEvent.HeartRateModelChanged,
            is SportZonesEvent.PowerModelChanged,
            is SportZonesEvent.SpeedModelChanged -> {
                form.pick(event)
            }

            SportZonesEvent.Save -> {
                val entry = form.entry(sport, paceUnit)
                val now = clock.now()
                write(SportZonesEvent.Save) { current -> current.withOverride(sport, entry.settingTimes(current.override(sport), now)) }
            }

            SportZonesEvent.Remove,
            is SportZonesEvent.ConfirmRemove -> {
                confirmRemove =
                    answerRemove(event, canRemove = saved?.override(sport) != null) {
                        write(SportZonesEvent.Remove) { it.withOverride(sport, null) }
                    }
            }
        }
    }
}

/**
 * Whether to ask about removing after [event]: Remove asks while the sport has zones of its own ([canRemove]); the answer closes the
 * question, and a yes runs [remove].
 */
private fun answerRemove(event: SportZonesEvent, canRemove: Boolean, remove: () -> Unit): Boolean {
    if (event is SportZonesEvent.ConfirmRemove) {
        if (event.yes) remove()
        return false
    }
    return canRemove
}

/** The sport's thresholds as typed and its picked models, saved across configuration changes. A model is a token, or empty to inherit. */
@Suppress("LongParameterList") // One field per form input.
private class SportForm(
    val thresholdHeartRate: TextFieldState,
    val maxHeartRate: TextFieldState,
    val functionalThresholdPower: TextFieldState,
    val thresholdPace: TextFieldState,
    val heartRateModel: MutableState<String>,
    val powerModel: MutableState<String>,
    val speedModel: MutableState<String>,
) {
    /** A zone model picked, or emptied to inherit the default's. */
    fun pick(event: SportZonesEvent) {
        when (event) {
            is SportZonesEvent.HeartRateModelChanged -> heartRateModel.value = event.token
            is SportZonesEvent.PowerModelChanged -> powerModel.value = event.token
            is SportZonesEvent.SpeedModelChanged -> speedModel.value = event.token
            else -> {}
        }
    }

    fun fill(saved: SportTraining?, paceUnit: PaceUnit) {
        thresholdHeartRate.setTextAndPlaceCursorAtEnd(saved?.thresholdHeartRate?.toString().orEmpty())
        maxHeartRate.setTextAndPlaceCursorAtEnd(saved?.maxHeartRate?.toString().orEmpty())
        functionalThresholdPower.setTextAndPlaceCursorAtEnd(saved?.functionalThresholdPower?.toString().orEmpty())
        thresholdPace.setTextAndPlaceCursorAtEnd(saved?.thresholdSpeed?.let { PaceText.format(it, paceUnit) }.orEmpty())
        heartRateModel.value = saved?.heartRateZoneModel.orEmpty()
        powerModel.value = saved?.powerZoneModel.orEmpty()
        speedModel.value = saved?.speedZoneModel.orEmpty()
    }

    /** What would be saved for [sport]. Blank or out-of-range thresholds and unpicked models are left out, so they inherit the defaults. */
    fun entry(sport: String, paceUnit: PaceUnit): SportTraining {
        val kinds = SportZones.kinds(sport)
        val power = ZoneKind.Power in kinds
        val speed = ZoneKind.Speed in kinds
        return SportTraining(
            sport = sport,
            functionalThresholdPower = ThresholdInput.power(functionalThresholdPower.text.toString()).takeIf { power },
            maxHeartRate = ThresholdInput.heartRate(maxHeartRate.text.toString()),
            thresholdHeartRate = ThresholdInput.heartRate(thresholdHeartRate.text.toString()),
            thresholdSpeed = ThresholdInput.pace(thresholdPace.text.toString(), paceUnit).takeIf { speed },
            heartRateZoneModel = heartRateModel.value.ifEmpty { null },
            powerZoneModel = powerModel.value.ifEmpty { null }.takeIf { power },
            speedZoneModel = speedModel.value.ifEmpty { null }.takeIf { speed },
        )
    }

    companion object {
        /** [saved] as [fill] then [entry] would give it back: a sport's own values, its pace through the m:ss text the field shows. */
        fun entered(saved: SportTraining?, sport: String, paceUnit: PaceUnit): SportTraining? {
            saved ?: return null
            val kinds = SportZones.kinds(sport)
            val power = ZoneKind.Power in kinds
            val speed = ZoneKind.Speed in kinds
            return SportTraining(
                sport = sport,
                functionalThresholdPower = saved.functionalThresholdPower.takeIf { power },
                maxHeartRate = saved.maxHeartRate,
                thresholdHeartRate = saved.thresholdHeartRate,
                thresholdSpeed =
                    saved.thresholdSpeed?.let { ThresholdInput.pace(PaceText.format(it, paceUnit), paceUnit) }?.takeIf { speed },
                heartRateZoneModel = saved.heartRateZoneModel,
                powerZoneModel = saved.powerZoneModel.takeIf { power },
                speedZoneModel = saved.speedZoneModel.takeIf { speed },
            )
        }
    }
}

/** This with the times each threshold was set carried over from [before], and [now] for each one the athlete changed. */
private fun SportTraining.settingTimes(before: SportTraining?, now: Instant): SportTraining {
    var times = before?.setAt ?: TrainingSetAt()
    if (functionalThresholdPower != before?.functionalThresholdPower) times = times.copy(functionalThresholdPower = now)
    if (maxHeartRate != before?.maxHeartRate) times = times.copy(maxHeartRate = now)
    if (thresholdHeartRate != before?.thresholdHeartRate) times = times.copy(thresholdHeartRate = now)
    if (thresholdSpeed != before?.thresholdSpeed) times = times.copy(thresholdSpeed = now)
    return copy(setAt = times.takeUnless { it == TrainingSetAt() })
}

@Composable
private fun rememberSportForm(): SportForm =
    SportForm(
        thresholdHeartRate = rememberTextFieldState(),
        maxHeartRate = rememberTextFieldState(),
        functionalThresholdPower = rememberTextFieldState(),
        thresholdPace = rememberTextFieldState(),
        heartRateModel = rememberSaveable { mutableStateOf("") },
        powerModel = rememberSaveable { mutableStateOf("") },
        speedModel = rememberSaveable { mutableStateOf("") },
    )

private fun OwnProfile.trainingOrNone() = details.training ?: TrainingDetails()
