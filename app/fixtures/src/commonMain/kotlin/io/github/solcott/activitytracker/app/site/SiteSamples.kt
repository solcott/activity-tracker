package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.amenity.AmenityCard
import io.github.solcott.activitytracker.app.amenity.AmenityPlace
import io.github.solcott.activitytracker.app.amenity.AmenitySamples
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.fakeActivity
import io.github.solcott.activitytracker.app.fixtures.fakeActivityRecord
import io.github.solcott.activitytracker.app.fixtures.fakeAlgaeAdvisory
import io.github.solcott.activitytracker.app.fixtures.fakeCaveSite
import io.github.solcott.activitytracker.app.fixtures.fakeCavernSite
import io.github.solcott.activitytracker.app.fixtures.fakeCrag
import io.github.solcott.activitytracker.app.fixtures.fakeCragClimbing
import io.github.solcott.activitytracker.app.fixtures.fakeCragConditionsStale
import io.github.solcott.activitytracker.app.fixtures.fakeCragRecord
import io.github.solcott.activitytracker.app.fixtures.fakeDiveSite
import io.github.solcott.activitytracker.app.fixtures.fakeDiveSiteConditions
import io.github.solcott.activitytracker.app.fixtures.fakeDiveSiteRecord
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.fixtures.fakeRecCentre
import io.github.solcott.activitytracker.app.fixtures.fakeRegularEntry
import io.github.solcott.activitytracker.app.fixtures.fakeSpot
import io.github.solcott.activitytracker.app.fixtures.fakeSpotConditionsStale
import io.github.solcott.activitytracker.app.fixtures.fakeSpotRecord
import io.github.solcott.activitytracker.app.fixtures.fakeSummit
import io.github.solcott.activitytracker.app.fixtures.fakeSummitRecord
import io.github.solcott.activitytracker.app.fixtures.fakeSurfWater
import io.github.solcott.activitytracker.app.fixtures.fakeSwimSpot
import io.github.solcott.activitytracker.app.fixtures.fakeVenue
import io.github.solcott.activitytracker.app.fixtures.pagedSamples
import io.github.solcott.activitytracker.app.names.PlaceNameFields
import io.github.solcott.activitytracker.app.segment.ReportFields
import io.github.solcott.activitytracker.data.sites.RegularsMeta
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.AspectRatio
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.OfficialStatus
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.RegularsPeriod
import io.github.solcott.activitytracker.lexicon.app.SegmentNameAdoption
import io.github.solcott.activitytracker.lexicon.app.SegmentNameProposalView
import io.github.solcott.activitytracker.lexicon.app.SegmentNameViewerVote
import io.github.solcott.activitytracker.lexicon.app.SegmentNameVoteDirection
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRegularEntry
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewerState
import io.github.solcott.activitytracker.lexicon.app.SiteVisitCounts
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SurfBreak
import io.github.solcott.activitytracker.lexicon.app.WaterSport
import io.github.solcott.activitytracker.lexicon.app.boundsOf
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.location.siteOutline
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.ContentState
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone

object SiteSamples {
    val site: SiteView = fakeDiveSite()

    val dives: ImmutableList<ActivityView> =
        persistentListOf(
            fakeActivity(
                    "3kdive1",
                    fakeProfileBasic(Fixed.BOB),
                    fakeActivityRecord(Sport.DIVE, "Blue Hole wall", distance = null, polyline = null),
                )
                .copy(media = divePhotos("bafkreiwall", count = 6)),
            fakeActivity("3kdive2", record = fakeActivityRecord(Sport.DIVE, "Arch swim-through", distance = null, polyline = null))
                .copy(media = divePhotos("bafkreiarch", count = 5)),
        )

    /** [loaded] whose dives have no photos, so the page shows no photo strip. */
    val noPhotos: SiteState
        get() = loaded.copy(dives = PagedStates.end(dives.map { it.copy(media = null) }, Unit))

    /** [count] photos of a dive, square, named from [cid]. */
    private fun divePhotos(cid: String, count: Int): List<ActivityMediaView> =
        List(count) { index ->
            ActivityMediaView.Image("https://appview.example/img/media/did:plc:bob/$cid$index", aspectRatio = AspectRatio(1, height = 1))
        }

