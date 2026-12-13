package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.SiteReportBlobs
import io.github.solcott.activitytracker.appview.db.SiteReportTags
import io.github.solcott.activitytracker.appview.db.SiteReports
import io.github.solcott.activitytracker.appview.index.TRAIL_REPORT_CURRENT_WINDOW
import io.github.solcott.activitytracker.appview.index.known
import io.github.solcott.activitytracker.appview.segments.ConditionTags
import io.github.solcott.activitytracker.appview.segments.ReportFacts
import io.github.solcott.activitytracker.appview.segments.SPOT_DAYS_WINDOW
import io.github.solcott.activitytracker.appview.segments.SpotReportFacts
import io.github.solcott.activitytracker.appview.segments.summarizeConditions
import io.github.solcott.activitytracker.appview.segments.summarizeSpot
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.CragConditionTag
import io.github.solcott.activitytracker.lexicon.app.CragConditions
import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.SiteReportView
import io.github.solcott.activitytracker.lexicon.app.SpotConditionLead
import io.github.solcott.activitytracker.lexicon.app.SpotConditionTag
import io.github.solcott.activitytracker.lexicon.app.SpotConditions
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

// Crag reports' views (sites/crags): a crag's conditions and its reports list. Reports are public, so what a viewer sees depends only on
// blocks, mutes and labels, as for trail reports.

/** Crag reports [viewer] may see anywhere, summaries included: as `reportsShownTo` for trail reports. */
internal fun siteReportsShownTo(viewer: Did?): Op<Boolean> = recordShownTo(viewer, SiteReports.authorDid, SiteReports.uri, SiteReports.cid)

/** Crag reports a list or photo strip shows [viewer]: [siteReportsShownTo], less the authors they mute. */
internal fun siteReportsListedTo(viewer: Did?): Op<Boolean> =
    recordListedTo(viewer, SiteReports.authorDid, SiteReports.uri, SiteReports.cid)

/**
 * [site]'s conditions as [viewer] sees them at [now]: each climber's newest tagged report in the last 14 days, as trail conditions are
 * summarised, with the 4 newest photos; null with no report the viewer may see.
 */
internal fun JdbcTransaction.cragConditionsOf(
    site: String,
    viewer: Did?,
    now: Long,
    avatars: AvatarUrls,
    media: MediaUrls,
): CragConditions? {
    val rows = SiteReports.selectAll().where { (SiteReports.siteUri eq site) and siteReportsShownTo(viewer) }.toList()
    if (rows.isEmpty()) return null
    val tags = siteTagsOf(rows.map { it[SiteReports.uri] })
    val muted = mutedAmong(viewer, rows.map { it[SiteReports.authorDid] })
    val summary =
        summarizeConditions(
            rows.map {
                val uri = it[SiteReports.uri]
                ReportFacts(uri, it[SiteReports.authorDid], it[SiteReports.indexedAt], tags[uri].orEmpty(), it[SiteReports.note])
            },
            now,
            muted,
            ConditionTags.CRAG,
        )
    val note = summary.latestNote?.let { uri -> siteReportViews(rows.filter { it[SiteReports.uri] == uri }, now, avatars, media).single() }
    // Current reports' photos, as the summary counts current reports.
    val photos =
        photoRows(
            (SiteReports.siteUri eq site) and
                siteReportsListedTo(viewer) and
                (SiteReports.indexedAt greaterEq now - TRAIL_REPORT_CURRENT_WINDOW.inWholeMilliseconds),
        )
    return CragConditions(
        climbers = summary.riders,
        tags = summary.tags.map { CragConditionTag(it.value, climbers = it.riders) },
        photoCount = photos.count().toInt(),
        lead = summary.lead,
        leadClimbers = summary.leadRiders,
        latestAt = summary.latestAt?.let(Instant::fromEpochMilliseconds),
        latestNote = note,
        lastReportAt = summary.lastReportAt?.let(Instant::fromEpochMilliseconds),
        lastReportTags = summary.lastReportTags.takeIf { it.isNotEmpty() },
        photos =
            photos
                .orderBy(
                    SiteReports.indexedAt to SortOrder.DESC,
                    SiteReports.uri to SortOrder.DESC,
                    SiteReportBlobs.sortIndex to SortOrder.ASC,
                )
                .limit(CragConditions.MAX_PHOTOS)
                .map { siteImageOf(it, media) }
                .takeIf { it.isNotEmpty() },
    )
}

/**
 * [site]'s conditions as [viewer] sees them at [now] (sites/water-spots): the reports the viewer may see, less the authors they mute,
 * summarised by [summarizeSpot], with the 4 newest photos of the last 3 days' reports; null with no report the viewer may see.
 */
