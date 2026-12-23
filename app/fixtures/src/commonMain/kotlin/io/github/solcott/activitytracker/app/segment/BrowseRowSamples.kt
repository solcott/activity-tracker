package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.fakePath
import io.github.solcott.activitytracker.app.fixtures.fakeSegment
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentRecord
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.PathOneWay
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailSacScale
import io.github.solcott.activitytracker.lexicon.app.TrailSeason
import io.github.solcott.activitytracker.lexicon.app.TrailSurface
import io.github.solcott.activitytracker.lexicon.app.TrailSurfaces
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Trails, roads and loose segment groups as Explore lists them (segments/segment-browse) and a Trail page opens: rated, one-way, winter and
 * paved ones.
 */
object BrowseRowSamples {
    // Rated as segments/trail-ratings reads them: Ridge Intermediate (IMBA blue), Hogback Easy (SAC hiking), Summit Extreme (expert piste).
    val ridge = fakeSegment("3kridge", record = fakeSegmentRecord("Ridge Trail")).copy(trail = TrailAttributes(mtbScaleImba = 2))
    val hogback =
        fakeSegment("3khog", record = fakeSegmentRecord("Hogback Climb", sport = SegmentSportGroup.RUN), distanceMeters = 2_400)
            .copy(trail = TrailAttributes(sacScale = TrailSacScale.HIKING))
    val summit =
        fakeSegment("3ksummit", record = fakeSegmentRecord("Summit Run", sport = SegmentSportGroup.ALPINE), distanceMeters = 1_800)
            .copy(trail = TrailAttributes(pisteDifficulty = "expert"))

    /** [Fixed.POLYLINE] the other way. */
    private val back = SegmentGeometry.encodePolyline(SegmentGeometry.decodePolyline(Fixed.POLYLINE).orEmpty().reversed())

    /** Ann's whole line (segments/segment-groups): ride, run and hike segments each way, a segment group of six. */
    val annsWhole =
        listOf(SegmentSportGroup.RIDE, SegmentSportGroup.RUN, SegmentSportGroup.HIKE)
            .flatMap { sport ->
                listOf("uphill" to Fixed.POLYLINE, "downhill" to back).map { (way, line) ->
                    fakeSegment(
                        "3kann$sport$way",
                        record = fakeSegmentRecord("Ann's ($way)", sport = sport, line = line),
                        distanceMeters = 8_690,
                    )
                }
            }
            .let { members -> members.map { it.copy(group = members.first().uri) } }
            .toImmutableList()

    /** Ann's as a trail (segments/segment-paths): its whole line as one segment group, and a stretch as another. */
    val annsTrail =
        fakePath(
            "anns",
            name = "Ann's",
            lengthMeters = 8_690,
            sports = listOf(SegmentSportGroup.RIDE, SegmentSportGroup.RUN, SegmentSportGroup.HIKE),
            groupCount = 2,
        )

    /** A stretch of Ann's: ride and run, one way. */
    val annsStretch =
        listOf(SegmentSportGroup.RIDE, SegmentSportGroup.RUN)
            .map { sport ->
                fakeSegment(
                    "3kannstretch$sport",
                    record = fakeSegmentRecord("Ann's: Lupine Hiking → Potato Hill", sport = sport),
                    distanceMeters = 2_100,
                )
            }
            .let { members -> members.map { it.copy(group = members.first().uri) } }
            .toImmutableList()

    /**
     * Clarks' ride line (segments/segment-direction): one-way for bikes, clearly climbing from its start (199 m up over 2022 m), as the
     * segment importer publishes it from `oneway:bicycle`.
     */
    val clarksRide =
        fakeSegment(
                "3kclarksride",
                record = fakeSegmentRecord("Clarks", sport = SegmentSportGroup.RIDE),
                distanceMeters = 2_022,
            )
            .copy(oneWay = true, elevationGain = 199, elevationLoss = 0)