    private fun state(content: ContentState<SiteView?>, site: SiteView? = content.data) =
        SiteState(
            content = content,
            outline = site?.record?.let { siteOutline(it.lat, it.lng, it.radius) },
            conditions = site?.let { fakeDiveSiteConditions() },
            regulars =
                site?.let {
                    RegularsSummary(
                        fakeRegularEntry(rank = 1, athlete = fakeProfileBasic(Fixed.BOB), visits = 31),
                        fakeRegularEntry(rank = 4, athlete = fakeProfileBasic(), visits = 6),
                    )
                },
            dives = if (site == null) PagedStates.loading() else PagedStates.end(dives, Unit),
            viewerDid = Fixed.ALICE.value,
        )

    val loading: SiteState
        get() = SiteState(content = ContentStates.loading(null))

    val failed: SiteState
        get() = SiteState(content = ContentStates.failed(null))

    val loaded: SiteState
        get() = state(ContentStates.loaded(site))

    val refreshing: SiteState
        get() = state(ContentStates.refreshing(site))

    val refreshFailed: SiteState
        get() = state(ContentStates.refreshFailed(site))

    /** An OpenStreetMap site still proposed, with no conditions, no Regulars and no dives the viewer may see. */
    val proposed: SiteState
        get() {
            val osm =
                fakeDiveSite(record = fakeDiveSiteRecord("SS Thistlegorm", source = SegmentSource.OSM, license = "ODbL-1.0", radius = 150))
            return SiteState(
                content = ContentStates.loaded(osm.copy(status = SegmentStatus.PROPOSED)),
                outline = osm.record.let { siteOutline(it.lat, it.lng, it.radius) },
                dives = PagedStates.end(emptyList(), Unit),
                viewerDid = Fixed.ALICE.value,
            )
        }

    /** Devil's Eye, an imported cave (cave-dive-sites): its sign ends in the overhead band. */
    val cave: SiteState
        get() = state(ContentStates.loaded(fakeCaveSite()))

    /** Blue Grotto, an imported cavern in a paid spring park, with the Access line in About. */
    val cavern: SiteState
        get() = state(ContentStates.loaded(fakeCavernSite()))

    /** [cavern] with About open: the Access line, each piece the import knew (fee, permit, operator). */
    val cavernAbout: SiteState
        get() = cavern.copy(openStrip = SiteStrip.About)

    val all: Map<String, SiteState>
        get() =
            mapOf(
                SampleKind.LOADING to loading,
                SampleKind.FAILED to failed,
                SampleKind.LOADED to loaded,
                SampleKind.REFRESHING to refreshing,
                SampleKind.REFRESH_FAILED to refreshFailed,
                PROPOSED to proposed,
            )

    const val PROPOSED = "proposed"

    /**
     * A site the community renamed (sites/site-names): its history, Bob's open proposal with the viewer's vote for it, and Alice's own;
     * Alice may vote.
     */
    val renamed: SiteState
        get() {
            val alice = fakeProfileBasic(Fixed.ALICE)
            val bob = fakeProfileBasic(Fixed.BOB)
            val named =
                site.copy(
                    record = site.record.copy(name = "Ras Mohammed"),
                    name = "Shark Alley",
                    nameHistory =
                        listOf(SegmentNameAdoption("Shark Alley", adoptedAt = Fixed.NOW - 40.days, up = 1_204, down = 3, proposer = bob)),
                    nameProposals =
                        listOf(
                            SegmentNameProposalView(
                                uri = Fixed.uri(bob.did, Nsid.FEED_SEGMENT_NAME_PROPOSAL, "3ksiteprop1"),
                                cid = Fixed.cid("3ksiteprop1"),
                                name = "The Wall",
                                proposer = bob,
                                openedAt = Fixed.NOW - 3.days,
                                up = 4,
                                down = 1,
                                viewerVote =
                                    SegmentNameViewerVote(
                                        Fixed.uri(alice.did, Nsid.FEED_SEGMENT_NAME_VOTE, "3ksitevote1"),
                                        direction = SegmentNameVoteDirection.UP,
                                    ),
                            ),
                            SegmentNameProposalView(
                                uri = Fixed.uri(alice.did, Nsid.FEED_SEGMENT_NAME_PROPOSAL, "3ksiteprop2"),
                                cid = Fixed.cid("3ksiteprop2"),
                                name = "Coral Gardens",
                                proposer = alice,
                                openedAt = Fixed.NOW - 1.days,
                                up = 2,
                                down = 0,
                            ),
                        ),
                    viewer = SiteViewerState(canProposeName = false, canVoteOnNames = true),
                )
            return state(ContentStates.loaded(named)).copy(names = PlaceNameFields(viewerDid = alice.did.value))
        }

