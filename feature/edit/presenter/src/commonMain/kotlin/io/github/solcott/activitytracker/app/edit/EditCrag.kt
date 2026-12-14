package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.record.CragEvent
import io.github.solcott.activitytracker.app.record.CragField
import io.github.solcott.activitytracker.app.record.CragOption
import io.github.solcott.activitytracker.app.record.CragSource
import io.github.solcott.activitytracker.app.segment.CragTexts
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.CragChange
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityCragView
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay

/** Edit activity's Crag strip (sites/crags): the field it shows, and the pick to save when the athlete changed it. */
internal class EditCrag(val field: CragField?, val change: CragChange?)

/**
 * The Crag strip of [shown], offered while the activity is a climb ([type]): the crags near its track from `getActivityCrags`, a search
 * over every crag by name, and the athlete's pick. Picking anything, None included, is a change from a record with no pick, since the pick
 * then stands over whatever the track says.
 */
@Composable
internal fun rememberEditCrag(shown: ActivityView?, type: ActivityType, sites: SiteRepository): EditCrag {
    val offered = shown != null && type.sport == Sport.CLIMB
    val uri = shown?.uri
    // What the athlete picked here: null until they pick, a pick of null for None.
    var picked by rememberRetained(uri) { mutableStateOf<CragChange?>(null) }
    // Every crag the strip has shown, so a pick keeps its name once the search moves on.
    val known = rememberRetained(uri) { mutableStateMapOf<String, CragOption>() }
    val nearby = rememberNearbyCrags(uri?.takeIf { offered }, sites)
    val query = rememberTextFieldState()
    val trimmed = query.text.trim().toString()
    val results = rememberCragSearch(trimmed.takeIf { offered }.orEmpty(), sites)
    if (!offered || shown == null) return remember { EditCrag(null, null) }

    val nearbyOptions = nearby.orEmpty().map { it.option() }
    val resultOptions = results.orEmpty().map { it.option(distance = null, fromTrack = false) }
    shown.site?.takeIf { it.kind == SiteKind.CRAG }?.let { known.getOrPut(it.uri.value) { it.option() } }
    (nearbyOptions + resultOptions).forEach { known[it.uri] = it }

    val seeded = shown.effectiveRecord().crag?.let { CragChange(it.site?.value) }
    val pick = picked ?: seeded
    val chosen = (if (pick != null) pick.site else nearbyOptions.firstOrNull { it.fromTrack }?.uri)?.let { known[it] ?: CragOption(it, "") }
    val field =
        CragField(
            nearby = nearbyOptions.toImmutableList(),
            chosen = chosen,
            source = sourceOf(chosen, pick),
            loading = nearby == null,
            hasTrack = nearbyOptions.isNotEmpty(),
            query = query,
            results = resultOptions.toImmutableList(),
            noResults = trimmed.isNotEmpty() && results?.isEmpty() == true,
        ) { event ->
            when (event) {
                is CragEvent.Pick -> picked = CragChange(event.uri)
            }
        }
    val change = picked?.takeIf { seeded == null || it.site != seeded.site }
    return EditCrag(field, change)
}

/**
 * The crags near [activity]'s track, nearest first; null while they load or with no activity, none after a failed first read. Retained, and
 * a failed re-read (back from Add a missing route) keeps the earlier answer, so the track's crag stays chosen.
 */
@Composable
private fun rememberNearbyCrags(activity: AtUri?, sites: SiteRepository): List<ActivityCragView>? {
    // Not keyed on [activity], which is null again while a recreated screen's activity loads.
    var read by rememberRetained { mutableStateOf<NearbyCrags?>(null) }
    val nearby = read?.takeIf { it.activity == activity }?.crags
    LaunchedEffect(activity) {
        if (activity == null) return@LaunchedEffect
        val crags = runSuspendCatching { sites.activityCrags(activity) }.getOrNull()
        if (crags != null || read?.activity != activity) read = NearbyCrags(activity, crags.orEmpty())
    }
    return nearby
}

/** The crags [rememberNearbyCrags] last read for [activity]. */
private class NearbyCrags(val activity: AtUri, val crags: List<ActivityCragView>)

/** Where the strip's [chosen] crag comes from: the athlete's [pick] when they made one, else the track. */
private fun sourceOf(chosen: CragOption?, pick: CragChange?): CragSource =
    when {
        chosen == null -> CragSource.None
        pick != null -> CragSource.Pick
        else -> CragSource.Track
    }

/**
 * The crags named [query], a moment after the athlete stops typing; empty for a blank query, null while the search is on its way and after
 * it failed, so No results shows only for an answer.
 */
@Composable
private fun rememberCragSearch(query: String, sites: SiteRepository): List<SiteView>? {
    val results by
        produceState<List<SiteView>?>(emptyList(), query) {
            value = if (query.isEmpty()) emptyList() else null
            if (query.isEmpty()) return@produceState
            delay(SEARCH_DEBOUNCE_MS)
            value = runSuspendCatching { sites.searchCrags(query) }.getOrNull()
        }
    return results
}

/** The crag an activity's visit names, as the strip lists it. */
private fun SiteViewBasic.option(): CragOption = CragOption(uri.value, name, climbing?.area, boulder = CragTexts.isBoulderField(climbing))

private fun ActivityCragView.option(): CragOption = site.option(distance, fromTrack = chosen == true)

private fun SiteView.option(distance: Int?, fromTrack: Boolean): CragOption =
    CragOption(
        uri = uri.value,
        name = name ?: record.name,
        area = record.climbing?.area?.trim()?.takeIf { it.isNotEmpty() },
        distance = distance,
        fromTrack = fromTrack,
        boulder = CragTexts.isBoulderField(record.climbing),
    )

private const val SEARCH_DEBOUNCE_MS = 300L
