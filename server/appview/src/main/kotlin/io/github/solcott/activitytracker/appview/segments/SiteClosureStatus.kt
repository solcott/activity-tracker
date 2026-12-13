package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.SiteClosureDatasets
import io.github.solcott.activitytracker.appview.db.SiteClosureFeatures
import io.github.solcott.activitytracker.lexicon.app.OfficialStatus
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.traildatasets.ClosureSeason
import io.github.solcott.activitytracker.traildatasets.OfficialState
import io.github.solcott.activitytracker.traildatasets.SiteClosures
import kotlin.math.roundToInt
import kotlin.time.Instant
import kotlin.time.toKotlinInstant
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * The official status the closure layers give a site of [kind] centred at [centre] at [now] (sites/crags, sites/water-spots): closed while
 * a closed feature of a fresh dataset holds its centre (a live layer's feature reading closed, or a seasonal layer's in its season, with
 * its end as `until`), the one with the earliest start leading; else under an advisory while a water spot's layer reads advisory, likewise;
 * open while only open features of live layers hold it; none otherwise, and none from a dataset unread for [STALE_INTERVALS] of its
 * intervals. Callers pass only the importer's sites: an athlete's takes no such status. With [orgs], the status names the organization its
 * dataset's mapping names, while [orgs] gives a view of it.
 */
internal fun JdbcTransaction.closureStatusOf(
    kind: String,
    centre: GeoPoint,
    now: Instant,
    orgs: ((Collection<String>) -> Map<String, OrganizationView>)? = null,
): OfficialStatus? {
    val lat = (centre.lat * E7).roundToInt()
    val lng = (centre.lng * E7).roundToInt()
    val nowMs = now.toEpochMilliseconds()
    val holding =
        SiteClosureFeatures.join(SiteClosureDatasets, JoinType.INNER, SiteClosureFeatures.datasetId, SiteClosureDatasets.id)
            .selectAll()
            .where {
                (SiteClosureDatasets.kind eq kind) and
                    (SiteClosureFeatures.minLatE7 lessEq lat) and
                    (SiteClosureFeatures.maxLatE7 greaterEq lat) and
                    (SiteClosureFeatures.minLngE7 lessEq lng) and
                    (SiteClosureFeatures.maxLngE7 greaterEq lng)
            }
            .filter { row ->
                val read = row[SiteClosureDatasets.lastSuccessAt]
                read != null &&
                    nowMs - read <= STALE_INTERVALS * row[SiteClosureDatasets.intervalMs] &&
                    ClosureShape.decode(row[SiteClosureFeatures.geometry])?.holds(centre, SiteClosures.POINT_RADIUS_M) == true
            }
    val statuses = holding.mapNotNull { row -> statusOf(row, nowMs)?.let { row to it } }
    val closed = statuses.filter { it.second.state == OfficialTrailState.CLOSED }
    val advisory = statuses.filter { it.second.state == OfficialTrailState.ADVISORY }
    // An unknown start was before the first poll, so it leads.
    val (row, status) =
        closed.minByOrNull { it.second.since?.toEpochMilliseconds() ?: Long.MIN_VALUE }
            ?: advisory.minByOrNull { it.second.since?.toEpochMilliseconds() ?: Long.MIN_VALUE }
            ?: statuses.maxByOrNull { it.second.since?.toEpochMilliseconds() ?: Long.MIN_VALUE }
            ?: return null
    val org = row[SiteClosureDatasets.orgDid]?.let { did -> orgs?.invoke(listOf(did))?.get(did) }
    return if (org != null) status.copy(org = org) else status
}

/** What one holding feature says at [nowMs]: closed through its season, or its live layer's state; null out of season or unknown. */
@Suppress("ReturnCount") // Out of season, and a state that is neither open nor closed, say nothing.
private fun statusOf(row: ResultRow, nowMs: Long): OfficialStatus? {
    val from = row[SiteClosureDatasets.seasonFrom]
    val to = row[SiteClosureDatasets.seasonTo]
    val zone = row[SiteClosureDatasets.timeZone]
    val checkedAt = Instant.fromEpochMilliseconds(checkNotNull(row[SiteClosureDatasets.lastSuccessAt]))
    val source = row[SiteClosureDatasets.setBy]
    val reason = row[SiteClosureDatasets.reason]
    if (from != null && to != null && zone != null) {
        val season = ClosureSeason(from, to, zone).around(java.time.Instant.ofEpochMilli(nowMs)) ?: return null
        return OfficialStatus(
            state = OfficialTrailState.CLOSED,
            checkedAt = checkedAt,
            source = source,
            since = season.from.toKotlinInstant(),
            reason = reason,
            until = season.until.toKotlinInstant(),
        )
    }
    val state =
        when (row[SiteClosureFeatures.featureState]) {
            OfficialState.CLOSED -> OfficialTrailState.CLOSED
            OfficialState.OPEN -> OfficialTrailState.OPEN
            OfficialState.ADVISORY -> OfficialTrailState.ADVISORY
            else -> return null
        }
    return OfficialStatus(
        state = state,
        checkedAt = checkedAt,
        source = source,
        since = row[SiteClosureFeatures.since]?.let(Instant::fromEpochMilliseconds),
        reason = reason.takeIf { state != OfficialTrailState.OPEN },
    )
}

private const val E7 = 1e7