    /** [renamed] for Carol, who may propose, whose session can't vote, and whose last vote failed. */
    val votingUnavailable: SiteState
        get() = renamed.let {
            val named = checkNotNull(it.site)
            it.copy(
                content = ContentStates.loaded(named.copy(viewer = named.viewer?.copy(canProposeName = true))),
                names =
                    PlaceNameFields(
                        canVoteHere = false,
                        viewerDid = Fixed.CAROL.value,
                        error = UiError(UiError.Kind.VoteSegmentName),
                    ),
                viewerDid = Fixed.CAROL.value,
            )
        }

    /** A duplicate of an earlier site, archived conditions aside: its status, help and Open the original. */
    val duplicate: SiteState
        get() {
            val copy =
                fakeDiveSite(rkey = "3ksite2", status = SegmentStatus.DUPLICATE)
                    .copy(duplicateOf = Fixed.uri(Fixed.ALICE, Nsid.FEED_SITE, "3ksite1"))
            return SiteState(
                content = ContentStates.loaded(copy),
                outline = copy.record.let { siteOutline(it.lat, it.lng, it.radius) },
                dives = PagedStates.end(emptyList(), Unit),
                viewerDid = Fixed.ALICE.value,
            )
        }

    /** [loaded] and [renamed] with each strip open in turn. */
    val namesOpen: SiteState
        get() = renamed.copy(openStrip = SiteStrip.Names)

    val aboutOpen: SiteState
        get() = loaded.copy(openStrip = SiteStrip.About)

    /** [loaded] for a viewer who has never dived it: Your dives reads None yet. */
    val noViewerDives: SiteState
        get() = loaded.copy(regulars = loaded.regulars?.copy(viewer = null))

    /** [loaded] with no conditions yet: the figures drop Dives and Deepest, and Conditions doesn't open. */
    val noConditions: SiteState
        get() = loaded.copy(conditions = null)

    /** [proposed] with About open: OpenStreetMap's credit, the licence and what Proposed means. */
    val proposedAbout: SiteState
        get() = proposed.copy(openStrip = SiteStrip.About)

    /** [duplicate] with About open, offering Open the original. */
    val duplicateAbout: SiteState
        get() = duplicate.copy(openStrip = SiteStrip.About)

    /**
     * An active summit (sites/summits): the granite sign with its elevation tile and its Visits, This year and Athletes, Your summits
     * leading the sheet, and the visits worded for a summit.
     */
    val summit: SiteState
        get() = state(ContentStates.loaded(fakeSummit())).copy(conditions = null, dives = PagedStates.end(persistentListOf(), Unit))

    /**
     * A proposed pass the viewer has never crossed, with no elevation known: the tile's saddle alone, no figures (counts show only once a
     * site is active) and no Your summits card.
     */
    val pass: SiteState
        get() =
            state(
                    ContentStates.loaded(
                        fakeSummit(
                                "3kpass1",
                                fakeSummitRecord("Bald Mountain Pass", kind = SiteKind.PASS, elevation = null),
                                visits = 0,
                                counts = null,
                            )
                            .copy(status = SegmentStatus.PROPOSED),
                    ),
                )
                .copy(conditions = null, regulars = null, dives = PagedStates.end(persistentListOf(), Unit))

    /** An active pass the viewer has crossed twice: the saddle over its elevation, and Your crossings leading the page. */
    val passCrossed: SiteState
        get() =
            state(
                    ContentStates.loaded(
                        fakeSummit(
                            "3kpass2",
                            fakeSummitRecord("Hayden Pass", kind = SiteKind.PASS, elevation = 3_247),
                            visits = 2,
                            counts = SiteVisitCounts(visits = 5_310, thisYear = 940, athletes = 2_105),
                        ),
                    ),
                )
                .copy(conditions = null, regulars = null, dives = PagedStates.end(persistentListOf(), Unit))

    /** [site] as a crag page shows it (sites/crags): its Conditions card from the crag's conditions, at [Fixed.NOW] in UTC. */
    private fun cragState(site: SiteView, offersStatus: Boolean = false): SiteState =
        state(ContentStates.loaded(site))
            .copy(
                conditions = null,
                reports =
                    ReportFields(card = CragPageTexts.card(site, Fixed.NOW, TimeZone.UTC, canWrite = true, offersStatus = offersStatus)),
                closed = CragPageTexts.closed(site, Fixed.NOW),
                dives = PagedStates.end(persistentListOf(), Unit),
            )

