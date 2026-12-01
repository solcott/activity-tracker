package io.github.solcott.activitytracker.appview.admin

import io.github.solcott.activitytracker.appview.segments.DetailCorrections
import io.github.solcott.activitytracker.lexicon.app.DatasetAgreement
import io.github.solcott.activitytracker.lexicon.app.DatasetQuality
import io.ktor.http.encodeURLParameter
import java.util.Locale
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.html.FlowContent
import kotlinx.html.TR
import kotlinx.html.a
import kotlinx.html.h2
import kotlinx.html.h3
import kotlinx.html.li
import kotlinx.html.p
import kotlinx.html.span
import kotlinx.html.td
import kotlinx.html.tr
import kotlinx.html.ul

// The Segments page's Datasets view (admin/segment-tools, segments/trail-data-quality): each dataset's quality, from aggregates only.

/** Every dataset with a score or in a region's latest report: the scored ones first in their order, then the rest by name. */
internal fun datasetsOf(scores: List<DatasetScore>, reports: List<RegionQuality>): List<String> =
    (scores.map { it.dataset } + reports.flatMap { r -> r.report.datasets.map { it.dataset } }.sorted()).distinct()

/** The scorecard: per dataset its fit and corrections, then each region's latest import report. */
internal fun FlowContent.datasetScorecard(scores: List<DatasetScore>, reports: List<RegionQuality>, path: String, now: Instant) {
    val computed = scores.maxOfOrNull { it.computedAt }
    p("muted") {
        +"Fit to riders' tracks: the median, over lines with enough riders, of how far riders' tracks run from each line. It measures "
        +"agreement with riders' GPS, not survey accuracy. Corrections: the share of segments serving a detail from the importer whose "
        +"value riders have since replaced. "
        if (computed == null) +"Not computed yet."
        else {
            +"Computed "
            at(instantOfMs(computed), now)
            +"."
        }
    }
    val datasets = datasetsOf(scores, reports)
    if (datasets.isEmpty()) {
        p { +"No dataset has imported lines or a quality report yet." }
        return
    }
    val byDataset = scores.associateBy { it.dataset }
    dataTable(listOf("Dataset", "Fit to riders' tracks", "Corrected by riders, of segments with the importer's value", "Lines")) {
        for (dataset in datasets) {
            val score = byDataset[dataset]
            tr {
                td("mono") { +dataset }
                fitCell(score)
                correctionsCell(score)
                td {
                    if (score != null && score.fittedLines > 0) {
                        a(href = "/admin/$path/datasets/worst?dataset=${dataset.encodeURLParameter()}") { +"Worst-fitting segments" }
                    }
                }
            }
        }
    }
    h2 { +"Import reports" }
    if (reports.isEmpty()) {
        p { +"No region's run has sent a quality report yet." }
        return
    }
    for (region in reports) regionReport(region, now)
}

private fun TR.fitCell(score: DatasetScore?) {
    td {
        val fit = score?.fitM
        if (score == null || fit == null) {
            badge("No fit yet", null)
            score?.let { span("sub") { +"${it.unfittedLines} lines, none with enough riders" } }
        } else {
            span("fit") { +"$fit m" }
            span("sub") { +"${score.fittedLines} fitted · ${score.unfittedLines} not yet" }
        }
    }
}

private fun TR.correctionsCell(score: DatasetScore?) {
    td {
        val counted = score?.corrections.orEmpty().filter { it.imported > 0 }
        if (counted.isEmpty()) {
            span("muted") { +"No imported details" }
            return@td
        }
        ul("measures") {
            for (c in
                counted.sortedWith(compareByDescending<DetailCorrections> { it.corrected * 1.0 / it.imported }.thenBy { it.detail })) {
                li {
                    +"${c.detail} "
                    span("fit") { +percent(c.corrected.toLong(), c.imported.toLong()) }
                    span("muted") { +" of ${c.imported}" }
                }
            }
        }
    }
}

