package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.RiverGaugeReadings
import io.github.solcott.activitytracker.appview.db.RiverGauges
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.segments.GaugePoller
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.RiverTrend
import io.github.solcott.activitytracker.lexicon.app.RiverView
import io.github.solcott.activitytracker.lexicon.app.clampText
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.abs
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.selectAll

// A river path's gauge and flow as its view serves them (segments/whitewater-sections): public USGS data, the same for every viewer.

/** How far back a trend compares the latest reading. */
private val TREND_WINDOW = 6.hours

/** How much the latest reading must differ from the one [TREND_WINDOW] before it to be rising or falling. */
private const val TREND_CHANGE = 0.10

/**
 * Each of [rows] (of [Paths]) that is a `river`, by path URI: with a gauge, the gauge, its name, the range, and the latest reading of the
 * last [GaugePoller.RETENTION] before [now] with its trend; without one, an empty view, so every river has one. With [rapids] (`getPath`)
 * also the rapid amenities along it. Read in one query a table for the whole page, only from the AppView's own tables: nothing here ever
 * asks USGS.
 */
internal fun JdbcTransaction.riverViewsOf(rows: List<ResultRow>, now: Instant, rapids: Boolean = false): Map<String, RiverView> {
    val rivers = rows.filter { it[Paths.kind] == PathKind.RIVER }
    if (rivers.isEmpty()) return emptyMap()
    val sites = rivers.mapNotNull { it[Paths.riverUsgsSite] }.distinct()
    val names =
        sites
            .inChunks { chunk ->
                RiverGauges.selectAll().where { RiverGauges.usgsSite inList chunk }.map { it[RiverGauges.usgsSite] to it[RiverGauges.name] }
            }
            .toMap()
    val since = (now - GaugePoller.RETENTION).toEpochMilliseconds()
    val readings =
        sites
            .inChunks { chunk ->
                RiverGaugeReadings.selectAll()
                    .where { (RiverGaugeReadings.usgsSite inList chunk) and (RiverGaugeReadings.observedAt greaterEq since) }
                    .map { Triple(it[RiverGaugeReadings.usgsSite], it[RiverGaugeReadings.observedAt], it[RiverGaugeReadings.flowLps]) }
            }
            .groupBy({ it.first }, { Reading(it.second, it.third) })
    return rivers.associate { row ->
        val site = row[Paths.riverUsgsSite]
        val held = site?.let { readings[it] }.orEmpty()
        val latest = held.maxByOrNull { it.at }
        row[Paths.uri] to
            RiverView(
                usgsSite = site,
                gaugeName = site?.let { names[it] }?.let { ActivityRecord.clampText(it, RiverView.MAX_GAUGE_NAME_GRAPHEMES) },
                runnableFromLps = site?.let { row[Paths.riverRunnableFromLps] }?.toIntOrNull(),
                runnableToLps = site?.let { row[Paths.riverRunnableToLps] }?.toIntOrNull(),
                flowLps = latest?.lps?.toIntOrNull(),
                observedAt = latest?.let { Instant.fromEpochMilliseconds(it.at) },
                trend = trendOf(held),
                rapidCount =
                    if (rapids) {
                        val pieces = row[Paths.lines].split('\n').mapNotNull(SegmentGeometry::decodePolyline).filter { it.size >= 2 }
                        amenitiesAlong(pieces, paddle = true).count { it.kind == AmenityKind.RAPID }
                    } else null,
            )
    }
}

/**
 * The trend of [readings]' latest against the reading nearest [TREND_WINDOW] before it: rising or falling when it differs by at least
 * [TREND_CHANGE], else steady; null with fewer than two readings in that window.
 */
internal fun trendOf(readings: List<Reading>): String? {
    val latest = readings.maxByOrNull { it.at } ?: return null
    val start = latest.at - TREND_WINDOW.inWholeMilliseconds
    val before = readings.filter { it.at < latest.at }.minByOrNull { abs(it.at - start) }
    return when {
        before == null || readings.count { it.at >= start } < 2 -> null
        latest.lps >= before.lps * (1 + TREND_CHANGE) -> RiverTrend.RISING
        latest.lps <= before.lps * (1 - TREND_CHANGE) -> RiverTrend.FALLING
        else -> RiverTrend.STEADY
    }
}

/** A gauge reading: when it was observed (epoch milliseconds) and its flow in litres per second. */
internal data class Reading(val at: Long, val lps: Long)

private fun Long.toIntOrNull(): Int? = takeIf { it in 0..Int.MAX_VALUE }?.toInt()
