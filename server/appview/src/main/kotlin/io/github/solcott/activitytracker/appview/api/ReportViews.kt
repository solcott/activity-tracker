package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.PhotoBlobTable
import io.github.solcott.activitytracker.appview.db.ReportTables
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.LabelView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.selectAll

// What trail report views and site report views read alike, over their [ReportTables]. Nothing here decides who sees a report: each kind
// filters its own rows for the viewer first, by its own block, mute and visibility rules.

/** Each of [reports]' tags that [known] keeps, in its order; a report with none is absent. */
internal fun JdbcTransaction.reportTagsOf(
    tables: ReportTables,
    reports: Collection<String>,
    known: (Collection<String>) -> List<String>,
): Map<String, List<String>> =
    reports
        .inChunks { chunk ->
            tables.tags.selectAll().where { tables.tags.reportUri inList chunk }.map { it[tables.tags.reportUri] to it[tables.tags.tag] }
        }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, tags) -> known(tags) }

/** Each of [reports]' photos in [table], in order, linked through [media]. */
private fun JdbcTransaction.reportImagesOf(
    table: PhotoBlobTable,
    reports: Collection<String>,
    media: MediaUrls,
): Map<String, List<ActivityMediaView.Image>> =
    reports
        .inChunks { chunk -> table.selectAll().where { table.recordUri inList chunk }.orderBy(table.sortIndex).toList() }
        .groupBy({ it[table.recordUri] }, { photoImageOf(it, table, media::url) })

/** What a list of report views shows with its rows, each by report URI but [profiles], by author DID. */
internal class ReportParts(
    val tags: Map<String, List<String>>,
    val images: Map<String, List<ActivityMediaView.Image>>,
    val labels: Map<String, List<LabelView>>,
    val profiles: Map<String, ProfileViewBasic>,
    val mentions: Map<String, List<RichTextFacet>>,
)

/** The [ReportParts] of report [rows] of [tables]' kind, already filtered for [viewer], their notes read through [note]. */
@Suppress("LongParameterList") // The rows, their kind, who reads them and what their links come from.
internal fun JdbcTransaction.reportPartsOf(
    tables: ReportTables,
    rows: List<ResultRow>,
    note: TextColumns,
    viewer: Did?,
    avatars: AvatarUrls,
    media: MediaUrls,
    known: (Collection<String>) -> List<String>,
): ReportParts {
    val uris = rows.map { it[tables.uri] }
    return ReportParts(
        tags = reportTagsOf(tables, uris, known),
        images = reportImagesOf(tables.blobs, uris, media),
        labels = labelViews(rows.associate { it[tables.uri] to it[tables.cid] }),
        profiles = basicProfiles(rows.map { it[tables.authorDid] }, avatars),
        mentions = servedMentions(rows, note, viewer),
    )
}
