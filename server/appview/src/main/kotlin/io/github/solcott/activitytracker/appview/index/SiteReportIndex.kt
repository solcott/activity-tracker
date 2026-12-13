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
import io.github.solcott.activitytracker.lexicon.app.ActivityMedia
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.SiteConditionGroup
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteReportRecord
import io.github.solcott.activitytracker.lexicon.app.WATER_TEMPS
import io.github.solcott.activitytracker.lexicon.app.clampText
import io.github.solcott.activitytracker.lexicon.app.isWater
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.ResultRow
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

// Indexing of `feed.siteReport` (sites/crags, sites/water-spots), from repos only: the trail report's rules with a crag or spot visit in
// place of an effort.

/** How long after an activity starts its athlete may report on the surf or swim spot it visited (sites/water-spots). */
internal val SPOT_REPORT_WINDOW = 24.hours

/** How long after an activity starts its athlete may report on the site of [kind] it visited: a crag's 30 days, a spot's 24 hours. */
internal fun reportWindowOf(kind: String): Duration = if (SiteKind.isWater(kind)) SPOT_REPORT_WINDOW else TRAIL_REPORT_RIDE_WINDOW

/** The site kinds people report on: crags and water spots. */
internal val REPORTED_KINDS = listOf(SiteKind.CRAG, SiteKind.SURF, SiteKind.SWIM)

/** [tags]' known crag condition tags, in [SiteCondition.all]'s order. */
internal fun SiteCondition.known(tags: Collection<String>): List<String> = all.filter { it in tags }

/**
 * A crag or spot report from [author]'s repo. Only the tags the site's kind keeps count ([SiteConditionGroup.keep]), and a water
 * temperature only on a spot and within its range. A new one is stored only when it names an indexed active crag or spot, holds a kept tag,
 * a water temperature or a photo, [author] has a visit there from an activity that started within the kind's window of [now]
 * ([reportWindowOf]), and they have fewer than [TRAIL_REPORTS_PER_DAY] accepted on it today; anything else is dropped for good. A rewrite
 * keeps its first indexing time and isn't checked again, one left with nothing kept deletes it, and one naming another site is ignored.
 */
@Suppress("ReturnCount") // Each reason a report is dropped.
internal fun JdbcTransaction.upsertSiteReport(json: JsonObject, author: Did, uri: AtUri, cid: String, now: Long) {
    val record = AtJson.decodeFromJsonElement(SiteReportRecord.serializer(), json)
    val photos = boundedPhotos(record.images.orEmpty().take(SiteReportRecord.MAX_IMAGES)).orEmpty()
    val stored =
        SiteReports.select(SiteReports.indexedAt, SiteReports.dayUtc, SiteReports.siteUri)
            .where { SiteReports.uri eq uri.value }
            .firstOrNull()
    val site = movedSiteUri(record.site.uri.value).take(MAX_URI_LENGTH)
    if (stored != null && stored[SiteReports.siteUri] != site) return
    val kind = Sites.select(Sites.kind).where { Sites.uri eq site }.firstOrNull()?.get(Sites.kind) ?: return
    val tags = SiteConditionGroup.keep(kind, record.conditions.orEmpty().take(SiteReportRecord.MAX_CONDITIONS))
    val waterTemp = record.waterTemp?.takeIf { SiteKind.isWater(kind) && it in SiteReportRecord.WATER_TEMPS }
    if (tags.isEmpty() && waterTemp == null && photos.isEmpty()) {
        if (stored != null) deleteSiteReports(listOf(uri.value))
        return
    }
    if (stored == null && !mayReportSite(site, author.value, now)) return
    val note = record.note?.trim()?.let { ActivityRecord.clampText(it, SiteReportRecord.MAX_NOTE_GRAPHEMES) }?.ifEmpty { null }
    writeSiteReport(KeptSiteReport(uri.value, cid, author.value, site, KeptReportContent(note, tags, waterTemp, photos)), stored, now)
}

/** What the indexer keeps of an accepted site report: where it is from and what it says. */
private class KeptSiteReport(val uri: String, val cid: String, val author: String, val site: String, val content: KeptReportContent)

/** What an accepted site report says: its note, condition tags, water temperature and photos. */
private class KeptReportContent(val note: String?, val tags: List<String>, val waterTemp: Int?, val photos: List<ActivityMedia.Image>)

/** Writes [report] with its tags and photos, keeping a rewrite's first indexing time and day from [stored]. */
private fun JdbcTransaction.writeSiteReport(report: KeptSiteReport, stored: ResultRow?, now: Long) {
    SiteReports.upsert {
        it[SiteReports.uri] = report.uri
        it[SiteReports.cid] = report.cid
        it[authorDid] = report.author
        it[siteUri] = report.site
        it[note] = report.content.note
        it[hasConditions] = report.content.tags.isNotEmpty() || report.content.waterTemp != null
        it[SiteReports.waterTemp] = report.content.waterTemp
        it[indexedAt] = stored?.get(SiteReports.indexedAt) ?: now
        it[dayUtc] = stored?.get(SiteReports.dayUtc) ?: utcDate(now).toString()
    }
    SiteReportTags.deleteWhere { reportUri eq report.uri }
    SiteReportTags.batchInsert(report.content.tags) { tag ->
        this[SiteReportTags.reportUri] = report.uri
        this[SiteReportTags.tag] = tag
    }
    replacePhotos(SiteReportBlobs, report.uri, report.author, report.content.photos)
}

/** Deleted site reports, with their tags and photos. */
internal fun JdbcTransaction.deleteSiteReports(uris: Collection<String>) {
    if (uris.isEmpty()) return
    SiteReportTags.deleteWhere { reportUri inList uris }
    SiteReportBlobs.deleteWhere { reportUri inList uris }
    SiteReports.deleteWhere { SiteReports.uri inList uris }
}

/** [author]'s site reports, for a deleted account. */
internal fun JdbcTransaction.deleteSiteReportsBy(author: Did) =
    deleteSiteReports(SiteReports.select(SiteReports.uri).where { SiteReports.authorDid eq author.value }.map { it[SiteReports.uri] })

/**
 * Whether [did] may report on [site] at [now]: it's an active crag or water spot, they have a visit there, of any visibility, from an
 * activity that started within its kind's window of [now] ([reportWindowOf]), and they have fewer than [TRAIL_REPORTS_PER_DAY] accepted on
 * it that UTC day. The indexer and `getSite`'s `canReport` both ask this.
 */
@Suppress("ReturnCount") // One check per condition a report needs.
internal fun JdbcTransaction.mayReportSite(site: String, did: String, now: Long): Boolean {
    val kind =
        Sites.select(Sites.kind)
            .where { (Sites.uri eq site) and (Sites.kind inList REPORTED_KINDS) and (Sites.status eq SegmentStatus.ACTIVE) }
            .firstOrNull()
            ?.get(Sites.kind) ?: return false
    val since = now - reportWindowOf(kind).inWholeMilliseconds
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
