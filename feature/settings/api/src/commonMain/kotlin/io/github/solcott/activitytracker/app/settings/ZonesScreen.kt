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
import io.github.solcott.activitytracker.data.training.PaceUnit
import io.github.solcott.activitytracker.data.training.Zone
import io.github.solcott.activitytracker.data.training.ZoneModel
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.hasLoaded
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf

/** Edits the signed-in athlete's default training thresholds and the heart rate and power zones derived from them. */
@CircuitSerializable(SessionScope::class) data object ZonesScreen : SettingsPage

@Immutable
data class ZonesState(
    /** Lactate threshold heart rate, bpm as typed. */
    val thresholdHeartRate: TextFieldState,
    /** Bpm as typed. */
    val maxHeartRate: TextFieldState,
    /** Bpm as typed. */
    val restingHeartRate: TextFieldState,
    /** Threshold power (FTP), watts as typed. */
    val functionalThresholdPower: TextFieldState,
    val heartRateModel: ZoneModel,
    val heartRateModels: ImmutableList<ZoneModel>,
    /** [heartRateModel]'s zones, or null while a threshold it needs is missing. */
    val heartRateZones: ImmutableList<Zone>?,
    val powerModel: ZoneModel,
    val powerModels: ImmutableList<ZoneModel>,
    /** [powerModel]'s zones, or null while FTP is missing. */
    val powerZones: ImmutableList<Zone>?,
    /** The `Threshold` values imported activities may update from the recording device's settings. */
    val autoUpdate: ImmutableSet<String>,
    /** The saved values the form is filled from: loading or failed until it is, then loaded. */
    val content: ContentState<Unit>,
    override val saving: Boolean,
    /** Why a save failed. */
    val error: UiError?,
    /** What's unsaved, by name ([ZoneChanges]): each changed threshold, then each zone kind whose model changed. */
    val changes: ImmutableList<AppText> = persistentListOf(),
    /** Asking whether to drop [changes] before leaving. */
    override val confirmDiscard: Boolean = false,
    val eventSink: (ZonesEvent) -> Unit,
) : CircuitUiState, SavesChanges, DiscardsChanges {
    override fun back() = eventSink(ZonesEvent.Back)

    override fun discard() = eventSink(ZonesEvent.Discard)

    override fun keepEditing() = eventSink(ZonesEvent.KeepEditing)

    /** False until the form is filled from the saved values, so a save can't blank values the athlete never saw. */
    val loaded: Boolean
        get() = content.hasLoaded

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

    /** The changes by name, or, while a field holds Save back, which one to fix ("Fix Max heart rate to save"). */
    override val changesLine: AppText
        get() = ChangeTexts.line(changes, problem = invalidThreshold?.let(ZoneTexts::fixToSave))

    /** The first field, in the form's order, whose text isn't a value it takes; null when every one is. */
    val invalidThreshold: ZoneThreshold?
        get() =
            listOf(ZoneThreshold.ThresholdHeartRate, ZoneThreshold.MaxHeartRate, ZoneThreshold.RestingHeartRate, ZoneThreshold.Power)
                .firstOrNull { !isValid(it, text(it)) }

    /** [threshold]'s text as typed; blank for pace, which the default zones don't take. */
    private fun text(threshold: ZoneThreshold): String =
        when (threshold) {
            ZoneThreshold.ThresholdHeartRate -> thresholdHeartRate.text.toString()
            ZoneThreshold.MaxHeartRate -> maxHeartRate.text.toString()
            ZoneThreshold.RestingHeartRate -> restingHeartRate.text.toString()
            ZoneThreshold.Power -> functionalThresholdPower.text.toString()
            ZoneThreshold.Pace -> ""
        }

    /** Whether [text] is blank or a value [threshold] takes. A UI asks with the text it shows, which can be ahead of the state's. */
    fun isValid(threshold: ZoneThreshold, text: String): Boolean = threshold.isValid(text, PaceUnit.PerKilometer)

    /** What [threshold]'s field takes, shown under it while [text] isn't a value it takes; null while it is. */
    fun problem(threshold: ZoneThreshold, text: String): AppText? = if (isValid(threshold, text)) null else ZoneTexts.invalid(threshold)

    /** Whether imported activities may update [threshold]. */
    fun autoUpdates(threshold: ZoneThreshold): Boolean = threshold.token in autoUpdate
}

sealed interface ZonesEvent {
    /** Leaves, or asks first ([ZonesState.confirmDiscard]) when there are unsaved changes. */
    data object Back : ZonesEvent

    data object Discard : ZonesEvent

    data object KeepEditing : ZonesEvent

    /** Loads the saved values again after a failed first load. */
    data object Retry : ZonesEvent

    data class HeartRateModelChanged(val token: String) : ZonesEvent

    data class PowerModelChanged(val token: String) : ZonesEvent

    /** Whether imports may update [threshold], a `Threshold` value. */
    data class AutoUpdateChanged(val threshold: String, val enabled: Boolean) : ZonesEvent

    data object Save : ZonesEvent
}