    /**
     * Clarks' run and hike segments each way along the ride's line, a segment group of four, two-way on foot and named after the route
     * relation that covers its ways (segments/trail-candidates).
     */
    val clarksFoot =
        listOf(SegmentSportGroup.RUN, SegmentSportGroup.HIKE)
            .flatMap { sport ->
                listOf("uphill" to Fixed.POLYLINE, "downhill" to back).map { (way, line) ->
                    fakeSegment(
                        "3kclarks$sport$way",
                        record = fakeSegmentRecord("Clarks ($way)", sport = sport, line = line),
                        distanceMeters = 2_022,
                    )
                }
            }
            .let { members -> members.map { it.copy(group = members.first().uri) } }
            .toImmutableList()

    /** Pine St, a road with an athlete's segment on it. */
    val pineSt =
        fakePath("pine", name = "Pine St", kind = PathKind.ROAD, lengthMeters = 3_200, sports = listOf(SegmentSportGroup.RIDE))
            .copy(trail = TrailAttributes(mtbScale = 0, surfaces = listOf(TrailSurface(TrailSurfaces.PAVED, percent = 100))))

    private val sprint = fakeSegment("3ksprint", record = fakeSegmentRecord("Pine St sprint"), distanceMeters = 600)

    /** [segment] as the only one of its row. */
    fun alone(segment: SegmentView) = SegmentGroupRow.groupOf(listOf(segment))

    /** Pine St's row, with the athlete's sprint on it. */
    val pineRow = BrowseRow.Path(pineSt, persistentListOf(alone(sprint)))

    /** Ann's in browse is rated black (IMBA 3), Difficult (segments/trail-ratings). */
    val annsRow =
        BrowseRow.Path(
            annsTrail.copy(trail = TrailAttributes(mtbScaleImba = 3)),
            persistentListOf(SegmentGroupRow.groupOf(annsWhole), SegmentGroupRow.groupOf(annsStretch)),
        )

    /**
     * Rush, a trail ridden downhill only (segments/segment-browse): its row reads "Trail · 4.70 mi · Ride · Downhill only · 21 segments".
     */
    val rushTrail =
        fakePath(
            "rush",
            name = "Rush Trail",
            lengthMeters = 7_564,
            groupCount = 21,
            oneWays = listOf(PathOneWay(SegmentSportGroup.RIDE, direction = "downhill")),
        )

    /** A nordic loop on no path, groomed for classic and skate. */
    val nordicLoop =
        fakeSegment("3knordic", record = fakeSegmentRecord("Lower Loop", sport = SegmentSportGroup.NORDIC), distanceMeters = 5_000)
            .copy(trail = TrailAttributes(pisteGrooming = "classic_skating"))

    /** A sled run on no path, easy and open in winter alone (segments/segment-browse): its row ends "❄ Winter only". */
    val sledRun =
        fakeSegment("3ksled", record = fakeSegmentRecord("Rodelbahn", sport = SegmentSportGroup.SLED), distanceMeters = 1_400)
            .copy(trail = TrailAttributes(pisteDifficulty = "easy", seasons = listOf(TrailSeason.WINTER)))

    /** Corridor 7, a snowmobile trail open in winter alone (segments/segment-browse): its row ends "Snowmobile · ❄ Winter only". */
    val corridor7 =
        fakePath("corridor7", name = "Corridor 7", lengthMeters = 18_400, sports = listOf(SegmentSportGroup.SNOWMOBILE))
            .copy(trail = TrailAttributes(seasons = listOf(TrailSeason.WINTER)))

    /** Beaver Creek Trail, a summer trail with snowmobile segments too: its row names Snowmobile and doesn't say Winter only. */
    val beaverCreek =
        fakePath(
            "beaver",
            name = "Beaver Creek Trail",
            lengthMeters = 6_200,
            groupCount = 3,
            sports = listOf(SegmentSportGroup.RIDE, SegmentSportGroup.HIKE, SegmentSportGroup.SNOWMOBILE),
        )

    /** Moose Meadow, a snowshoe-only loop: a hike trail marked as a snowshoe route, open in winter alone. */
    val mooseMeadow =
        fakePath("moose", name = "Moose Meadow", lengthMeters = 3_100, sports = listOf(SegmentSportGroup.HIKE))
            .copy(trail = TrailAttributes(snowshoe = true, seasons = listOf(TrailSeason.WINTER)))
}
