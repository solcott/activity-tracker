package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.SiteConditionGroup
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/** One spot report as the spot summary reads it (sites/water-spots): who, when it was first indexed, its kept tags, water and note. */
internal data class SpotReportFacts(
    val uri: String,
    val author: String,
    val indexedAt: Long,
    val tags: List<String>,
    val waterTemp: Int?,
    val note: String?,
)

/** A group's lead tag, and how many reporters name it. */
internal data class SpotLead(val group: SiteConditionGroup, val value: String, val reporters: Int)

/** A hazard a spot's recent reports name, with how many reporters name it. */
internal data class SpotHazard(val tag: String, val reporters: Int)

/**
 * A spot's conditions from its [SpotReportFacts], before hydration: the lead of each of size, surface and wind, the median water
 * temperature and how many it's from, each hazard with its reporters, how many reporters count, the newest counted report and the newest
 * with a note ([latestNote], a URI), and, with nothing counted, the newest older report's time and tags.
 */
internal data class SpotSummary(
    val leads: List<SpotLead>,
    val waterTemp: Int?,
    val waterTempCount: Int,
    val hazards: List<SpotHazard>,
    val reporters: Int,
    val latestAt: Long?,
    val latestNote: String?,
    val lastReportAt: Long?,
    val lastReportTags: List<String>,
)

/** Reports indexed this recently give a spot's size, surface and wind. */
internal val SPOT_NOW_WINDOW = 6.hours

/** Reports indexed this recently give a spot's water temperature and hazards. */
internal val SPOT_DAYS_WINDOW = 3.days

/** The groups whose lead a spot's conditions give, in order. */
private val LEAD_GROUPS = listOf(SiteConditionGroup.SIZE, SiteConditionGroup.SURFACE, SiteConditionGroup.WIND)

/**
 * Summarises [reports] (already only those the viewer may see, the viewer's mutes left out) at [now] (sites/water-spots). For size, surface
 * and wind, each reporter's newest report in the last [SPOT_NOW_WINDOW] counts, and each group's lead is the tag the most of them name, the
 * newest naming it breaking a tie. For the water temperature, each reporter's newest report with one in the last [SPOT_DAYS_WINDOW] counts,
 * giving the median; for hazards, each reporter's newest report in that window, giving every hazard named, most reporters first, ties in
 * [SiteCondition.all]'s order. With nothing in either window, the newest older report's time and tags.
 */
internal fun summarizeSpot(reports: List<SpotReportFacts>, now: Long): SpotSummary {
    val newestFirst = reports.sortedWith(compareByDescending<SpotReportFacts> { it.indexedAt }.thenByDescending { it.uri })
    val days = newestFirst.filter { it.indexedAt >= now - SPOT_DAYS_WINDOW.inWholeMilliseconds }
    val latestInDays = days.distinctBy { it.author }
    val latestNow = latestInDays.filter { it.indexedAt >= now - SPOT_NOW_WINDOW.inWholeMilliseconds }
    val leads = LEAD_GROUPS.mapNotNull { group -> leadOf(group, latestNow) }
    val temps = days.filter { it.waterTemp != null }.distinctBy { it.author }.mapNotNull { it.waterTemp }
    val hazards =
        SiteConditionGroup.HAZARDS.tags
            .map { tag -> SpotHazard(tag, latestInDays.count { tag in it.tags }) }
            .filter { it.reporters > 0 }
            .sortedWith(compareByDescending<SpotHazard> { it.reporters }.thenBy { SiteCondition.all.indexOf(it.tag) })
    val last = if (days.isEmpty()) newestFirst.firstOrNull { it.tags.isNotEmpty() || it.waterTemp != null } else null
    return SpotSummary(
        leads = leads,
        waterTemp = median(temps),
        waterTempCount = temps.size,
        hazards = hazards,
        reporters = latestInDays.size,
        latestAt = days.firstOrNull()?.indexedAt,
        latestNote = days.firstOrNull { !it.note.isNullOrBlank() }?.uri,
        lastReportAt = last?.indexedAt,
        lastReportTags = last?.tags.orEmpty(),
    )
}

/** [group]'s lead among [latest] (newest first, one per reporter), or null when none names it. */
private fun leadOf(group: SiteConditionGroup, latest: List<SpotReportFacts>): SpotLead? {
    val counts = group.tags.associateWith { tag -> latest.count { tag in it.tags } }.filterValues { it > 0 }
    val lead =
        counts.keys.maxWithOrNull(compareBy<String> { counts.getValue(it) }.thenBy { tag -> -latest.indexOfFirst { tag in it.tags } })
            ?: return null
    return SpotLead(group, lead, counts.getValue(lead))
}

/** The median of [values], halfway between the middle two rounded down; null for none. */
private fun median(values: List<Int>): Int? {
    if (values.isEmpty()) return null
    val sorted = values.sorted()
    val mid = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[mid] else Math.floorDiv(sorted[mid - 1] + sorted[mid], 2)
}
