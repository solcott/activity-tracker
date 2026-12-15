package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.MapCameraRequest
import io.github.solcott.activitytracker.app.MapSegmentLine
import io.github.solcott.activitytracker.app.amenity.AmenitySamples
import io.github.solcott.activitytracker.app.browse.BrowseStart
import io.github.solcott.activitytracker.app.browse.MapBrowseState
import io.github.solcott.activitytracker.app.browse.NameScope
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.contentSamples
import io.github.solcott.activitytracker.app.fixtures.fakePath
import io.github.solcott.activitytracker.app.fixtures.fakeSegment
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentRecord
import io.github.solcott.activitytracker.app.fixtures.pagedSamples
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
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.PagedState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Trails & roads (segments/segment-browse): an area's trails, roads and loose segment groups on a map with a lift, name results, and the
 * states before either.
 */
object SegmentBrowseSamples {
    // Rated as segments/trail-ratings reads them: Ridge Intermediate (IMBA blue), Hogback Easy (SAC hiking), Summit Extreme (expert piste).
    private val ridge = fakeSegment("3kridge", record = fakeSegmentRecord("Ridge Trail")).copy(trail = TrailAttributes(mtbScaleImba = 2))
    private val hogback =
        fakeSegment("3khog", record = fakeSegmentRecord("Hogback Climb", sport = SegmentSportGroup.RUN), distanceMeters = 2_400)
            .copy(trail = TrailAttributes(sacScale = TrailSacScale.HIKING))
    private val summit =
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
    private val pineSt =
        fakePath("pine", name = "Pine St", kind = PathKind.ROAD, lengthMeters = 3_200, sports = listOf(SegmentSportGroup.RIDE))
            .copy(trail = TrailAttributes(mtbScale = 0, surfaces = listOf(TrailSurface(TrailSurfaces.PAVED, percent = 100))))

    private val sprint = fakeSegment("3ksprint", record = fakeSegmentRecord("Pine St sprint"), distanceMeters = 600)

    private fun alone(segment: SegmentView) = SegmentGroupRow.groupOf(listOf(segment))

    /** Ann's in browse is rated black (IMBA 3), Difficult (segments/trail-ratings). */
    private val annsRow =
        BrowseRow.Path(
            annsTrail.copy(trail = TrailAttributes(mtbScaleImba = 3)),
            persistentListOf(SegmentGroupRow.groupOf(annsWhole), SegmentGroupRow.groupOf(annsStretch)),
        )

    /** A short line beside [Fixed.POLYLINE], for the lift. */
    private const val LIFT_LINE = "_p~iF~ps|U_ulLnnqC"

    /** The area's rows, nearest first: two segments on no path, the road Pine St, a third segment, then the trail Ann's. */
    val runs =
        persistentListOf(
            BrowsedRow(BrowseRow.Group(alone(ridge)), 120),
            BrowsedRow(BrowseRow.Group(alone(hogback)), 900),
            BrowsedRow(BrowseRow.Path(pineSt, persistentListOf(alone(sprint))), 1_500),
            BrowsedRow(BrowseRow.Group(alone(summit)), 2_300),
            BrowsedRow(annsRow, 3_100),
        )

    private val area = AreaRuns(runs, lifts = persistentListOf(MapSegmentLine("at://did:plc:importer/lift", LIFT_LINE, lift = true)))

    private fun lines(rows: List<BrowseRow>) = rows.map { MapSegmentLine(it.key.value, Fixed.POLYLINE, rating = it.rating) }

    /** Browsing an area that loaded [content]; nothing typed. */
    private fun browsing(content: ContentState<AreaRuns>) =
        SegmentBrowseState(
            browse =
                MapBrowseState(
                    query = textFieldStateOf(),
                    hasArea = true,
                    start = BrowseStart.Placed,
                    mapLines = (lines(content.data.rows.map { it.row }) + content.data.lifts).toImmutableList(),
                    camera = MapCameraRequest(1, BURLINGTON_LAT, BURLINGTON_LNG),
                    offersRecenter = true,
                ),
            area = content,
            results = PagedStates.end(emptyList(), Unit),
        )

    /** Searching "hog" in this area, with [results]. */
    private fun searching(results: PagedState<BrowseRow, Unit>, scope: NameScope = NameScope.ThisArea) =
        browsing(ContentStates.loaded(area))
            .withBrowse { copy(query = textFieldStateOf("hog"), scope = scope, mapLines = lines(results.items).toImmutableList()) }
            .copy(results = results)

    /**
     * The area's states for the loading kinds a [ContentState] has, and name search's for those only a paged list has (ui/content-loading).
     */
    val all: Map<String, SegmentBrowseState>
        get() =
            contentSamples(AreaRuns(), area, ::browsing) +
                pagedSamples(listOf<BrowseRow>(BrowseRow.Group(alone(hogback)), BrowseRow.Group(alone(ridge))), Unit) { searching(it) }
                    .filterKeys { it in setOf(SampleKind.EMPTY, SampleKind.LOADING_MORE, SampleKind.PAGE_FAILED, SampleKind.END) }

