package io.github.solcott.activitytracker.data.segments

import io.github.solcott.activitytracker.lexicon.app.SiteConditionGroup
import io.github.solcott.activitytracker.lexicon.app.SiteReportView
import io.github.solcott.activitytracker.lexicon.app.SpotConditionLead
import io.github.solcott.activitytracker.lexicon.app.SpotConditionTag
import io.github.solcott.activitytracker.lexicon.app.SpotConditions
import kotlin.time.Instant

/**
 * [served] spot conditions with [changes] laid over them at [now] (sites/water-spots): a report posted within [POSTED_GRACE] that is newer
 * than the AppView's newest counted one adds the athlete as a reporter (once), leads each group it answers that had no lead or names the
 * lead again (one more reporter), adds its hazards, gives the water temperature when none was served, and puts its note and photos first. A
 * deleted report's note leaves; the rest catches up with the AppView.
 */
internal fun applySpotReportChanges(served: SpotConditions?, changes: SiteReportChanges, now: Instant): SpotConditions? {
    val pending = changes.posted.filter { now - it.indexedAt < POSTED_GRACE && (served?.latestAt?.let { at -> at < it.indexedAt } ?: true) }
    if (served == null && pending.isEmpty()) return null
    var shown = served ?: SpotConditions(groups = emptyList(), hazards = emptyList(), reporters = 0, photoCount = 0)
    var counted = false
    for (report in pending.sortedBy { it.indexedAt }) {
        shown = shown.withReport(report, counted)
        if (report.conditions.isNotEmpty() || report.waterTemp != null) counted = true
    }
    return shown.copy(latestNote = shown.latestNote?.takeUnless { it.uri.value in changes.deleted })
}

/** [tag] named by one more report: listed from 1 reporter when new, else [add] more. */
private fun MutableList<SpotConditionTag>.addHazard(tag: String, add: Int) {
    val at = indexOfFirst { it.value == tag }
    if (at < 0) this += SpotConditionTag(tag, reporters = 1) else this[at] = this[at].copy(reporters = this[at].reporters + add)
}

/** [group]'s lead with one more report of [tag]: listed from 1 reporter when the group has none, [add] more when it leads with [tag]. */
private fun MutableList<SpotConditionLead>.addLead(group: SiteConditionGroup, tag: String, add: Int) {
    val at = indexOfFirst { it.group == group.token }
    when {
        at < 0 -> this += SpotConditionLead(group = group.token, value = tag, reporters = 1)
        this[at].value == tag -> this[at] = this[at].copy(reporters = this[at].reporters + add)
    }
}

/** These conditions with [report] laid over them, its answers counted once for its athlete unless [counted]. */
private fun SpotConditions.withReport(report: SiteReportView, counted: Boolean): SpotConditions {
    val photos = report.images
    val shown =
        copy(
            latestNote = if (report.note != null) report else latestNote,
            photoCount = photoCount + photos.size,
            photos = (photos + this.photos.orEmpty()).take(PHOTOS_SHOWN),
        )
    if (report.conditions.isEmpty() && report.waterTemp == null) return shown
    val add = if (counted) 0 else 1
    val groups = shown.groups.toMutableList()
    val hazards = shown.hazards.toMutableList()
    for (tag in report.conditions) {
        val group = SiteConditionGroup.of(tag) ?: continue
        if (group == SiteConditionGroup.HAZARDS) hazards.addHazard(tag, add) else if (group.singleChoice) groups.addLead(group, tag, add)
    }
    return shown.copy(
        groups = groups.sortedBy { lead -> SiteConditionGroup.entries.indexOfFirst { it.token == lead.group } },
        hazards = hazards,
        reporters = shown.reporters + add,
        waterTemp = shown.waterTemp ?: report.waterTemp,
        waterTempCount = shown.waterTempCount ?: report.waterTemp?.let { 1 },
        latestAt = report.indexedAt,
        lastReportAt = null,
        lastReportTags = null,
    )
}
