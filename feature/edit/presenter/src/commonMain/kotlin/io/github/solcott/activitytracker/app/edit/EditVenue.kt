package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.record.VenueEvent
import io.github.solcott.activitytracker.app.record.VenueField
import io.github.solcott.activitytracker.app.record.VenueNearby
import io.github.solcott.activitytracker.app.record.VenueNoun
import io.github.solcott.activitytracker.app.record.VenueOption
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.segment.VenueTexts
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.VenueChange
import io.github.solcott.activitytracker.data.segments.SegmentMatching
import io.github.solcott.activitytracker.data.segments.SegmentPrefsRepository
import io.github.solcott.activitytracker.data.sites.NearVenue
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.sites.VenuePicks
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ActivityVenueView
import io.github.solcott.activitytracker.lexicon.app.GetActivityVenues
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import io.github.solcott.activitytracker.lexicon.app.admits
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.PlaceLocator
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** Edit activity's Venue strip (sites/venues): the field it shows, the pick to save when the athlete changed it, and whether one is named. */
internal class EditVenue(val field: VenueField?, val change: VenueChange?, val namesVenue: Boolean)

/** The facilities that admit an activity of [type] (sites/venues): what its Venue strip offers; empty when none does. */
internal fun venueFacilities(type: ActivityType): List<String> =
    VenueFacility.all.filter { VenueFacility.admits(it, type.sport, type.subSport) }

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
    }

    private companion object {
        const val FIND_KEY = "venueNearby"
        val FIX_LIMIT = 30.seconds
    }
}

/**
 * The Venue strip of [shown], offered while its sport and sub-sport ([type]) are ones some venue facility admits: the venue the track starts
 * in and the athlete's venues from `getActivityVenues`, the Nearby row, a search by name, and the athlete's pick. Picking a venue, or None
 * over a stored pick, is a change; None with no pick stored isn't.
 */
@Composable
@Suppress("LongParameterList", "LongMethod") // The strip's sources, and one field built from them.
internal fun rememberEditVenue(
    shown: ActivityView?,
    type: ActivityType,
    picks: VenuePicks,
    sites: SiteRepository,
    locator: PlaceLocator,
    segmentPrefs: SegmentPrefsRepository,
): EditVenue {
    val facilities = venueFacilities(type)
    val offered = shown != null && facilities.isNotEmpty()
    val uri = shown?.uri
    // What the athlete picked here: null until they pick, a pick of null for None.
    var picked by rememberRetained(uri) { mutableStateOf<VenueChange?>(null) }
    // Every venue the strip has shown, so a pick keeps its name once the search or Nearby moves on.
    val known = rememberRetained(uri) { mutableStateMapOf<String, VenueOption>() }
    // Kept while the editor is open, so a refusal is never asked again.
    val nearby = rememberRetained(uri) { VenueNearbyHolder(locator, picks) }
    val flights = rememberSingleFlight()
    val listed = rememberActivityVenues(uri?.takeIf { offered }, picks)
    val query = rememberTextFieldState()
    val trimmed = query.text.trim().toString()
    val results = rememberVenueSearch(trimmed.takeIf { offered }.orEmpty(), facilities, nearby.fix, picks)
    val matching by segmentPrefs.current.collectAsState()
    LaunchedEffect(offered) { if (offered) runSuspendCatching { segmentPrefs.load() } }
    val seeded = shown?.effectiveRecord()?.venue?.let { VenueChange(it.site?.value) }
    val pick = picked ?: seeded
    val change = picked?.takeIf { it.site != seeded?.site }
    if (offered) shown?.site?.takeIf { it.kind == SiteKind.VENUE }?.let { known.getOrPut(it.uri.value) { it.option() } }
    rememberPickedName(pick?.site?.takeIf { offered && it !in known }, sites) { known[it.uri] = it }
    if (!offered || shown == null) return remember { EditVenue(null, null, false) }

    val trackStart = listed?.trackStart?.option(trackStart = true)
    val yours = listed?.yours.orEmpty().map { it.option() }
    val near = nearby.near.map { it.site.option(distance = it.distance) }
    val resultOptions = results.map { it.option() }
    (yours + near + resultOptions + listOfNotNull(trackStart?.copy(trackStart = false))).forEach { known.getOrPut(it.uri) { it } }

    val chosen = pick?.site?.let { known[it] ?: VenueOption(it, "") }
    val field =
        VenueField(
            chosen = chosen,
            trackStart = trackStart,
            yours = yours.toImmutableList(),
            nearby = nearby.status,
            near = near.toImmutableList(),
            noun = VenueNoun.of(facilities),
            loading = listed == null,
            matchingOff = matching != null && matching != SegmentMatching.ON,
            askPermission = nearby.askPermission,
            query = query,
            results = resultOptions.toImmutableList(),
            noResults = trimmed.isNotEmpty() && results.isEmpty(),
        ) { event ->
            when (event) {
                is VenueEvent.Pick -> picked = VenueChange(event.uri)
                VenueEvent.UseLocation -> nearby.ask(flights, facilities)
                is VenueEvent.PermissionResult -> nearby.answered(event.granted, flights, facilities)
                VenueEvent.Closed -> nearby.close()
            }
        }
    return EditVenue(field, change, namesVenue = pick?.site != null)
}

/** The athlete's venues fitting [activity]'s sport and where its track starts; null while they load, none after a failed read. */
@Composable
private fun rememberActivityVenues(activity: AtUri?, picks: VenuePicks): GetActivityVenues.Output? {
    val listed by
        produceState<GetActivityVenues.Output?>(null, activity) {
            value =
                activity?.let {
                    runSuspendCatching { picks.activityVenues(it) }.getOrNull() ?: GetActivityVenues.Output(yours = emptyList())
                }
        }
    return listed
}

/** Reads the name of a picked venue no list has shown ([uri]), so the closed strip names it; nothing after a failed read. */
@Composable
private fun rememberPickedName(uri: String?, sites: SiteRepository, onRead: (VenueOption) -> Unit) {
    LaunchedEffect(uri) {
        if (uri == null) return@LaunchedEffect
        runSuspendCatching { sites.site(AtUri(uri)) }.getOrNull()?.let { onRead(it.option()) }
    }
}

/** The venues named [query] holding any of [facilities], nearest [near] first within a match, a moment after the athlete stops typing. */
@Composable
private fun rememberVenueSearch(query: String, facilities: List<String>, near: GeoPoint?, picks: VenuePicks): List<SiteView> {
    val results by
        produceState(emptyList<SiteView>(), query, near) {
            value = emptyList()
            if (query.isEmpty()) return@produceState
            delay(SEARCH_DEBOUNCE_MS)
            value = runSuspendCatching { picks.search(query, facilities, near) }.getOrNull().orEmpty()
        }
    return results
}

/** The venue an activity's visit names, as the strip lists it. */
private fun SiteViewBasic.option(): VenueOption = VenueOption(uri.value, name, VenueTexts.facilities(venue).toImmutableList())

private fun ActivityVenueView.option(): VenueOption = site.option(sessions = sessions)

private fun SiteView.option(sessions: Int? = null, distance: Int? = null, trackStart: Boolean = false): VenueOption =
    VenueOption(
        uri = uri.value,
        name = name ?: record.name,
        facilities = VenueTexts.facilities(record.venue).toImmutableList(),
        sessions = sessions,
        distance = distance,
        trackStart = trackStart,
    )

private const val SEARCH_DEBOUNCE_MS = 300L