    /**
     * Left Flank (sites/crags): the sandstone sign with its 5.10a–5.13d tile, Red River Gorge under the name, Routes, Visits and Climbers,
     * then climbers' Seeping leading the Conditions card with Report conditions, then its Routes card after Your visits; the sign counts
     * its 64 route records, as All 64 routes does.
     */
    val crag: SiteState
        get() = cragState(fakeCrag().copy(activeRoutes = CRAG_ACTIVE_ROUTES)).copy(routes = fakeCragRoutesCard())

    /** Left Flank closed for raptor nesting by the forest until August 1, its sign reading Closed, the band leading the card. */
    val cragClosed: SiteState
        get() =
            cragState(
                fakeCrag()
                    .copy(
                        officialStatus =
                            OfficialStatus(
                                OfficialTrailState.CLOSED,
                                checkedAt = Fixed.NOW - 20.minutes,
                                source = "Daniel Boone National Forest",
                                reason = "Raptor nesting",
                                until = Fixed.NOW + 60.days,
                            ),
                    ),
            )

    /** Bouldering at Horse Pens 40: the boulder glyph over V0–V9, Problems in place of Routes, and no area line. */
    val boulderField: SiteState
        get() =
            cragState(
                fakeCrag(
                    "3kboulder1",
                    fakeCragRecord(
                        "Horse Pens 40",
                        fakeCragClimbing(
                            styles = listOf(ClimbingStyle.BOULDER),
                            routes = 230,
                            gradeMin = "V0",
                            gradeMax = "V9",
                            area = null,
                        ),
                    ),
                ),
            )

    /** [site] as a spot page shows it (sites/water-spots): its Conditions card of cells, at [Fixed.NOW] in UTC. */
    private fun spotState(site: SiteView): SiteState =
        state(ContentStates.loaded(site))
            .copy(
                conditions = null,
                reports = ReportFields(card = SpotPageTexts.card(site, Fixed.NOW, TimeZone.UTC, canWrite = true)),
                dives = PagedStates.end(persistentListOf(), Unit),
            )

    /**
     * Ala Moana Bowls (sites/water-spots): the sea-glass sign with the wave over Reef, Surf · Kite · Spot, Visits, This year and Surfers,
     * then Size, Surface, Wind and Water cells leading the Conditions card with Report conditions.
     */
    val surfSpot: SiteState
        get() = spotState(fakeSpot())

    /** Kanaha, a kite and windsurf beach: the kite glyph over Beach, and Riders in place of Surfers. */
    val kiteSpot: SiteState
        get() =
            spotState(
                fakeSpot(
                    "3kkite1",
                    fakeSpotRecord("Kanaha", water = fakeSurfWater(listOf(WaterSport.KITE, WaterSport.WINDSURF), SurfBreak.BEACH)),
                ),
            )

    /** Sparks Lake Cove: the swimmer over Lake, Water, Surface and Hazards cells, and the Algae and Jellyfish chips. */
    val swimSpot: SiteState
        get() = spotState(fakeSwimSpot())

    /** Sparks Lake Cove under the health authority's algae advisory: Advisory on the sign, the band leading the card. */
    val swimAdvisory: SiteState
        get() = spotState(fakeSwimSpot(officialStatus = fakeAlgaeAdvisory()))

    /** A spot with nothing reported in the last few hours, which the viewer hasn't surfed: the empty line and the last report. */
    val spotNoReports: SiteState
        get() = spotState(fakeSpot("3kspot2", fakeSpotRecord("Point Panic"), conditions = fakeSpotConditionsStale(), canReport = false))

    /** A crag with no grade and nothing reported in 14 days, which the viewer hasn't climbed: the glyph alone and the last report. */
    val cragNoConditions: SiteState
        get() =
            cragState(
                fakeCrag(
                    "3kcrag2",
                    fakeCragRecord("Fortress Wall", fakeCragClimbing(routes = null, gradeMin = null, gradeMax = null)),
                    conditions = fakeCragConditionsStale(),
                    canReport = false,
                ),
            )

    /** [site] as a venue page shows it (sites/venues): no Conditions, its Regulars for the chosen [sport], visits worded as sessions. */
    private fun venueState(site: SiteView, sport: String? = null): SiteState =
        state(ContentStates.loaded(site)).copy(conditions = null, dives = PagedStates.end(persistentListOf(), Unit), sport = sport)

