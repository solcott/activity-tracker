package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.record.VenueEvent
import io.github.solcott.activitytracker.app.record.VenueNearby
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.sites.NearVenue
import io.github.solcott.activitytracker.data.sites.VenuePicks
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.PlaceLocator
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The Nearby row's holder (sites/venues): asks for one location fix only when [ask] is called, keeps it rounded ([VenuePicks.rounded]) and
 * only until [close], and remembers a refusal (or no fix) for as long as it lives, so the editor never asks twice.
 */
@Stable
internal class VenueNearbyHolder(private val locator: PlaceLocator, private val picks: VenuePicks) {
    /** The platform has a location to ask for at all: none on the web. */
    private val available = locator.permission() != false

    var status by mutableStateOf(if (available) VenueNearby.Offer else VenueNearby.Unavailable)
        private set

    var askPermission by mutableStateOf(false)
        private set

    /** The venues near the fix, nearest first; empty unless [status] is Found. */
    var near by mutableStateOf(emptyList<NearVenue>())
        private set

    /** The fix, rounded; null unless the strip is open after finding. Never written anywhere: it lives here alone. */
    var fix by mutableStateOf<GeoPoint?>(null)
        private set

    private var finding: Job? = null

    /** Use my location: the platform's permission first when it's never been asked, else one fix. Nothing after a refusal. */
    fun ask(flights: SingleFlight, facilities: List<String>) {
        if (status != VenueNearby.Offer) return
        when (locator.permission()) {
            true -> find(flights, facilities)
            null -> askPermission = true
            false -> refused()
        }
    }

    /** The platform's answer to [askPermission]. */
    fun answered(granted: Boolean, flights: SingleFlight, facilities: List<String>) {
        if (!askPermission) return
        askPermission = false
        if (granted) find(flights, facilities) else refused()
    }

    /** The Nearby row's events: Use my location, the permission's answer, and the strip closing. */
    fun onEvent(event: VenueEvent, flights: SingleFlight, facilities: List<String>) {
        when (event) {
            VenueEvent.UseLocation -> ask(flights, facilities)
            is VenueEvent.PermissionResult -> answered(event.granted, flights, facilities)
            VenueEvent.Closed -> close()
            is VenueEvent.Pick -> Unit
        }
    }

    /** The strip closed: the fix and what it found are dropped; a refusal stays. */
    fun close() {
        finding?.cancel()
        finding = null
        fix = null
        near = emptyList()
        askPermission = false
        if (status != VenueNearby.Off && status != VenueNearby.Unavailable) status = VenueNearby.Offer
    }

    private fun refused() {
        status = VenueNearby.Off
    }

    private fun find(flights: SingleFlight, facilities: List<String>) {
        status = VenueNearby.Finding
        finding =
            flights.launch(FIND_KEY) {
                val here = withTimeoutOrNull(FIX_LIMIT) { locator.here() }
                if (here == null) {
                    refused()
                    return@launch
                }
                val rounded = VenuePicks.rounded(here)
                fix = rounded
                val found = runSuspendCatching { picks.near(rounded, facilities) }.getOrNull()
                when {
                    found == null -> close()
                    found.isEmpty() -> status = VenueNearby.NoneNearby
                    else -> {
                        near = found
                        status = VenueNearby.Found
                    }
                }
            }
        // The flight is the screen's: a screen that leaves mid-find (a rotation, another screen pushed) cancels it, and this holder,
        // retained, would otherwise come back Finding with the ask refused.
        finding?.invokeOnCompletion { if (it != null && status == VenueNearby.Finding) status = VenueNearby.Offer }
    }

    private companion object {
        const val FIND_KEY = "venueNearby"
        val FIX_LIMIT = 30.seconds
    }
}