    val loaded: SegmentBrowseState
        get() = all.getValue(SampleKind.LOADED)

    /** A row tapped on the map, marked in the list. */
    val selected: SegmentBrowseState
        get() = loaded.withBrowse { copy(selected = hogback.uri) }

    /** The trail Ann's tapped on the map: its card pinned over the list, its row marked. */
    val selectedTrail: SegmentBrowseState
        get() = loaded.withBrowse { copy(selected = annsTrail.uri) }

    /** A segment group on no path tapped: Ridge Trail's card, with Length, Segments and Away. */
    val selectedGroup: SegmentBrowseState
        get() = loaded.withBrowse { copy(selected = ridge.uri) }

    /** A name result tapped: its card has no Away. */
    val selectedNameResult: SegmentBrowseState
        get() = nameResults.withBrowse { copy(selected = hogback.uri) }

    /** Ride on paved surfaces: both chips say their choice, filled. */
    val rideOnPaved: SegmentBrowseState
        get() = paved.copy(sport = BrowseSport.RIDE)

    /** Zoomed out past where segments are searched. */
    val tooWide: SegmentBrowseState
        get() = browsing(ContentStates.loading(AreaRuns())).withBrowse { copy(tooWide = true, mapLines = persistentListOf()) }

    /** Name results in this area. */
    val nameResults: SegmentBrowseState
        get() = searching(PagedStates.end(listOf(BrowseRow.Group(alone(hogback))), Unit))

    /** Searching "ann" everywhere: the trail Ann's as one row, then a segment on no path. */
    val groupResults: SegmentBrowseState
        get() =
            searching(PagedStates.end(listOf(BrowseRow.Path(annsTrail), BrowseRow.Group(alone(hogback))), Unit), NameScope.Everywhere)
                .withBrowse { copy(query = textFieldStateOf("ann")) }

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

    /** Searching "rush" here: the one-way trail Rush, saying it goes downhill only. */
    val oneWayTrail: SegmentBrowseState
        get() = searching(PagedStates.end(listOf(BrowseRow.Path(rushTrail)), Unit)).withBrowse { copy(query = textFieldStateOf("rush")) }

    /** Only paved trails: the road Pine St alone, the rest of the area hidden by the surface row (segments/segment-browse). */
    val paved: SegmentBrowseState
        get() =
            browsing(ContentStates.loaded(AreaRuns(runs.filter { it.row.key == pineSt.uri }.toImmutableList())))
                .copy(surface = SurfaceClass.PAVED)

    /** A nordic loop on no path, groomed for classic and skate. */
    private val nordicLoop =
        fakeSegment("3knordic", record = fakeSegmentRecord("Lower Loop", sport = SegmentSportGroup.NORDIC), distanceMeters = 5_000)
            .copy(trail = TrailAttributes(pisteGrooming = "classic_skating"))

    /** A sled run on no path, easy and open in winter alone (segments/segment-browse): its row ends "❄ Winter only". */
    private val sledRun =
        fakeSegment("3ksled", record = fakeSegmentRecord("Rodelbahn", sport = SegmentSportGroup.SLED), distanceMeters = 1_400)
            .copy(trail = TrailAttributes(pisteDifficulty = "easy", seasons = listOf(TrailSeason.WINTER)))

    /** Snow, every kind: the resort run Summit, a nordic loop and a sled run, with the Snow type chip beside the Sport chip. */
    val skiAndSnowboard: SegmentBrowseState
        get() =
            browsing(
                    ContentStates.loaded(
                        AreaRuns(
                            persistentListOf(
                                BrowsedRow(BrowseRow.Group(alone(summit)), 400),
                                BrowsedRow(BrowseRow.Group(alone(nordicLoop)), 1_200),
                                BrowsedRow(BrowseRow.Group(alone(sledRun)), 1_900),
                            ),
                        ),
                    ),
                )
                .copy(sport = BrowseSport.SNOW)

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

    /** A valley in winter, every sport: Corridor 7, Beaver Creek Trail and Moose Meadow, the two winter-only rows saying so. */
    val winterValley: SegmentBrowseState
        get() =
            browsing(
                ContentStates.loaded(
                    AreaRuns(
                        persistentListOf(
                            BrowsedRow(BrowseRow.Path(corridor7), 300),
                            BrowsedRow(BrowseRow.Path(beaverCreek), 800),
                            BrowsedRow(BrowseRow.Path(mooseMeadow), 1_600),
                        ),
                    ),
                ),
            )