    /**
     * Momentum Millcreek, a climbing gym (sites/venues): the steel sign with the roof tile, Climbing walls and Bouldering chips, Visits,
     * This year and Athletes, Your sessions here leading the sheet, and Sports here with climbing alone, so no sport choice.
     */
    val venueGym: SiteState
        get() =
            venueState(fakeVenue())
                .copy(
                    dives =
                        PagedStates.end(
                            venueSessions(Sport.CLIMB, "3kgym", "Evening bouldering", "Lead laps", "Hangboard and projects"),
                            Unit,
                        ),
                )

    /** Millcreek Rec Center: Pool 50 m, Ice rink and Indoor track chips, five sports here and the menu choosing among them, Swim chosen. */
    val venueRecCentre: SiteState
        get() =
            venueState(fakeRecCentre(), sport = Sport.SWIM)
                .copy(dives = PagedStates.end(venueSessions(Sport.SWIM, "3krec", "Morning laps", "Masters workout", "Easy 2k"), Unit))

    /**
     * A venue's Sessions here: one session per title, Bob's first and then the viewer's, a day apart, newest first, with no track (indoor
     * sessions have none), so the list agrees with the sign's Your sessions here.
     */
    private fun venueSessions(sport: String, rkey: String, vararg titles: String): ImmutableList<ActivityView> =
        titles
            .mapIndexed { index, title ->
                fakeActivity(
                    "$rkey$index",
                    if (index == 0) fakeProfileBasic(Fixed.BOB) else fakeProfileBasic(),
                    fakeActivityRecord(
                        sport,
                        title,
                        startedAt = Fixed.STARTED_AT - index.days,
                        distance = if (sport == Sport.SWIM) 2_000L + index * 500L else null,
                        elevationGain = null,
                        polyline = null,
                    ),
                )
            }
            .toImmutableList()

    /** A rec centre the viewer has never been to: no Your sessions here card. */
    val venueNoSessions: SiteState
        get() = venueState(fakeRecCentre(visits = 0)).copy(regulars = RegularsSummary(null, null))

    /**
     * [loaded] with "Dive centres nearby · 4" (places/amenities): two dive centres, a boat launch and parking near the entry, nearest
     * first, before the Names and About strips, and their discs round the site.
     */
    val diveSiteNearby: SiteState
        get() = withAmenities(loaded, AmenityCard.DiveCentresNearby, selected = null)

    /** [diveSiteNearby] with its nearest dive centre open: its hours, phone and website, its source and Directions, the map framing it. */
    val diveSiteAmenitySelected: SiteState
        get() = withAmenities(loaded, AmenityCard.DiveCentresNearby, selected = AmenitySamples.DIVE_CENTRE_ID)

    /** [crag] with "Nearby · 2": its trailhead and the lot beside it. */
    val cragNearby: SiteState
        get() = withAmenities(crag, AmenityCard.Nearby, selected = null)

    private fun withAmenities(state: SiteState, card: AmenityCard, selected: String?): SiteState {
        val record = checkNotNull(state.site).record
        val amenities =
            if (card == AmenityCard.DiveCentresNearby) AmenitySamples.diveSite(record.lat, record.lng)
            else AmenitySamples.crag(record.lat, record.lng)
        return state.copy(
            amenities = AmenitySamples.list(card, AmenitySamples.rows(amenities, AmenityPlace.Site), selected, focus = true),
        )
    }

    /** Kept apart from [all], whose keys are the content-loading set. */
    val variants: Map<String, SiteState>
        get() =
            mapOf(
                "renamed" to renamed,
                "votingUnavailable" to votingUnavailable,
                "duplicate" to duplicate,
                "namesOpen" to namesOpen,
                "noPhotos" to noPhotos,
                "aboutOpen" to aboutOpen,
                "noViewerDives" to noViewerDives,
                "noConditions" to noConditions,
                "proposedAbout" to proposedAbout,
                "duplicateAbout" to duplicateAbout,
                "summit" to summit,
                "pass" to pass,
                "passCrossed" to passCrossed,
                "cave" to cave,
                "cavern" to cavern,
                "cavernAbout" to cavernAbout,
                "crag" to crag,
                "cragClosed" to cragClosed,
                "boulderField" to boulderField,
                "cragNoConditions" to cragNoConditions,
                "surfSpot" to surfSpot,
                "kiteSpot" to kiteSpot,
                "swimSpot" to swimSpot,
                "swimAdvisory" to swimAdvisory,
                "spotNoReports" to spotNoReports,
                "venueGym" to venueGym,
                "venueRecCentre" to venueRecCentre,
                "venueNoSessions" to venueNoSessions,
                DIVE_SITE_NEARBY to diveSiteNearby,
                DIVE_SITE_AMENITY_SELECTED to diveSiteAmenitySelected,
                CRAG_NEARBY to cragNearby,
            )