/** One region's latest report: each dataset's completeness, freshness and suspect lines, then where datasets agree. */
private fun FlowContent.regionReport(region: RegionQuality, now: Instant) {
    h3 { +region.region }
    p("muted") {
        +"Run ${region.revision}, finished "
        at(instantOfMs(region.finishedAt), now)
        +"."
    }
    dataTable(
        listOf("Dataset", "Features", "Completeness", "Last edited", "Sparse", "Spikes", "Missed junctions"),
        numeric = setOf("Features", "Sparse", "Spikes", "Missed junctions"),
    ) {
        for (d in region.report.datasets) {
            tr {
                td("mono") { +d.dataset }
                num(d.features)
                completenessCell(d)
                freshnessCell(d, now)
                num(d.sparseLines)
                num(d.spikes)
                num(d.missedJunctions)
            }
        }
    }
    val agreement = region.report.agreement.orEmpty().filter { it.sharedMeters > 0 }
    if (agreement.isNotEmpty()) {
        p("muted") { +"Where two datasets' lines share tread and both give a detail: how long that is, and how much of it they agree on." }
        dataTable(listOf("Dataset", "With", "Detail", "Shared", "Agree"), numeric = setOf("Shared", "Agree")) {
            for (a in
                agreement.sortedWith(compareBy<DatasetAgreement>({ it.dataset }, { it.other }).thenByDescending { it.sharedMeters })) {
                tr {
                    td("mono") { +a.dataset }
                    td("mono") { +a.other }
                    td { +a.detail }
                    num(kilometres(a.sharedMeters))
                    td("num") { badge(percent(a.agreedMeters, a.sharedMeters), agreementStatus(a.agreedMeters, a.sharedMeters)) }
                }
            }
        }
    }
}

private fun TR.completenessCell(d: DatasetQuality) {
    td {
        val counts = d.completeness.orEmpty()
        if (counts.isEmpty() || d.features == 0) {
            span("muted") { +"No details" }
            return@td
        }
        ul("measures") {
            for (c in counts) {
                li {
                    +"${c.detail} "
                    span(if (c.given * 2 < d.features) "fit muted" else "fit") { +percent(c.given.toLong(), d.features.toLong()) }
                }
            }
        }
    }
}

private fun TR.freshnessCell(d: DatasetQuality, now: Instant) {
    td("time") {
        val (edited, how) = d.lastEdited?.let { it to "layer" } ?: d.medianEdited?.let { it to "median feature" } ?: (null to null)
        if (edited == null) {
            badge("Unknown", null)
            return@td
        }
        val date = edited.toString().take(DATE_LENGTH)
        if (now - edited > STALE_AFTER) badge(date, TileStatus.Warn) else +date
        span("sub") { +how.orEmpty() }
    }
}

/** How a share of agreeing metres reads: [AGREE_OK] or more is fine, under [AGREE_WARN] is bad. */
internal fun agreementStatus(agreed: Long, shared: Long): TileStatus =
    when {
        shared == 0L -> TileStatus.Warn
        agreed * PERCENT >= AGREE_OK * shared -> TileStatus.Ok
        agreed * PERCENT >= AGREE_WARN * shared -> TileStatus.Warn
        else -> TileStatus.Bad
    }

internal fun percent(part: Long, whole: Long): String = if (whole == 0L) "—" else "${(part * PERCENT + whole / 2) / whole}%"

private fun kilometres(meters: Long): String = String.format(Locale.ROOT, "%.1f km", meters / METERS_PER_KM)

/** A dataset's worst-fitting published segments, each linking to its segment page. */
internal fun FlowContent.worstFitted(dataset: String, page: FittedSegments, path: String) {
    p("muted") { +"Published segments served signed out, with a fit, worst first. Staged candidates aren't listed." }
    if (page.rows.isEmpty()) {
        p { +"No published $dataset segment has a fit yet." }
        return
    }
    dataTable(listOf("Segment", "Name", "Status", "Fit"), numeric = setOf("Fit")) {
        for (row in page.rows) {
            tr {
                td { a(href = "/admin/$path/segment?uri=${row.uri.encodeURLParameter()}") { +row.uri } }
                td { +row.name }
                td { +row.status }
                num("${row.fitM} m")
            }
        }
    }
    page.cursor?.let { cursor ->
        p {
            a(href = "/admin/$path/datasets/worst?dataset=${dataset.encodeURLParameter()}&after=${cursor.encodeURLParameter()}") {
                +"Next 50"
            }
        }
    }
}

private const val PERCENT = 100L
private const val AGREE_OK = 90L
private const val AGREE_WARN = 70L
private const val METERS_PER_KM = 1000.0
private const val DATE_LENGTH = 10

/** A source last edited longer ago than this is flagged: trails' rules change with the seasons. */
private val STALE_AFTER = (2 * 365).days
