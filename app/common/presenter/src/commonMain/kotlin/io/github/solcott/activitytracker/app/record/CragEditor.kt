package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.rememberSearchResults
import io.github.solcott.activitytracker.app.segment.CragTexts
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.CragChange
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityCragView
import io.github.solcott.activitytracker.lexicon.app.GetActivityCrags
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.VisitedCragView
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import kotlinx.collections.immutable.toImmutableList

/** The activity form's Crag strip (sites/crags): the field it shows, and the pick to save when the athlete changed it. */
class CragEditor(val field: CragField?, val change: CragChange?)

/**
 * The Crag strip of the activity [uri], or of one not saved yet for null, shown while [offered]: the crags near its track from
 * `getActivityCrags`, or the athlete's own when there are none, a search over every crag by name, and the athlete's pick. [stored] is the
 * pick the activity has, None as a pick of null, and [visited] the crag it visits. Picking anything, None included, is a change from an
 * activity with no pick, since the pick then stands over whatever the track says. What's picked is kept while the strip isn't offered.
 */
@Composable
fun rememberCragEditor(
    uri: AtUri?,
    offered: Boolean,
    sites: SiteRepository,
    stored: CragChange? = null,
    visited: SiteViewBasic? = null,
): CragEditor {
    // What the athlete picked here: null until they pick, a pick of null for None.
    var picked by rememberRetained(uri) { mutableStateOf<CragChange?>(null) }
    // Every crag the strip has shown, so a pick keeps its name once the search moves on.
    val known = rememberRetained(uri) { mutableStateMapOf<String, CragOption>() }
    val lists = rememberCragLists(uri, offered, sites)
    val query = rememberTextFieldState()
    val trimmed = query.text.trim().toString()
    val results = rememberSearchResults(trimmed.takeIf { offered }.orEmpty()) { sites.searchCrags(it) }
    if (!offered) return remember { CragEditor(null, null) }

    val nearbyOptions = lists?.crags.orEmpty().map { it.option() }
    // The track's crags come first: the athlete's own are listed only when it has none to offer.
    val yours = if (nearbyOptions.isEmpty()) lists?.yours.orEmpty().map { it.option() } else emptyList()
    val resultOptions = results.orEmpty().map { it.option(distance = null, fromTrack = false) }
    visited?.takeIf { it.kind == SiteKind.CRAG }?.let { if (it.uri.value !in known) known[it.uri.value] = it.option() }
    (nearbyOptions + yours + resultOptions).forEach { known[it.uri] = it }

    val pick = picked ?: stored
    val chosen = (if (pick != null) pick.site else nearbyOptions.firstOrNull { it.fromTrack }?.uri)?.let { known[it] ?: CragOption(it, "") }
    val field =
        CragField(
            nearby = nearbyOptions.toImmutableList(),
            chosen = chosen,
            source = sourceOf(chosen, pick),
            yours = yours.toImmutableList(),
            loading = lists == null,
            hasTrack = nearbyOptions.isNotEmpty(),
            query = query,
            results = resultOptions.toImmutableList(),
            noResults = trimmed.isNotEmpty() && results?.isEmpty() == true,
        ) { event ->
            when (event) {
                is CragEvent.Pick -> picked = CragChange(event.uri)
            }
        }
    val change = picked?.takeIf { stored == null || it.site != stored.site }
    return CragEditor(field, change)
}

/**
 * What the strip lists for [activity], or for one not saved yet for null: the crags near its track and the athlete's own; null while they
 * load or while it isn't [offered], none after a failed first read. Retained, and a failed re-read (back from Add a missing route) keeps
 * the earlier answer, so the track's crag stays chosen.
 */
@Composable
private fun rememberCragLists(activity: AtUri?, offered: Boolean, sites: SiteRepository): GetActivityCrags.Output? {
    // Not keyed on [activity], which is null again while a recreated screen's activity loads.
    var read by rememberRetained { mutableStateOf<CragLists?>(null) }
    LaunchedEffect(activity, offered) {
        if (!offered) return@LaunchedEffect
        val lists = runSuspendCatching { sites.activityCrags(activity) }.getOrNull()
        val held = read
        if (lists != null || held == null || held.activity != activity)
            read = CragLists(activity, lists ?: GetActivityCrags.Output(crags = emptyList()))
    }
    return read?.takeIf { offered && it.activity == activity }?.lists
}

/** What [rememberCragLists] last read for [activity]. */
private class CragLists(val activity: AtUri?, val lists: GetActivityCrags.Output)

/** Where the strip's [chosen] crag comes from: the athlete's [pick] when they made one, else the track. */
private fun sourceOf(chosen: CragOption?, pick: CragChange?): CragSource =
    when {
        chosen == null -> CragSource.None
        pick != null -> CragSource.Pick
        else -> CragSource.Track
    }

/** The crag an activity's visit names, as the strip lists it. */
private fun SiteViewBasic.option(): CragOption = CragOption(uri.value, name, climbing?.area, boulder = CragTexts.isBoulderField(climbing))

private fun ActivityCragView.option(): CragOption = site.option(distance, fromTrack = chosen == true)

private fun VisitedCragView.option(): CragOption = site.option(distance = null, fromTrack = false).copy(visits = visits)

private fun SiteView.option(distance: Int?, fromTrack: Boolean): CragOption =
    CragOption(
        uri = uri.value,
        name = name ?: record.name,
        area = record.climbing?.area?.trim()?.takeIf { it.isNotEmpty() },
        distance = distance,
        fromTrack = fromTrack,
        boulder = CragTexts.isBoulderField(record.climbing),
    )
