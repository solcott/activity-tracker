package io.github.solcott.activitytracker.app.explore

import io.github.solcott.activitytracker.app.MapCameraRequest
import io.github.solcott.activitytracker.app.MapSegmentLine
import io.github.solcott.activitytracker.app.amenity.AmenitySamples
import io.github.solcott.activitytracker.app.browse.BrowseStart
import io.github.solcott.activitytracker.app.browse.MapBrowseState
import io.github.solcott.activitytracker.app.browse.MapPlaceMark
import io.github.solcott.activitytracker.app.browse.NameScope
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.contentSamples
import io.github.solcott.activitytracker.app.fixtures.fakeCaveSite
import io.github.solcott.activitytracker.app.fixtures.fakeCavernSite
import io.github.solcott.activitytracker.app.fixtures.fakeCrag
import io.github.solcott.activitytracker.app.fixtures.fakeCragClimbing
import io.github.solcott.activitytracker.app.fixtures.fakeCragRecord
import io.github.solcott.activitytracker.app.fixtures.fakeDiveSite
import io.github.solcott.activitytracker.app.fixtures.fakeDiveSiteRecord
import io.github.solcott.activitytracker.app.fixtures.fakeSpot
import io.github.solcott.activitytracker.app.fixtures.fakeSpotRecord
import io.github.solcott.activitytracker.app.fixtures.fakeSummit
import io.github.solcott.activitytracker.app.fixtures.fakeSummitRecord
import io.github.solcott.activitytracker.app.fixtures.fakeVenue
import io.github.solcott.activitytracker.app.fixtures.fakeVenueRecord
import io.github.solcott.activitytracker.app.fixtures.pagedSamples
import io.github.solcott.activitytracker.app.segment.BrowseFilter
import io.github.solcott.activitytracker.app.segment.BrowseRow
import io.github.solcott.activitytracker.app.segment.BrowseRowSamples
import io.github.solcott.activitytracker.app.segment.BrowseSport
import io.github.solcott.activitytracker.app.segment.RiverSamples
import io.github.solcott.activitytracker.app.segment.SurfaceClass
import io.github.solcott.activitytracker.app.segment.mapSegmentLines
import io.github.solcott.activitytracker.app.site.SiteBrowseTexts
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteWater
import io.github.solcott.activitytracker.lexicon.app.WaterBody
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.pointE7
import io.github.solcott.activitytracker.location.siteOutline
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.PagedState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Explore (places/explore): Burlington's trails, roads, wreck, beach, crag, hill and gym on one map with a lift, name results across them,
 * each kind on its own, and the states before any.
 */
object ExploreSamples {
    private fun trail(row: BrowseRow, metersAway: Int? = null) = FoundPlace(ExplorePlace.Trail(row), metersAway)

    private fun site(site: SiteView, metersAway: Int? = null) = FoundPlace(ExplorePlace.Site(site), metersAway)

    private fun line(vararg points: GeoPoint): String = SegmentGeometry.encodePolyline(points.toList())

    private fun BrowseRow.Path.along(line: String) = copy(path = path.copy(lines = listOf(line)))

    /** Ridge Trail, a segment on no trail, along the bluff north of the bay. */
    val ridge: FoundPlace =
        trail(
            BrowseRow.Group(
                BrowseRowSamples.alone(
                    BrowseRowSamples.ridge.let {
                        val bluff =
                            line(
                                GeoPoint(44.4862, -73.2278),
                                GeoPoint(44.4898, -73.2262),
                                GeoPoint(44.4931, -73.2289),
                                GeoPoint(44.4968, -73.2271),
                                GeoPoint(44.5004, -73.2312),
                            )
                        it.copy(record = it.record.copy(line = bluff))
                    },
                ),
            ),
            120,
        )

    private val pine: FoundPlace =
        trail(
            BrowseRowSamples.pineRow.along(line(GeoPoint(44.4752, -73.2139), GeoPoint(44.4640, -73.2143), GeoPoint(44.4527, -73.2151))),
            640,
        )

