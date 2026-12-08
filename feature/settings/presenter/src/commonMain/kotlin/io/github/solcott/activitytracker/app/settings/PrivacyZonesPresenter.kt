package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.privacyErrorOf
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.location.LocationTracker
import io.github.solcott.activitytracker.textfield.clearText
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** A zone added at the current location starts at this radius; the athlete can change it. */
internal const val NEW_ZONE_RADIUS_METERS = 400

private val LOCATION_TIMEOUT = 30.seconds

/**
 * The athlete's privacy zones, through the holder Settings' search shares ([PrivacyZoneSettings]), plus adding a zone at the current
 * location on a phone.
 */
@CircuitInject(PrivacyZonesScreen::class, SessionScope::class)
@Composable
fun PrivacyZonesPresenter(
    navigator: Navigator,
    privacy: PrivacyZones,
    tracker: LocationTracker,
    auth: AuthRepository,
): PrivacyZonesState {
    // Why a change failed; never a loading failure, which is the holder's content.
    var error by remember { mutableStateOf<UiError?>(null) }
    var hasPermission by remember { mutableStateOf(tracker.hasPermission()) }
    val label = rememberTextFieldState()
    val flights = rememberSingleFlight()
    val zones = rememberPrivacyZoneSettings(privacy, flights) { error = it }
    val locating = flights.isRunning(PrivacyZonesEvent.AddAtCurrentLocation)

    fun addHere() {
        error = null
        flights.launchAction(PrivacyZonesEvent.AddAtCurrentLocation, ::privacyErrorOf, onError = { error = it }) {
            val here = withTimeoutOrNull(LOCATION_TIMEOUT) { tracker.updates().first() }
            if (here == null) {
                error = UiError(UiError.Kind.NoLocation)
                return@launchAction
            }
            zones.add(here.latitude, here.longitude, NEW_ZONE_RADIUS_METERS, label.text.toString())
            label.clearText()
        }
    }

    return PrivacyZonesState(
        content = zones.content,
        zones = zones.zones,
        hideEndsMeters = zones.hideEndsMeters,
        choices = PRIVACY_CHOICES,
        canEdit = zones.canEdit,
        saving = zones.saving,
        canUseLocation = tracker.isSupported,
        hasLocationPermission = hasPermission,
        locating = locating,
        label = label,
        needsSignIn = zones.needsSignIn,
        error = error,
    ) { event ->
        when (event) {
            PrivacyZonesEvent.Back -> navigator.pop()

            PrivacyZonesEvent.Retry -> zones.retry()

            is PrivacyZonesEvent.RadiusChanged -> zones.setRadius(event.index, event.meters)

            is PrivacyZonesEvent.Remove -> zones.remove(event.index)

            is PrivacyZonesEvent.HideEndsChanged -> zones.setHideEnds(event.meters)

            PrivacyZonesEvent.AddAtCurrentLocation -> if (hasPermission) addHere()

            is PrivacyZonesEvent.PermissionResult -> {
                hasPermission = event.granted
                if (event.granted) addHere()
            }

            PrivacyZonesEvent.SignInAgain -> flights.launch(PrivacyZonesEvent.SignInAgain) { auth.signInAgain() }
        }
    }
}
