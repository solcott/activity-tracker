package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.record.VenueEvent
import io.github.solcott.activitytracker.app.record.VenueField
import io.github.solcott.activitytracker.app.record.VenueNoun
import io.github.solcott.activitytracker.app.record.VenueOption
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.VenueChange
import io.github.solcott.activitytracker.data.segments.SegmentMatching
import io.github.solcott.activitytracker.data.segments.SegmentPrefsRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.sites.VenuePicks
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GetActivityVenues
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import io.github.solcott.activitytracker.lexicon.app.admits
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.PlaceLocator
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay

/**
 * Edit activity's Venue strip (sites/venues): the field it shows, the pick to save when the athlete changed it, and whether one is named.
 */
internal class EditVenue(val field: VenueField?, val change: VenueChange?, val namesVenue: Boolean)

/** The facilities that admit an activity of [type] (sites/venues): what its Venue strip offers; empty when none does. */
internal fun venueFacilities(type: ActivityType): ImmutableList<String> =
    VenueFacility.all.filter { VenueFacility.admits(it, type.sport, type.subSport) }.toImmutableList()

/**
 * The Venue strip of [shown], offered while its sport and sub-sport ([type]) are ones some venue facility admits: the venue the track
 * starts in and the athlete's venues from `getActivityVenues`, the Nearby row, a search by name, and the athlete's pick. Picking a venue,
 * or None over a stored pick, is a change; None with no pick stored isn't.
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
    val matchingOff = rememberMatchingOff(offered, segmentPrefs)
    val seeded = seededPick(shown)
    val pick = picked ?: seeded
    val change = picked?.takeIf { it.site != seeded?.site }
    if (offered) visitedVenue(shown)?.let(known::keep)
    rememberPickedName(pick?.site?.takeIf { offered && it !in known }, sites)?.let(known::keep)
    if (!offered) return remember { EditVenue(null, null, false) }

    val listedOptions = VenueOptions.of(listed, nearby.near, results)
    listedOptions.all.forEach(known::keep)
    val field =
        VenueField(
            chosen = pick?.site?.let { known[it] ?: VenueOption(it, "") },
            trackStart = listedOptions.trackStart,
            yours = listedOptions.yours,
            nearby = nearby.status,
            near = listedOptions.near,
            noun = VenueNoun.of(facilities),
            loading = listed == null,
            matchingOff = matchingOff,
            askPermission = nearby.askPermission,
            query = query,
            results = listedOptions.results,
            noResults = trimmed.isNotEmpty() && results.isEmpty(),
        ) { event ->
            if (event is VenueEvent.Pick) picked = VenueChange(event.uri) else nearby.onEvent(event, flights, facilities)
        }
    return EditVenue(field, change, namesVenue = pick?.site != null)
}

/** Whether the athlete's segment matching is known off, so a pick counts only once it's on; read once the strip is offered. */
@Composable
private fun rememberMatchingOff(offered: Boolean, segmentPrefs: SegmentPrefsRepository): Boolean {
    val matching by segmentPrefs.current.collectAsState()
    LaunchedEffect(offered) { if (offered) runSuspendCatching { segmentPrefs.load() } }
    return matching != null && matching != SegmentMatching.ON
}

/** The pick [shown] has stored, None as a pick of null; null when it has none. */
private fun seededPick(shown: ActivityView?): VenueChange? = shown?.effectiveRecord()?.venue?.let { VenueChange(it.site?.value) }

/** The venue [shown]'s visit names, when the viewer may see one. */
private fun visitedVenue(shown: ActivityView?): VenueOption? = shown?.site?.takeIf { it.kind == SiteKind.VENUE }?.venueOption()

/** The athlete's venues fitting [activity]'s sport and where its track starts; null while they load, none after a failed read. */
@Composable
private fun rememberActivityVenues(activity: AtUri?, picks: VenuePicks): GetActivityVenues.Output? {
    val listed by
        produceState<GetActivityVenues.Output?>(null, activity) {
            value = activity?.let {
                runSuspendCatching { picks.activityVenues(it) }.getOrNull() ?: GetActivityVenues.Output(yours = emptyList())
            }
        }
    return listed
}

/** The picked venue no list has shown ([uri]), read so the closed strip names it; null until read, and after a failed read. */
@Composable
private fun rememberPickedName(uri: String?, sites: SiteRepository): VenueOption? {
    val read by
        produceState<VenueOption?>(null, uri) {
            value = uri?.let { runSuspendCatching { sites.site(AtUri(it)) }.getOrNull()?.venueOption() }
        }
    return read
}

/** The venues named [query] holding any of [facilities], nearest [near] first within a match, a moment after the athlete stops typing. */
@Composable
private fun rememberVenueSearch(query: String, facilities: ImmutableList<String>, near: GeoPoint?, picks: VenuePicks): List<SiteView> {
    val results by
        produceState(emptyList<SiteView>(), query, near) {
            value = emptyList()
            if (query.isEmpty()) return@produceState
            delay(SEARCH_DEBOUNCE_MS)
            value = runSuspendCatching { picks.search(query, facilities, near) }.getOrNull().orEmpty()
        }
    return results
}

private const val SEARCH_DEBOUNCE_MS = 300L