    /** The trail Ann's, two lines' worth of segments, inland. */
    val anns: FoundPlace =
        trail(
            BrowseRowSamples.annsRow.along(
                line(
                    GeoPoint(44.4812, -73.2005),
                    GeoPoint(44.4848, -73.1942),
                    GeoPoint(44.4835, -73.1866),
                    GeoPoint(44.4884, -73.1804),
                    GeoPoint(44.4941, -73.1829),
                    GeoPoint(44.4957, -73.1911),
                ),
            ),
            3_100,
        )

    /** The wreck in the bay, an imported dive site. */
    val wreck: FoundPlace = site(osmDiveSite("3kbutler", "General Butler", 444_717_000, -732_330_000), 480)

    private val gym: FoundPlace =
        site(fakeVenue(record = fakeVenueRecord("Queen City Climbing").copy(lat = 444_562_000, lng = -732_052_000)), 1_250)

    private val beach: FoundPlace =
        site(
            fakeSpot(
                "3kbeach",
                fakeSpotRecord("North Beach", SiteKind.SWIM, SiteWater(water = WaterBody.LAKE)).copy(lat = 444_915_000, lng = -732_402_000),
                conditions = null,
            ),
            1_700,
        )

    private val crag: FoundPlace =
        site(
            fakeCrag(record = fakeCragRecord("Lone Rock", fakeCragClimbing(area = null)).copy(lat = 444_842_000, lng = -732_466_000)),
            2_200,
        )

    private val hill: FoundPlace =
        site(fakeSummit(record = fakeSummitRecord("Arms Hill", elevation = 142, lat = 445_021_000, lng = -732_112_000)), 2_600)

    /** The area's places, nearest first: every kind among trails and roads. */
    val places = persistentListOf(ridge, wreck, pine, gym, beach, crag, hill, anns)

    private val lift =
        MapSegmentLine(
            "at://did:plc:importer/lift",
            SegmentGeometry.toPrecision5(listOf(GeoPoint(44.4987, -73.2060), GeoPoint(44.5019, -73.2110))),
            lift = true,
        )

    private val area = ExploreArea(places, lifts = persistentListOf(lift))

    private fun List<ExplorePlace>.lines(): List<MapSegmentLine> = flatMap { place ->
        when (place) {
            is ExplorePlace.Trail -> place.row.mapSegmentLines()
            is ExplorePlace.Site ->
                place.site.record.let { listOf(MapSegmentLine(place.key.value, siteOutline(it.lat, it.lng, it.radius), trail = false)) }
        }
    }

    private fun List<ExplorePlace>.marks(): List<MapPlaceMark> =
        filterIsInstance<ExplorePlace.Site>().map {
            MapPlaceMark(it.key.value, pointE7(it.site.record.lat, it.site.record.lng), SiteBrowseTexts.mark(it.site))
        }

    /** Browsing an area that loaded [content]; nothing typed. */
    private fun browsing(content: ContentState<ExploreArea>, kind: ExploreKind? = null, filter: BrowseFilter = BrowseFilter()) =
        ExploreState(
            browse =
                MapBrowseState(
                    query = textFieldStateOf(),
                    hasArea = true,
                    start = BrowseStart.Placed,
                    mapLines = (content.data.places.map { it.place }.lines() + content.data.lifts).toImmutableList(),
                    camera = MapCameraRequest(1, BURLINGTON_LAT, BURLINGTON_LNG),
                    offersRecenter = true,
                    placeMarks = content.data.places.map { it.place }.marks().toImmutableList(),
                ),
            kind = kind,
            filter = filter,
            area = content,
            results = PagedStates.end(emptyList(), Unit),
        )

    private fun listing(vararg found: FoundPlace, kind: ExploreKind? = null, filter: BrowseFilter = BrowseFilter()) =
        browsing(ContentStates.loaded(ExploreArea(persistentListOf(*found))), kind, filter)

