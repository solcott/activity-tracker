package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.ChangeTexts
import io.github.solcott.activitytracker.app.DiscardsChanges
import io.github.solcott.activitytracker.app.SavesChanges
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.training.EffectiveTraining
import io.github.solcott.activitytracker.data.training.PaceUnit
import io.github.solcott.activitytracker.data.training.Zone
import io.github.solcott.activitytracker.data.training.ZoneKind
import io.github.solcott.activitytracker.data.training.ZoneModel
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.hasLoaded
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** One sport's own thresholds and zone models, overriding the defaults on [ZonesScreen]. [sport] is a `Sport` value. */
@CircuitSerializable(SessionScope::class) data class SportZonesScreen(val sport: String) : SettingsPage

@Immutable
data class SportZonesState(
    val sport: String,
    /** The zone kinds this sport offers, in the order they show; only these sections show. */
    val kinds: ImmutableList<ZoneKindOption>,
    /** Lactate threshold heart rate, bpm as typed; blank uses the default. */
    val thresholdHeartRate: TextFieldState,
    /** Bpm as typed; blank uses the default. */
    val maxHeartRate: TextFieldState,
    /** Threshold power, watts as typed; blank uses the default. */
    val functionalThresholdPower: TextFieldState,
    /** Threshold pace as `m:ss` per [paceUnit]. */
    val thresholdPace: TextFieldState,
    val paceUnit: PaceUnit,
    /** The defaults, shown in place of blank fields. */
    val defaults: EffectiveTraining,
    val heartRateModel: ZoneModel,
    val heartRateModels: ImmutableList<ZoneModel>,
    /** [heartRateModel]'s zones, or null while a threshold it needs is missing. */
    val heartRateZones: ImmutableList<Zone>?,
    val powerModel: ZoneModel,
    val powerModels: ImmutableList<ZoneModel>,
    val powerZones: ImmutableList<Zone>?,
    val speedModel: ZoneModel,
    val speedModels: ImmutableList<ZoneModel>,
    /** [speedModel]'s zones in mm/s, slowest first, or null while threshold pace is missing. */
    val speedZones: ImmutableList<Zone>?,
    /** True when the sport already has its own thresholds, so it can be removed. */
    val saved: Boolean,
    /** The saved values the form is filled from: loading or failed until it is, then loaded. */
    val content: ContentState<Unit>,
    override val saving: Boolean,
    /** Why a save failed. */
    val error: UiError?,
    /** What's unsaved, by name ([ZoneChanges]): each changed threshold, then each zone kind whose model changed. */
    val changes: ImmutableList<AppText> = persistentListOf(),
    /** Asking whether to drop [changes] before leaving. */
    override val confirmDiscard: Boolean = false,
    /** Asking whether to remove the sport's own zones ([SportZonesEvent.Remove]). */
    val confirmRemove: Boolean = false,
    val eventSink: (SportZonesEvent) -> Unit,
) : CircuitUiState, SavesChanges, DiscardsChanges {
    override fun back() = eventSink(SportZonesEvent.Back)

    override fun discard() = eventSink(SportZonesEvent.Discard)

    override fun keepEditing() = eventSink(SportZonesEvent.KeepEditing)

    /** False until the form is filled from the saved values, so a save can't blank values the athlete never saw. */
    val loaded: Boolean
        get() = content.hasLoaded

    /** Whether [kind]'s section shows. */
    fun offers(kind: ZoneKind): Boolean = kinds.any { it.kind == kind }

    /** Every field holds a value it takes ([invalidThreshold] is null). */
    val valid: Boolean
        get() = invalidThreshold == null

    /**
     * Whether Save can be tapped: the saved values are in, something changed, every field holds a value it takes, and no save is running.
     */
    override val canSave: Boolean
        get() = ChangeTexts.canSave(loaded, changes.isNotEmpty(), valid, saving)

    override val changesTitle: AppText
        get() = ChangeTexts.title(changes.size)

    /** The changes by name, or, while a field holds Save back, which one to fix ("Fix Threshold pace to save"). */
    override val changesLine: AppText
        get() = ChangeTexts.line(changes, problem = invalidThreshold?.let(ZoneTexts::fixToSave))

    /** The first field, in the form's order, whose text isn't a value it takes; null when every one is. */
    val invalidThreshold: ZoneThreshold?
        get() =
            listOf(ZoneThreshold.Pace, ZoneThreshold.ThresholdHeartRate, ZoneThreshold.MaxHeartRate, ZoneThreshold.Power).firstOrNull {
                !isValid(it, text(it))
            }

    /** [threshold]'s text as typed; blank for resting heart rate, which a sport's zones don't take. */
    private fun text(threshold: ZoneThreshold): String =
        when (threshold) {
            ZoneThreshold.Pace -> thresholdPace.text.toString()
            ZoneThreshold.ThresholdHeartRate -> thresholdHeartRate.text.toString()
            ZoneThreshold.MaxHeartRate -> maxHeartRate.text.toString()
            ZoneThreshold.Power -> functionalThresholdPower.text.toString()
            ZoneThreshold.RestingHeartRate -> ""
        }

    /** Whether [text] is blank or a value [threshold] takes, a pace per [paceUnit]. A UI asks with the text it shows. */
    fun isValid(threshold: ZoneThreshold, text: String): Boolean = threshold.isValid(text, paceUnit)

    /** What [threshold]'s field takes, shown under it while [text] isn't a value it takes; null while it is. */
    fun problem(threshold: ZoneThreshold, text: String): AppText? = if (isValid(threshold, text)) null else ZoneTexts.invalid(threshold)
}

sealed interface SportZonesEvent {
    /** Leaves, or asks first ([SportZonesState.confirmDiscard]) when there are unsaved changes. */
    data object Back : SportZonesEvent

    data object Discard : SportZonesEvent

    data object KeepEditing : SportZonesEvent

    /** Loads the saved values again after a failed first load. */
    data object Retry : SportZonesEvent

    data class HeartRateModelChanged(val token: String) : SportZonesEvent

    data class PowerModelChanged(val token: String) : SportZonesEvent

    data class SpeedModelChanged(val token: String) : SportZonesEvent

    data object Save : SportZonesEvent

    /** Asks ([SportZonesState.confirmRemove]) whether to drop the sport's own thresholds, so it uses the defaults again. */
    data object Remove : SportZonesEvent

    /** Answers [Remove]: [yes] drops the sport's own thresholds and leaves. */
    data class ConfirmRemove(val yes: Boolean) : SportZonesEvent
}