internal fun JdbcTransaction.spotConditionsOf(
    site: String,
    viewer: Did?,
    now: Long,
    avatars: AvatarUrls,
    media: MediaUrls,
): SpotConditions? {
    val rows = SiteReports.selectAll().where { (SiteReports.siteUri eq site) and siteReportsListedTo(viewer) }.toList()
    if (rows.isEmpty()) return null
    val tags = siteTagsOf(rows.map { it[SiteReports.uri] })
    val summary =
        summarizeSpot(
            rows.map {
                val uri = it[SiteReports.uri]
                SpotReportFacts(
                    uri,
                    it[SiteReports.authorDid],
                    it[SiteReports.indexedAt],
                    tags[uri].orEmpty(),
                    it[SiteReports.waterTemp],
                    it[SiteReports.note],
                )
            },
            now,
        )
    val note = summary.latestNote?.let { uri -> siteReportViews(rows.filter { it[SiteReports.uri] == uri }, now, avatars, media).single() }
    val photos =
        photoRows(
            (SiteReports.siteUri eq site) and
                siteReportsListedTo(viewer) and
                (SiteReports.indexedAt greaterEq now - SPOT_DAYS_WINDOW.inWholeMilliseconds),
        )
    return SpotConditions(
        groups = summary.leads.map { SpotConditionLead(group = it.group.token, value = it.value, reporters = it.reporters) },
        hazards = summary.hazards.map { (tag, reporters) -> SpotConditionTag(tag, reporters = reporters) },
        reporters = summary.reporters,
        photoCount = photos.count().toInt(),
        waterTemp = summary.waterTemp,
        waterTempCount = summary.waterTempCount.takeIf { it > 0 },
        latestAt = summary.latestAt?.let(Instant::fromEpochMilliseconds),
        latestNote = note,
        lastReportAt = summary.lastReportAt?.let(Instant::fromEpochMilliseconds),
        lastReportTags = summary.lastReportTags.takeIf { it.isNotEmpty() },
        photos =
            photos
                .orderBy(
                    SiteReports.indexedAt to SortOrder.DESC,
                    SiteReports.uri to SortOrder.DESC,
                    SiteReportBlobs.sortIndex to SortOrder.ASC,
                )
                .limit(SpotConditions.MAX_PHOTOS)
                .map { siteImageOf(it, media) }
                .takeIf { it.isNotEmpty() },
    )
}

private fun photoRows(where: Op<Boolean>) =
    SiteReportBlobs.join(SiteReports, JoinType.INNER, SiteReportBlobs.reportUri, SiteReports.uri).selectAll().where { where }

/** Each site report's known tags, in [SiteCondition.all]'s order. */
private fun JdbcTransaction.siteTagsOf(reports: Collection<String>): Map<String, List<String>> {
    if (reports.isEmpty()) return emptyMap()
    return SiteReportTags.selectAll()
        .where { SiteReportTags.reportUri inList reports }
        .groupBy({ it[SiteReportTags.reportUri] }, { it[SiteReportTags.tag] })
        .mapValues { (_, tags) -> SiteCondition.known(tags) }
}

/** The views of crag report [rows] at [now], in their order: author, tags, note, photos, labels and whether they're current. */
internal fun JdbcTransaction.siteReportViews(
    rows: List<ResultRow>,
    now: Long,
    avatars: AvatarUrls,
    media: MediaUrls,
): List<SiteReportView> {
    if (rows.isEmpty()) return emptyList()
    val uris = rows.map { it[SiteReports.uri] }
    val tags = siteTagsOf(uris)
    val images =
        SiteReportBlobs.selectAll()
            .where { SiteReportBlobs.reportUri inList uris }
            .orderBy(SiteReportBlobs.sortIndex)
            .groupBy({ it[SiteReportBlobs.reportUri] }, { siteImageOf(it, media) })
    val labels = labelViews(rows.associate { it[SiteReports.uri] to it[SiteReports.cid] })
    val profiles = basicProfiles(rows.map { it[SiteReports.authorDid] }, avatars)
    val since = now - TRAIL_REPORT_CURRENT_WINDOW.inWholeMilliseconds
    return rows.map {
        val uri = it[SiteReports.uri]
        val author = it[SiteReports.authorDid]
        SiteReportView(
            uri = AtUri(uri),
            cid = Cid(it[SiteReports.cid]),
            site = AtUri(it[SiteReports.siteUri]),
            author = profiles[author] ?: unknownProfile(author),
            conditions = tags[uri].orEmpty(),
            images = images[uri].orEmpty(),
            indexedAt = Instant.fromEpochMilliseconds(it[SiteReports.indexedAt]),
            current = it[SiteReports.indexedAt] >= since,
            note = it[SiteReports.note],
            waterTemp = it.getOrNull(SiteReports.waterTemp),
            labels = labels[uri],
        )
    }
}

/** A page of a site's reports: its [rows] and the [cursor] after them. */
internal class SiteReportPage(val rows: List<ResultRow>, val cursor: String?)

/** A page of [site]'s reports [viewer] is listed, newest first, keyed on (indexed_at, uri), and the cursor after it. */
internal fun JdbcTransaction.siteReportPage(site: String, viewer: Did?, limit: Int, cursor: String?): SiteReportPage {
    val rows =
        SiteReports.selectAll()
            .where {
                (SiteReports.siteUri eq site) and
                    siteReportsListedTo(viewer) and
                    keysetBefore(SiteReports.indexedAt, SiteReports.uri, cursor)
            }
            .orderBy(SiteReports.indexedAt to SortOrder.DESC, SiteReports.uri to SortOrder.DESC)
            .limit(limit)
            .toList()
    return SiteReportPage(rows, nextCursor(rows, limit) { cursorOf(it[SiteReports.indexedAt], it[SiteReports.uri]) })
}

/** Whether [cid] is a photo of one of [did]'s crag reports that's served to everyone, so the media redirect may send it. */
internal fun JdbcTransaction.isServedSiteReportPhoto(did: String, cid: String): Boolean =
    !SiteReportBlobs.join(SiteReports, JoinType.INNER, SiteReportBlobs.reportUri, SiteReports.uri)
        .select(SiteReportBlobs.reportUri)
        .where {
            (SiteReportBlobs.authorDid eq did) and
                (SiteReportBlobs.cid eq cid) and
                servedToAll(SiteReports.authorDid, SiteReports.uri, SiteReports.cid)
        }
        .limit(1)
        .empty()

private fun siteImageOf(row: ResultRow, media: MediaUrls): ActivityMediaView.Image = photoImageOf(row, SiteReportBlobs, media::url)