    /** The same valley under Snowmobile: Corridor 7 and Beaver Creek Trail, whose snowmobile segments it names. */
    val snowmobile: SegmentBrowseState
        get() =
            browsing(
                    ContentStates.loaded(
                        AreaRuns(
                            persistentListOf(
                                BrowsedRow(BrowseRow.Path(corridor7), 300),
                                BrowsedRow(BrowseRow.Path(beaverCreek), 800),
                            ),
                        ),
                    ),
                )
                .copy(sport = BrowseSport.SNOWMOBILE)

    /** Nothing named so in this area: offers to search everywhere. */
    val nothingHere: SegmentBrowseState
        get() = searching(PagedStates.end(emptyList(), Unit))

    /** Nowhere to open: no location and no activity with a map. */
    val nowhere: SegmentBrowseState
        get() = browsing(ContentStates.loading(AreaRuns())).withBrowse { copy(start = BrowseStart.Nowhere, hasArea = false, camera = null) }

    /** Finding where the athlete is. */
    /**
     * The trailhead's car park tapped on the map at street zoom (places/amenities): the card pinned in its amenity form, with its line,
     * source and Directions and no Open, and the area's amenities as discs, none of them in the list or its count.
     */
    val browseAmenityPinned: SegmentBrowseState
        get() = loaded.withBrowse { copy(amenities = AmenitySamples.browse(), selectedAmenity = AmenitySamples.PARKING_ID) }

    val locating: SegmentBrowseState
        get() = nowhere.withBrowse { copy(start = BrowseStart.Locating) }

    /**
     * Westwater Canyon under Paddle (segments/segment-browse): its row reads "Section · 17.1 mi · Class III (IV) · Runnable now · 4
     * segments", its swatch sea glass holding the river glyph, its line carrying the downstream chevrons.
     */
    val sections: SegmentBrowseState
        get() =
            browsing(ContentStates.loaded(AreaRuns(persistentListOf(BrowsedRow(RiverSamples.sectionRow, 400)))))
                .withBrowse {
                    copy(
                        mapLines =
                            persistentListOf(MapSegmentLine(RiverSamples.sectionRow.key.value, RiverSamples.LINE, downstream = true)),
                        camera = MapCameraRequest(1, RiverSamples.WESTWATER_LAT, RiverSamples.WESTWATER_LNG),
                    )
                }
                .copy(sport = BrowseSport.PADDLE)

    /** [sections] with the canyon tapped: its card's line reads as its row does. */
    val sectionSelected: SegmentBrowseState
        get() = sections.withBrowse { copy(selected = RiverSamples.sectionRow.key) }

    /** Zoomed in on the canyon at Skull (segments/segment-browse): a "IV" disc and a portage's, never listed or counted in the heading. */
    val canyonZoomed: SegmentBrowseState
        get() = sections.withBrowse { copy(amenities = AmenitySamples.riverArea(RiverSamples.LINE)) }

    /** [canyonZoomed] with Skull tapped: its card pinned with its class and name, no Directions and no Open. */
    val canyonRapidPinned: SegmentBrowseState
        get() = canyonZoomed.withBrowse { copy(selectedAmenity = AmenitySamples.SKULL_ID) }

    /** Every shared sample and the browse states beyond content loading, for the native page's previews and snapshots. */
    val variants: Map<String, SegmentBrowseState>
        get() =
            all +
                mapOf(
                    "selected" to selected,
                    "selectedTrail" to selectedTrail,
                    "selectedGroup" to selectedGroup,
                    "selectedNameResult" to selectedNameResult,
                    "rideOnPaved" to rideOnPaved,
                    "tooWide" to tooWide,
                    "nameResults" to nameResults,
                    "groupResults" to groupResults,
                    "oneWayTrail" to oneWayTrail,
                    "paved" to paved,
                    "skiAndSnowboard" to skiAndSnowboard,
                    "winterValley" to winterValley,
                    "snowmobile" to snowmobile,
                    "nothingHere" to nothingHere,
                    "nowhere" to nowhere,
                    "locating" to locating,
                    BROWSE_AMENITY_PINNED to browseAmenityPinned,
                    SECTIONS to sections,
                    SECTION_SELECTED to sectionSelected,
                    CANYON_ZOOMED to canyonZoomed,
                    CANYON_RAPID_PINNED to canyonRapidPinned,
                )

    const val BROWSE_AMENITY_PINNED = "browseAmenityPinned"
    const val SECTIONS = "sections"
    const val SECTION_SELECTED = "sectionSelected"
    const val CANYON_ZOOMED = "canyonZoomed"
    const val CANYON_RAPID_PINNED = "canyonRapidPinned"
}

private fun SegmentBrowseState.withBrowse(change: MapBrowseState.() -> MapBrowseState) = copy(browse = browse.change())

/** Burlington, Vermont: where the samples' map is centred. */
private const val BURLINGTON_LAT = 44.4759
private const val BURLINGTON_LNG = -73.2121
