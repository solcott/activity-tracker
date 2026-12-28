package io.github.solcott.activitytracker.app.record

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
import io.github.solcott.activitytracker.app.rememberSearchResults
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.VenueChange
import io.github.solcott.activitytracker.data.segments.SegmentMatching
import io.github.solcott.activitytracker.data.segments.SegmentPrefsRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.sites.VenuePicks
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.GetActivityVenues
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import io.github.solcott.activitytracker.lexicon.app.admits
import io.github.solcott.activitytracker.location.PlaceLocator
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The activity form's Venue strip (sites/venues): the field it shows, the pick to save when the athlete changed it, and whether one is
 * named.
 */
class VenueEditor(val field: VenueField?, val change: VenueChange?, val namesVenue: Boolean)

/** The facilities that admit an activity of [type] (sites/venues): what its Venue strip offers; empty when none does. */
fun venueFacilities(type: ActivityType): ImmutableList<String> =
    VenueFacility.all.filter { VenueFacility.admits(it, type.sport, type.subSport) }.toImmutableList()

/**
 * The Venue strip of the activity [uri], or of one not saved yet for null, shown while [offered] and its sport and sub-sport ([type]) are
 * ones some venue facility admits: the venue the track starts in and the athlete's venues from `getActivityVenues`, the Nearby row, a
 * search by name, and the athlete's pick. [stored] is the pick the activity has, None as a pick of null, and [visited] the venue it visits.
 * Picking a venue, or None over a stored pick, is a change; None with no pick stored isn't. What's picked is kept while the strip isn't
 * offered, and while the sport is one the picked venue doesn't admit, when it isn't the choice.
 */
@Composable
@Suppress("LongParameterList", "LongMethod") // The strip's sources, and one field built from them.
fun rememberVenueEditor(
    uri: AtUri?,
    offered: Boolean,
    type: ActivityType,
    picks: VenuePicks,
    sites: SiteRepository,
    locator: PlaceLocator,
    segmentPrefs: SegmentPrefsRepository,
    stored: VenueChange? = null,
    visited: SiteViewBasic? = null,
): VenueEditor {
    val facilities = venueFacilities(type)
    val shown = offered && facilities.isNotEmpty()
    // What the athlete picked here: null until they pick, a pick of null for None.
    var picked by rememberRetained(uri) { mutableStateOf<VenueChange?>(null) }
    // Every venue the strip has shown, so a pick keeps its name once the search or Nearby moves on.
    val known = rememberRetained(uri) { mutableStateMapOf<String, VenueOption>() }
    // Kept while the editor is open, so a refusal is never asked again.
    val nearby = rememberRetained(uri) { VenueNearbyHolder(locator, picks) }
    val flights = rememberSingleFlight()
    val listed = rememberActivityVenues(uri, shown, type, picks)
    val query = rememberTextFieldState()
    val trimmed = query.text.trim().toString()
    val results =
        rememberSearchResults(trimmed.takeIf { shown }.orEmpty(), facilities, nearby.fix) { picks.search(it, facilities, nearby.fix) }
    val matchingOff = rememberMatchingOff(shown, segmentPrefs)
    // A pool picked before the sport became ice skating isn't the skate's venue, but is again once it's a swim.
    val fitting = picked?.takeIf { pick -> pick.site?.let { known[it] }.admittedBy(facilities) }
    val pick = fitting ?: stored
    val change = fitting?.takeIf { it.site != stored?.site }
    if (shown) visited?.takeIf { it.kind == SiteKind.VENUE }?.let { known.keep(it.venueOption()) }
    rememberPickedName(pick?.site?.takeIf { shown && it !in known }, sites)?.let(known::keep)
    if (!shown) return remember { VenueEditor(null, null, false) }

    val listedOptions = VenueOptions.of(listed, nearby.near, results.orEmpty())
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
            noResults = trimmed.isNotEmpty() && results?.isEmpty() == true,
        ) { event ->
            if (event is VenueEvent.Pick) picked = VenueChange(event.uri) else nearby.onEvent(event, flights, facilities)
        }
    return VenueEditor(field, change, namesVenue = pick?.site != null)
}

/** Whether the athlete's segment matching is known off, so a pick counts only once it's on; read once the strip is offered. */
@Composable
private fun rememberMatchingOff(offered: Boolean, segmentPrefs: SegmentPrefsRepository): Boolean {
    val matching by segmentPrefs.current.collectAsState()
    LaunchedEffect(offered) { if (offered) runSuspendCatching { segmentPrefs.load() } }
    return matching != null && matching != SegmentMatching.ON
}

/** Whether this venue has one of [facilities]; one not named, or whose facilities aren't known, counts as having. */
private fun VenueOption?.admittedBy(facilities: List<String>): Boolean =
    this == null || this.facilities.isEmpty() || this.facilities.any { it in facilities }

/**
 * The athlete's venues fitting [activity]'s sport and where its track starts, or for null those fitting [type]; null while they load or
 * while it isn't [offered], none after a failed read.
 */
@Composable
private fun rememberActivityVenues(activity: AtUri?, offered: Boolean, type: ActivityType, picks: VenuePicks): GetActivityVenues.Output? {
    val listed by
        produceState<GetActivityVenues.Output?>(null, activity, offered, type.takeIf { activity == null }) {
            value = null
            if (!offered) return@produceState
            value =
                runSuspendCatching { if (activity != null) picks.activityVenues(activity) else picks.ownVenues(type) }.getOrNull()
                    ?: GetActivityVenues.Output(yours = emptyList())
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
