package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.SiteReportBlobs
import io.github.solcott.activitytracker.appview.db.SiteReportTags
import io.github.solcott.activitytracker.appview.db.SiteReports
import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.utcDate
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteReportRecord
import io.github.solcott.activitytracker.lexicon.app.clampText
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert

// Indexing of `feed.siteReport` (sites/crags), from repos only: the trail report's rules with a crag visit in place of an effort.

/** [tags]' known crag condition tags, in [SiteCondition.all]'s order. */
internal fun SiteCondition.known(tags: Collection<String>): List<String> = all.filter { it in tags }

/**
 * A crag report from [author]'s repo. A new one is stored only when it names an indexed active crag, holds a known tag or a photo, [author]
 * has a visit there from an activity that started within [TRAIL_REPORT_RIDE_WINDOW] of [now], and they have fewer than
 * [TRAIL_REPORTS_PER_DAY] accepted on it today; anything else is dropped for good. A rewrite keeps its first indexing time and isn't
 * checked again, one left with neither tags nor photos deletes it, and one naming another site is ignored.
 */
@Suppress("ReturnCount") // Each reason a report is dropped.
internal fun JdbcTransaction.upsertSiteReport(json: JsonObject, author: Did, uri: AtUri, cid: String, now: Long) {
    val record = AtJson.decodeFromJsonElement(SiteReportRecord.serializer(), json)
    val tags = SiteCondition.known(record.conditions.orEmpty().take(SiteReportRecord.MAX_CONDITIONS))
    val photos = boundedPhotos(record.images.orEmpty().take(SiteReportRecord.MAX_IMAGES)).orEmpty()
    val stored =
        SiteReports.select(SiteReports.indexedAt, SiteReports.dayUtc, SiteReports.siteUri)
            .where { SiteReports.uri eq uri.value }
            .firstOrNull()
    val site = movedSiteUri(record.site.uri.value).take(MAX_URI_LENGTH)
    if (stored != null && stored[SiteReports.siteUri] != site) return
    if (tags.isEmpty() && photos.isEmpty()) {
        if (stored != null) deleteSiteReports(listOf(uri.value))
        return
    }
    if (stored == null && !mayReportSite(site, author.value, now)) return
    SiteReports.upsert {
        it[SiteReports.uri] = uri.value
        it[SiteReports.cid] = cid
        it[authorDid] = author.value
        it[siteUri] = site
        it[note] =
            record.note?.trim()?.let { note -> ActivityRecord.clampText(note, SiteReportRecord.MAX_NOTE_GRAPHEMES) }?.ifEmpty { null }
        it[hasConditions] = tags.isNotEmpty()
        it[indexedAt] = stored?.get(SiteReports.indexedAt) ?: now
        it[dayUtc] = stored?.get(SiteReports.dayUtc) ?: utcDate(now).toString()
    }
    SiteReportTags.deleteWhere { reportUri eq uri.value }
    SiteReportTags.batchInsert(tags) { tag ->
        this[SiteReportTags.reportUri] = uri.value
        this[SiteReportTags.tag] = tag
    }
    replacePhotos(SiteReportBlobs, uri.value, author.value, photos)
}

/** Deleted crag reports, with their tags and photos. */
internal fun JdbcTransaction.deleteSiteReports(uris: Collection<String>) {
    if (uris.isEmpty()) return
    SiteReportTags.deleteWhere { reportUri inList uris }
    SiteReportBlobs.deleteWhere { reportUri inList uris }
    SiteReports.deleteWhere { SiteReports.uri inList uris }
}

/** [author]'s crag reports, for a deleted account. */
internal fun JdbcTransaction.deleteSiteReportsBy(author: Did) =
    deleteSiteReports(SiteReports.select(SiteReports.uri).where { SiteReports.authorDid eq author.value }.map { it[SiteReports.uri] })

/**
 * Whether [did] may report on [site] at [now]: it's an active crag, they have a visit there, of any visibility, from an activity that
 * started within [TRAIL_REPORT_RIDE_WINDOW] of [now], and they have fewer than [TRAIL_REPORTS_PER_DAY] accepted on it that UTC day. The
 * indexer and `getSite`'s `canReport` both ask this.
 */
@Suppress("ReturnCount") // One check per condition a report needs.
internal fun JdbcTransaction.mayReportSite(site: String, did: String, now: Long): Boolean {
    val activeCrag =
        !Sites.select(Sites.uri)
            .where { (Sites.uri eq site) and (Sites.kind eq SiteKind.CRAG) and (Sites.status eq SegmentStatus.ACTIVE) }
            .empty()
    if (!activeCrag) return false
    val since = now - TRAIL_REPORT_RIDE_WINDOW.inWholeMilliseconds
    val visited =
        !SiteVisits.join(Activities, JoinType.INNER, SiteVisits.activityUri, Activities.uri)
            .select(SiteVisits.siteUri)
            .where { (SiteVisits.siteUri eq site) and (SiteVisits.authorDid eq did) and (Activities.startedAt greaterEq since) }
            .limit(1)
            .empty()
    if (!visited) return false
    val today =
        SiteReports.selectAll()
            .where { (SiteReports.authorDid eq did) and (SiteReports.siteUri eq site) and (SiteReports.dayUtc eq utcDate(now).toString()) }
            .count()
    return today < TRAIL_REPORTS_PER_DAY
}
