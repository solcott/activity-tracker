package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.RouteTicks
import io.github.solcott.activitytracker.appview.db.Routes
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Shared setup for the route and tick tests (climbing/route-records, climbing/route-ticks): crags, routes and climbs with ticks. */
open class RouteTestBase : SiteTestBase() {
    protected fun cragUri(rkey: String, did: String = importer) = "at://$did/${Nsid.FEED_SITE}/$rkey"

    protected fun routeUri(rkey: String, did: String = importer) = "at://$did/${Nsid.FEED_ROUTE}/$rkey"

    protected val leftFlank = cragUri("3lf")

    /** A crag [rkey] by the importer at [north] m, graded in [system]. */
    protected fun crag(rkey: String, name: String, north: Double = 0.0, system: String = "yds", styles: String = """["sport","trad"]""") {
        val climbing = """"climbing":{"styles":$styles,"routes":64,"gradeSystem":"$system","area":"Red River Gorge"},"""
        val json = siteJson(0.0, north, 75, name, source = "osm").replaceFirst("{", """{"kind":"${SiteKind.CRAG}",$climbing""")
        commit(importer, Nsid.FEED_SITE, rkey, json)
    }

    /** [did]'s route [rkey] at [crag], from OSM when the importer's. */
    @Suppress("LongParameterList") // One named default per part of a route a test varies.
    protected fun route(
        rkey: String,
        name: String,
        grade: String? = "5.11c",
        system: String? = "yds",
        crag: String = leftFlank,
        did: String = importer,
        style: String = "sport",
        extra: String = "",
    ) =
        commit(
            did,
            Nsid.FEED_ROUTE,
            rkey,
            """{"crag":{"uri":"$crag","cid":"bafycrag"},"name":"$name","style":"$style",""" +
                (grade?.let { """"grade":"$it",""" }.orEmpty()) +
                (system?.let { """"gradeSystem":"$it",""" }.orEmpty()) +
                extra +
                """"source":"${if (did == importer) "osm" else "athlete"}","license":"CC0-1.0","createdAt":"2026-10-01T00:00:00Z"}""",
        )

    /** A tick of [route] as [result], felt [felt]. */
    protected fun tick(route: String, result: String = "redpoint", felt: String? = null, note: String? = null) =
        """{"route":{"uri":"$route","cid":"bafyroute"},"result":"$result"""" +
            (felt?.let { ""","feltGrade":"$it"""" }.orEmpty()) +
            (note?.let { ""","note":"$it"""" }.orEmpty()) +
            "}"

    /** [did]'s climb [rkey] at [tier] with [ticks] on its record (none when empty), of [subSport]. */
    @Suppress("LongParameterList") // One named default per part of a climb a test varies.
    protected fun climb(
        rkey: String,
        vararg ticks: String,
        did: String = alice,
        tier: String = Visibility.PUBLIC,
        subSport: String? = null,
        startedAt: String = "2026-10-05T08:00:00Z",
    ) =
        activity(
            rkey,
            tier,
            sport = "climb",
            subSport = subSport,
            did = did,
            extra = if (ticks.isEmpty()) "" else """"ticks":[${ticks.joinToString(",")}],""",
            startedAt = startedAt,
        )

    /** [did]'s details record for climb [rkey] at [tier], holding [ticks]. */
    protected fun tickDetails(rkey: String, tier: String, vararg ticks: String, did: String = alice) =
        put(
            did,
            Nsid.FEED_ACTIVITY_DETAILS,
            rkey,
            """{"activity":"${activityUri(rkey, did)}","ticks":[${ticks.joinToString(",")}],"createdAt":"2026-10-05T08:00:00Z"}""",
            tier,
        )

    /** [did] hides from leaderboards (`actor.segmentPrefs`). */
    protected fun hideFromBoards(did: String) =
        spaceWrite(
            self(did),
            Nsid.ACTOR_SEGMENT_PREFS,
            "self",
            """{"matching":true,"hideFromLeaderboards":true,"updatedAt":"2026-10-15T12:00:00Z"}""",
        )

    protected fun routeStatus(uri: String): String? = runBlocking {
        db.tx { Routes.selectAll().where { Routes.uri eq uri }.firstOrNull()?.get(Routes.status) }
    }

    protected fun routeDuplicateOf(uri: String): String? = runBlocking {
        db.tx { Routes.selectAll().where { Routes.uri eq uri }.firstOrNull()?.get(Routes.duplicateOf) }
    }

    protected fun gradeIndex(uri: String): Int? = runBlocking {
        db.tx { Routes.selectAll().where { Routes.uri eq uri }.firstOrNull()?.get(Routes.gradeIndex) }
    }

    protected data class TickRowSeen(val activity: String, val listedIn: String, val visibility: String, val route: String)

    protected fun tickRows(): List<TickRowSeen> = runBlocking {
        db.tx {
            RouteTicks.selectAll()
                .orderBy(
                    RouteTicks.activityUri to SortOrder.ASC,
                    RouteTicks.listedIn to SortOrder.ASC,
                    RouteTicks.tickIndex to SortOrder.ASC,
                )
                .map {
                    TickRowSeen(it[RouteTicks.activityUri], it[RouteTicks.listedIn], it[RouteTicks.visibility], it[RouteTicks.routeUri])
                }
        }
    }

    /** Runs the status pass now, or [days] ahead. */
    protected fun statusPass(days: Int = 0) = runBlocking {
        matcherAt(ahead = days.days, segmentImporter = Did(importer)).updateStatuses()
    }
}