    /** Searching [query] in [scope], with [results]. */
    private fun searching(results: PagedState<ExplorePlace, Unit>, query: String = "hog", scope: NameScope = NameScope.ThisArea) =
        browsing(ContentStates.loaded(area))
            .withBrowse {
                copy(
                    query = textFieldStateOf(query),
                    scope = scope,
                    mapLines = results.items.lines().toImmutableList(),
                    placeMarks = results.items.marks().toImmutableList(),
                )
            }
            .copy(results = results)

    private fun ExploreState.choosing(found: FoundPlace) = withBrowse { copy(selected = found.place.key) }.copy(chosen = found)

    private val hogback: ExplorePlace = ExplorePlace.Trail(BrowseRow.Group(BrowseRowSamples.alone(BrowseRowSamples.hogback)))

    /**
     * The area's states for the loading kinds a [ContentState] has, and name search's for those only a paged list has (ui/content-loading).
     */
    val all: Map<String, ExploreState>
        get() =
            contentSamples(ExploreArea(), area) { browsing(it) } +
                pagedSamples(listOf(hogback, ridge.place), Unit) { searching(it) }
                    .filterKeys { it in setOf(SampleKind.EMPTY, SampleKind.LOADING_MORE, SampleKind.PAGE_FAILED, SampleKind.END) }

    val loaded: ExploreState
        get() = all.getValue(SampleKind.LOADED)

    /** The trail Ann's chosen: its card with Length, Segments, Away and Open trail. */
    val selectedTrail: ExploreState
        get() = loaded.choosing(anns)

    /** A segment group on no path chosen: Ridge Trail's card. */
    val selectedGroup: ExploreState
        get() = loaded.choosing(ridge)

    /** The wreck chosen: its mark ringed, its card with Open dive site. */
    val selectedSite: ExploreState
        get() = loaded.choosing(wreck)

    /** Ann's chosen, then the map moved off it: only the wreck is listed, and the card stays. */
    val selectedOffTheMap: ExploreState
        get() = listing(wreck).choosing(anns)

    /** A name result chosen: its card has no Away. */
    val selectedNameResult: ExploreState
        get() = nameResults.choosing(FoundPlace(hogback, null))

    /** An area of more places than are read at once, said over them. */
    val capped: ExploreState
        get() = browsing(ContentStates.loaded(area.copy(capped = true)))

    /** Only trails and roads, with the Sport and Surface chips in the heading. */
    val trails: ExploreState
        get() = listing(ridge, pine, anns, kind = ExploreKind.TRAILS)

    /** Only paved trails and roads: Pine St alone. */
    val paved: ExploreState
        get() = listing(pine, kind = ExploreKind.TRAILS, filter = BrowseFilter(surface = SurfaceClass.PAVED))

    /** Ride on paved surfaces: both chips say their choice, filled. */
    val rideOnPaved: ExploreState
        get() = paved.copy(filter = BrowseFilter(sport = BrowseSport.RIDE, surface = SurfaceClass.PAVED))

    /** Snow, every kind: a resort run, a nordic loop and a sled run, with the Snow type chip beside the Sport chip. */
    val snow: ExploreState
        get() =
            listing(
                trail(BrowseRow.Group(BrowseRowSamples.alone(BrowseRowSamples.summit)), 400),
                trail(BrowseRow.Group(BrowseRowSamples.alone(BrowseRowSamples.nordicLoop)), 1_200),
                trail(BrowseRow.Group(BrowseRowSamples.alone(BrowseRowSamples.sledRun)), 1_900),
                kind = ExploreKind.TRAILS,
                filter = BrowseFilter(sport = BrowseSport.SNOW),
            )

    /** A valley in winter: Corridor 7, Beaver Creek Trail and Moose Meadow, the two winter-only rows saying so. */
    val winterValley: ExploreState
        get() =
            listing(
                trail(BrowseRow.Path(BrowseRowSamples.corridor7), 300),
                trail(BrowseRow.Path(BrowseRowSamples.beaverCreek), 800),
                trail(BrowseRow.Path(BrowseRowSamples.mooseMeadow), 1_600),
                kind = ExploreKind.TRAILS,
            )