    const val DIVE_SITE_NEARBY = "diveSiteNearby"
    const val DIVE_SITE_AMENITY_SELECTED = "diveSiteAmenitySelected"
    const val CRAG_NEARBY = "cragNearby"
}

object SiteRegularsSamples {
    val entries: ImmutableList<SiteRegularEntry> =
        persistentListOf(
            fakeRegularEntry(rank = 1, athlete = fakeProfileBasic(Fixed.BOB), visits = 31),
            fakeRegularEntry(rank = 2, athlete = fakeProfileBasic(Fixed.CAROL), visits = 17),
        )
    private val meta = RegularsMeta(viewer = null)

    val all: Map<String, SiteRegularsState>
        get() = pagedSamples(entries, meta) { SiteRegularsState(SiteSamples.site.currentName, entries = it) }

    /**
     * Last year's board with the viewer's own place at 12, pinned (`lastYear`), and the viewer second, among the loaded rows (`ownRow`).
     * Kept apart from [all], whose keys are the content-loading set.
     */
    val variants: Map<String, SiteRegularsState>
        get() {
            val viewer = fakeRegularEntry(rank = 12, athlete = fakeProfileBasic(Fixed.ALICE), visits = 4)
            val own = fakeRegularEntry(rank = 2, athlete = fakeProfileBasic(Fixed.ALICE), visits = 17)
            return mapOf(
                "lastYear" to
                    SiteRegularsState(
                        SiteSamples.site.currentName,
                        period = RegularsPeriod.LAST_YEAR,
                        entries = PagedStates.end(entries, RegularsMeta(viewer)),
                        viewerEntry = viewer,
                    ),
                "ownRow" to
                    SiteRegularsState(
                        SiteSamples.site.currentName,
                        entries = PagedStates.end(listOf(entries[0], own), RegularsMeta(own)),
                    ),
            )
        }
}

object CreateSiteSamples {
    private fun loadedState(name: String = "Ras Mohammed") =
        CreateSiteState(
            content = ContentStates.loaded(Unit),
            outline = SiteSamples.site.record.let { siteOutline(it.lat, it.lng, it.radius) },
            name = textFieldStateOf(name),
            named = name.isNotBlank(),
        )

    val all: Map<String, CreateSiteState>
        get() =
            mapOf(
                SampleKind.LOADING to CreateSiteState(content = ContentStates.loading(Unit)),
                SampleKind.FAILED to CreateSiteState(content = ContentStates.failed(Unit), loadErrorKind = UiError.Kind.LoadDivePosition),
                SampleKind.LOADED to loadedState(),
                SampleKind.INVALID to loadedState(name = ""),
                INSIDE_ZONE to CreateSiteState(content = ContentStates.loaded(Unit), unavailable = CreateSiteUnavailable.InsideZone),
                DUPLICATE to loadedState().copy(duplicates = persistentListOf(fakeDiveSite(name = "Ras Mohammed Shark Reef"))),
            )

    /** The states beyond these the native form draws: a site naming its dive, publishing, the allowance reached and a failed check. */
    val variants: Map<String, CreateSiteState>
        get() =
            mapOf(
                "namesDive" to loadedState().copy(namesDive = true, radius = 250),
                "publishing" to loadedState().copy(publishing = true),
                "limitReached" to loadedState().copy(limitReached = true),
                "checkFailed" to loadedState().copy(actionError = UiError(UiError.Kind.CheckDiveSite)),
                "noPosition" to CreateSiteState(content = ContentStates.loaded(Unit), unavailable = CreateSiteUnavailable.NoPosition),
                "nameOpen" to loadedState().copy(openStrip = CreateSiteStrip.Name),
                "visibilityOpen" to loadedState().copy(namesDive = true, openStrip = CreateSiteStrip.Visibility),
                // A new surf spot from a kite session (sites/water-spots): the surf spot's radius bounds, 300 m to start, Kite prefilled.
                "createSpot" to
                    loadedState(name = "Kanaha")
                        .copy(
                            kind = SiteKind.SURF,
                            radius = SiteKind.boundsOf(SiteKind.SURF).default,
                            sports = persistentListOf(WaterSport.KITE),
                            namesDive = true,
                        ),
            )

    const val INSIDE_ZONE = "insideZone"
    const val DUPLICATE = "duplicate"
}
