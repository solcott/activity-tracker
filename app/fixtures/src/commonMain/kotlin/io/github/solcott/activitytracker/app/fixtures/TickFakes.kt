package io.github.solcott.activitytracker.app.fixtures

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.GradeScale
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.Pyramid
import io.github.solcott.activitytracker.lexicon.app.PyramidGrade
import io.github.solcott.activitytracker.lexicon.app.PyramidKind
import io.github.solcott.activitytracker.lexicon.app.PyramidRoute
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.TickSummary
import io.github.solcott.activitytracker.lexicon.app.TickView
import io.github.solcott.activitytracker.lexicon.app.isSend
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef

/** Left Flank as a route names its crag (climbing/route-records). */
fun fakeTickCrag(): SiteViewBasic =
    fakeCrag().let { SiteViewBasic(it.uri, kind = it.kind, name = it.record.name, status = it.status, climbing = it.record.climbing) }

/** A route at Left Flank as a tick or a pyramid names it, imported from OpenStreetMap, its rkey made from its name ([fakeRouteUri]). */
fun fakeTickedRoute(
    name: String,
    grade: String?,
    style: String = ClimbingStyle.SPORT,
    system: String? = GradeSystem.YDS,
    length: Int? = 20,
): RouteViewBasic =
    RouteViewBasic(
        uri = fakeRouteUri("3kroute" + name.lowercase().filter { it.isLetterOrDigit() }),
        crag = fakeTickCrag(),
        name = name,
        style = style,
        grade = grade,
        gradeSystem = system?.takeIf { grade != null },
        length = length,
    )

/** The URI of the importer's route [rkey]. */
fun fakeRouteUri(rkey: String): AtUri = Fixed.uri(Did("did:plc:importer"), Nsid.FEED_ROUTE, rkey)

/** A tick of [route] as `getActivity` serves it: a send its athlete's first go at the route unless [go] says otherwise. */
@Suppress("LongParameterList") // Each sample sets only what it shows.
fun fakeTickView(
    route: RouteViewBasic,
    result: String,
    firstSend: Boolean = TickResult.isSend(result),
    felt: String? = null,
    note: String? = null,
    go: Int? = 1.takeIf { TickResult.isSend(result) },
): TickView =
    TickView(
        tick = Tick(StrongRef(route.uri, Cid("bafyroute${route.uri.rkey}")), result = result, feltGrade = felt, note = note),
        route = route,
        firstSend = firstSend,
        go = go,
    )

/**
 * Alice's day at Left Flank (climbing/route-ticks), in the order climbed: Bathtub Mary (onsight, a repeat of a route she'd sent before, so
 * not new), Breakfast Burrito (flash) and Return of Chris Snyder (redpoint on her 2nd go, felt 5.11b, "Clipped the chains at last"): 3
 * routes, hardest send 5.11c, 2 new.
 */
fun fakeAliceTicks(): List<TickView> =
    listOf(
        fakeTickView(fakeTickedRoute("Bathtub Mary", "5.10a", length = 18), TickResult.ONSIGHT, firstSend = false),
        fakeTickView(fakeTickedRoute("Breakfast Burrito", "5.10d"), TickResult.FLASH),
        fakeTickView(
            fakeTickedRoute("Return of Chris Snyder", "5.11c", length = 25),
            TickResult.REDPOINT,
            felt = "5.11b",
            note = "Clipped the chains at last",
            go = 2,
        ),
    )

/** What a feed card is served of [ticks]: the count, sends, first sends and the hardest send. */
fun fakeTickSummary(ticks: List<TickView> = fakeAliceTicks()): TickSummary {
    val sends = ticks.filter { TickResult.isSend(it.tick.result) }
    val hardest = sends.maxByOrNull { GradeScale.index(it.route.gradeSystem, it.route.grade) ?: -1 }?.route
    return TickSummary(
        count = ticks.size,
        sends = sends.size,
        firstSends = ticks.count { it.firstSend },
        hardestGrade = hardest?.grade,
        hardestSystem = hardest?.gradeSystem,
    )
}

/**
 * A pyramid of [kind] in [system] from [counts] (grade to routes first sent, hardest first), each route a sport route or boulder problem at
 * Left Flank sent on one of alice's climbs.
 */
fun fakePyramid(kind: String, system: String, counts: Map<String, Int>): Pyramid {
    val boulder = kind == PyramidKind.BOULDERS
    val grades =
        counts.entries.mapIndexed { i, (grade, count) ->
            PyramidGrade(
                grade = grade,
                index = GradeScale.index(system, grade) ?: (counts.size - i),
                routes =
                    List(count) { n ->
                        val route =
                            fakeTickedRoute(
                                    if (n == 0) PYRAMID_NAMES[i % PYRAMID_NAMES.size]
                                    else "${PYRAMID_NAMES[i % PYRAMID_NAMES.size]} ${n + 1}",
                                    grade,
                                    style = if (boulder) ClimbingStyle.BOULDER else ClimbingStyle.SPORT,
                                    system = system,
                                    length = if (boulder) null else 20,
                                )
                                .copy(uri = fakeRouteUri("3kpyr$system$i$n".filter { it.isLetterOrDigit() }.lowercase()))
                        PyramidRoute(
                            route = route,
                            result = if (n % 2 == 0) TickResult.REDPOINT else TickResult.FLASH,
                            startedOn = "2026-0${(n % 9) + 1}-1${i % 9}",
                            activity = Fixed.uri(Fixed.ALICE, Nsid.FEED_ACTIVITY, "3kclimb$i$n"),
                        )
                    },
            )
        }
    return Pyramid(
        kind = kind,
        gradeSystem = system,
        sends = counts.values.sum(),
        grades = grades,
        hardest = counts.keys.firstOrNull(),
    )
}

/** Alice's routes over the last 12 months: 5.12a (1) at the top down to 5.10c (11), 42 sends, five of them at 5.11c. */
@Suppress("MagicNumber") // Counts of made-up sends.
fun fakeRoutePyramid(): Pyramid =
    fakePyramid(
        PyramidKind.ROUTES,
        GradeSystem.YDS,
        mapOf("5.12a" to 1, "5.11d" to 2, "5.11c" to 5, "5.11b" to 6, "5.11a" to 8, "5.10d" to 9, "5.10c" to 11),
    )

/** Alice's boulder problems over the last 12 months on the V-scale: V5 (1), V4 (1), V3 (3). */
@Suppress("MagicNumber") // Counts of made-up sends.
fun fakeBoulderPyramid(): Pyramid = fakePyramid(PyramidKind.BOULDERS, GradeSystem.V_SCALE, mapOf("V5" to 1, "V4" to 1, "V3" to 3))

/** A trip to Fontainebleau: two boulder problems graded on the Font scale, fewer sends than her V-scale ones. */
fun fakeFontPyramid(): Pyramid = fakePyramid(PyramidKind.BOULDERS, GradeSystem.FONT, mapOf("6C" to 1, "6B" to 1))

/** Alice's pyramids, most sends first, as `getPyramid` serves them: 47 sends in all. */
fun fakePyramids(): List<Pyramid> = listOf(fakeRoutePyramid(), fakeBoulderPyramid())

private val PYRAMID_NAMES =
    listOf("Kaleidoscope", "Tissue Tiger", "Return of Chris Snyder", "Mercy the Huff", "Rebel Yell", "Breakfast Burrito", "Bathtub Mary")