    /** The same valley under Snowmobile, which has no second chip. */
    val snowmobile: ExploreState
        get() =
            listing(
                trail(BrowseRow.Path(BrowseRowSamples.corridor7), 300),
                trail(BrowseRow.Path(BrowseRowSamples.beaverCreek), 800),
                kind = ExploreKind.TRAILS,
                filter = BrowseFilter(sport = BrowseSport.SNOWMOBILE),
            )

    /** The Strait of Gubal's dive sites, nearest first. */
    val gubal =
        persistentListOf(
            site(osmDiveSite("3kthistle", "SS Thistlegorm", 278_136_000, 339_206_000), 120),
            site(osmDiveSite("3kshag", "Shag Rock", 278_010_000, 339_480_000), 3_100),
            site(osmDiveSite("3kdunraven", "Dunraven", 277_690_000, 339_850_000), 7_400),
        )

    /** Only dive sites: no Sport chip. */
    val diveSites: ExploreState
        get() = browsing(ContentStates.loaded(ExploreArea(gubal)), ExploreKind.DIVE_SITES)

    /** Florida's springs: a cave and a cavern beside an ordinary spring, their rings holding the line arrow (sites/cave-dive-sites). */
    val caves: ExploreState
        get() =
            listing(
                site(fakeCaveSite(), 400),
                site(osmDiveSite("3klittledevil", "Little Devil", 298_362_000, -826_985_000), 900),
                site(fakeCavernSite(), 1_300),
                kind = ExploreKind.DIVE_SITES,
            )

    /** No crag around here. */
    val noCrags: ExploreState
        get() = listing(kind = ExploreKind.CRAGS)

    /** Zoomed out past where places are searched. */
    val tooWide: ExploreState
        get() = browsing(ContentStates.loading(ExploreArea())).withBrowse { copy(tooWide = true) }

    /** Name results in this area. */
    val nameResults: ExploreState
        get() = searching(PagedStates.end(listOf(hogback), Unit))

    /** Searching "ann" everywhere: the trail Ann's as one row, a dive site, then a segment on no path. */
    val mixedResults: ExploreState
        get() =
            searching(
                PagedStates.end(
                    listOf(
                        ExplorePlace.Trail(BrowseRow.Path(BrowseRowSamples.annsTrail)),
                        ExplorePlace.Site(osmDiveSite("3kannapolis", "Annapolis", 445_450_000, -633_480_000)),
                        hogback,
                    ),
                    Unit,
                ),
                "ann",
                NameScope.Everywhere,
            )

    /** Searching "rush" here: the one-way trail Rush, saying it goes downhill only. */
    val oneWayTrail: ExploreState
        get() = searching(PagedStates.end(listOf(ExplorePlace.Trail(BrowseRow.Path(BrowseRowSamples.rushTrail))), Unit), "rush")

    /** Nothing named so in this area: offers to search everywhere. */
    val nothingHere: ExploreState
        get() = searching(PagedStates.end(emptyList(), Unit))

    /** Nowhere to open: no location and no activity with a map. */
    val nowhere: ExploreState
        get() =
            browsing(ContentStates.loading(ExploreArea())).withBrowse { copy(start = BrowseStart.Nowhere, hasArea = false, camera = null) }

    /** Finding where the athlete is. */
    val locating: ExploreState
        get() = nowhere.withBrowse { copy(start = BrowseStart.Locating) }

    /**
     * The trailhead's car park tapped on the map at street zoom (places/amenities): its card with its line, source and Directions and no
     * Open, and the area's amenities as discs, none of them in the list or its count.
     */
    val amenityPinned: ExploreState
        get() = trails.withBrowse {
            copy(amenities = AmenitySamples.browse(area.trailLine()), selectedAmenity = AmenitySamples.PARKING_ID)
        }

