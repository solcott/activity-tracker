package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.formContent
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.of
import io.github.solcott.activitytracker.app.readyFormContent
import io.github.solcott.activitytracker.app.rememberFormSeed
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.data.activity.PrivacySettings
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.activity.TooManyZonesException
import io.github.solcott.activitytracker.data.activity.ZonesUnreadableException
import io.github.solcott.activitytracker.data.activity.zonesOutcome
import io.github.solcott.activitytracker.lexicon.app.MAX_METERS
import io.github.solcott.activitytracker.lexicon.app.MIN_RADIUS_METERS
import io.github.solcott.activitytracker.lexicon.app.PrivacyZone
import io.github.solcott.activitytracker.lexicon.app.PrivacyZonesRecord
import io.github.solcott.activitytracker.lexicon.app.STEP_METERS
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.emptyFlow

/** Radii and hidden start/end distances, in the lexicon's steps. */
internal val PRIVACY_CHOICES: ImmutableList<Int> =
    (PrivacyZonesRecord.MIN_RADIUS_METERS..PrivacyZonesRecord.MAX_METERS step PrivacyZonesRecord.STEP_METERS).toList().toImmutableList()

/**
 * The athlete's privacy zones and hidden start and end, as Privacy zones and Settings' search both change them (ui/settings-search): read
 * once when first shown, then as each save here returned them, and saved directly on each change, which re-trims their activities in the
 * background (`ActivityRepository.repairRoutesOnSave`, run for the session). Zones that can't be read can't be changed, so a save never
 * starts from nothing and drops them. One save at a time.
 */
@Stable
class PrivacyZoneSettings
internal constructor(
    private val privacy: PrivacyZones,
    private val flights: SingleFlight,
    private val onError: (UiError?) -> Unit,
    private val reload: () -> Unit,
    shown: MutableState<PrivacySettings?>,
    private val loadState: State<ContentState<Unit>>,
) {
    /** The zones as first read, then as each save returned them; null until read. */
    internal var settings by shown

    /** The zones' first read: loading or failed until they are read (ui/content-loading). */
    val content: ContentState<Unit>
        get() = loadState.value

    /** Whether this session can read the zones: one signed in before the `space:` scope can't, and asks to sign in again. */
    val readable: Boolean
        get() = privacy.canRead

    val zones: ImmutableList<PrivacyZone>?
        get() = settings?.zones?.toImmutableList()

    val hideEndsMeters: Int
        get() = settings?.hideEndsMeters ?: 0

    val canEdit: Boolean
        get() = settings != null && privacy.canSave

    val needsSignIn: Boolean
        get() = !readable || (settings != null && !privacy.canSave)

    val saving: Boolean
        get() = flights.isRunning(SAVE)

    /** Whether a radius or the hidden distance can be changed now. */
    val enabled: Boolean
        get() = canEdit && !saving

    fun retry() = reload()

    fun setRadius(index: Int, meters: Int) = save { s ->
        s.copy(zones = s.zones.mapIndexed { i, zone -> if (i == index) zone.copy(radiusMeters = meters) else zone })
    }

    fun remove(index: Int) = save { s -> s.copy(zones = s.zones.filterIndexed { i, _ -> i != index }) }

    fun setHideEnds(meters: Int) = save { s -> s.copy(hideEndsMeters = meters) }

    /** Adds a zone at [latitude], [longitude] (its stored centre offset from there); the caller runs it in its own flight. */
    internal suspend fun add(latitude: Double, longitude: Double, radiusMeters: Int, label: String) {
        settings = privacy.add(latitude, longitude, radiusMeters, label)
    }

    private fun save(change: (PrivacySettings) -> PrivacySettings) {
        val current = settings ?: return
        onError(null)
        flights.launchAction(SAVE, ::privacyErrorOf, onError = onError) { settings = privacy.save(change(current)) }
    }

    internal companion object {
        const val SAVE = "privacy.save"
    }
}

/** Why a privacy zones change failed. */
internal fun privacyErrorOf(e: Throwable): UiError =
    when (e) {
        is TooManyZonesException -> UiError(UiError.Kind.TooManyZones)
        is ZonesUnreadableException -> UiError.of(UiError.Kind.LoadPrivacyZones, e)
        else -> uiErrorOf(UiError.Kind.SavePrivacyZones, e)
    }

@Composable
internal fun rememberPrivacyZoneSettings(privacy: PrivacyZones, flights: SingleFlight, onError: (UiError?) -> Unit): PrivacyZoneSettings {
    val reload = rememberReload()
    val readable = privacy.canRead
    val loaded = produceRetainedContentState<PrivacySettings?>(null, reload.key) { if (readable) privacy.zonesOutcome() else emptyFlow() }
    // As read when first loaded, then as each save returned them: later loads change nothing.
    val shown = rememberRetained { mutableStateOf<PrivacySettings?>(null) }
    val seed = rememberFormSeed(loaded) { shown.value = it }
    val content = rememberUpdatedState(if (readable) loaded.formContent(seeded = seed != null) else readyFormContent())
    return remember(privacy, flights) { PrivacyZoneSettings(privacy, flights, onError, reload::retry, shown, content) }
}
