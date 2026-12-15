package io.github.solcott.activitytracker.appview.db

import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Table

/** A public report's known condition tags ([TrailReportTags], [SiteReportTags]), one row per report and tag. */
open class ReportTagTable(name: String) : Table(name) {
    val reportUri = varchar("report_uri", 512)
    val tag = varchar("tag", 32)
    override val primaryKey = PrimaryKey(reportUri, tag)
}

/**
 * One kind of public report's tables (trail reports, segments/trail-reports; site reports, sites/crags and sites/water-spots), for what
 * indexing and serving them share: the reports in [reports], keyed by [uri], with their [cid] and [authorDid], their tags and their photos.
 */
class ReportTables(
    val reports: Table,
    val uri: Column<String>,
    val cid: Column<String>,
    val authorDid: Column<String>,
    val tags: ReportTagTable,
    val blobs: PhotoBlobTable,
) {
    companion object {
        /** Trail reports'. */
        val TRAIL =
            ReportTables(TrailReports, TrailReports.uri, TrailReports.cid, TrailReports.authorDid, TrailReportTags, TrailReportBlobs)

        /** Crag and water spot reports'. */
        val SITE = ReportTables(SiteReports, SiteReports.uri, SiteReports.cid, SiteReports.authorDid, SiteReportTags, SiteReportBlobs)
    }
}