    private fun ExploreArea.trailLine(): String =
        places
            .firstNotNullOf { ((it.place as? ExplorePlace.Trail)?.row as? BrowseRow.Path)?.takeIf { row -> row.path.name == "Ann's" } }
            .path
            .lines
            .first()

    /**
     * Westwater Canyon under Paddle (segments/segment-browse): its row reads "Section · 17.1 mi · Class III (IV) · Runnable now · 4
     * segments", its swatch sea glass holding the river glyph, its line carrying the downstream chevrons.
     */
    val sections: ExploreState
        get() =
            listing(section, kind = ExploreKind.TRAILS, filter = BrowseFilter(sport = BrowseSport.PADDLE)).withBrowse {
                copy(
                    mapLines = persistentListOf(MapSegmentLine(section.place.key.value, RiverSamples.LINE, downstream = true)),
                    camera = MapCameraRequest(1, RiverSamples.WESTWATER_LAT, RiverSamples.WESTWATER_LNG),
                )
            }

    private val section: FoundPlace = trail(RiverSamples.sectionRow, 400)

    /** [sections] with the canyon chosen: its card's line reads as its row does. */
    val sectionSelected: ExploreState
        get() = sections.choosing(section)

    /** Zoomed in on the canyon at Skull (segments/segment-browse): a "IV" disc and a portage's, never listed or counted in the heading. */
    val canyonZoomed: ExploreState
        get() = sections.withBrowse { copy(amenities = AmenitySamples.riverArea(RiverSamples.LINE)) }

    /** [canyonZoomed] with Skull tapped: its card with its class and name, no Directions and no Open. */
    val canyonRapidPinned: ExploreState
        get() = canyonZoomed.withBrowse { copy(selectedAmenity = AmenitySamples.SKULL_ID) }

    /** The river's states, in US units as Westwater Canyon's samples are written. */
    val riverVariants: Map<String, ExploreState>
        get() =
            mapOf(
                "sections" to sections,
                "sectionSelected" to sectionSelected,
                "canyonZoomed" to canyonZoomed,
                "canyonRapidPinned" to canyonRapidPinned,
            )

    /** Every shared sample and the states beyond content loading, for screenshots and the native page's previews and snapshots. */
    val variants: Map<String, ExploreState>
        get() =
            all +
                mapOf(
                    "selectedTrail" to selectedTrail,
                    "selectedGroup" to selectedGroup,
                    "selectedSite" to selectedSite,
                    "selectedOffTheMap" to selectedOffTheMap,
                    "selectedNameResult" to selectedNameResult,
                    "capped" to capped,
                    "trails" to trails,
                    "rideOnPaved" to rideOnPaved,
                    "snow" to snow,
                    "winterValley" to winterValley,
                    "snowmobile" to snowmobile,
                    "diveSites" to diveSites,
                    "caves" to caves,
                    "noCrags" to noCrags,
                    "tooWide" to tooWide,
                    "nameResults" to nameResults,
                    "mixedResults" to mixedResults,
                    "oneWayTrail" to oneWayTrail,
                    "nothingHere" to nothingHere,
                    "nowhere" to nowhere,
                    "locating" to locating,
                    "amenityPinned" to amenityPinned,
                )
}

private fun ExploreState.withBrowse(change: MapBrowseState.() -> MapBrowseState) = copy(browse = browse.change())

/** A dive site as the importer publishes OpenStreetMap's (sites/site-import). */
private fun osmDiveSite(rkey: String, name: String, lat: Int, lng: Int): SiteView =
    fakeDiveSite(
        rkey,
        record = fakeDiveSiteRecord(name, lat = lat, lng = lng, radius = OSM_RADIUS, source = SegmentSource.OSM, license = "ODbL-1.0"),
    )

private const val OSM_RADIUS = 150

/** Burlington, Vermont: where the samples' map is centred. */
private const val BURLINGTON_LAT = 44.4759
private const val BURLINGTON_LNG = -73.2121
