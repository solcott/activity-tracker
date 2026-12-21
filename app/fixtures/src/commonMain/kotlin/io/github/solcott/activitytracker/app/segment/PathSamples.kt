package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.MapCameraRequest
import io.github.solcott.activitytracker.app.MapSegmentLine
import io.github.solcott.activitytracker.app.amenity.AmenitySamples
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.contentSamples
import io.github.solcott.activitytracker.app.fixtures.fakeLeaderboardEntry
import io.github.solcott.activitytracker.app.fixtures.fakePath
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.fixtures.fakeSegment
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentRecord
import io.github.solcott.activitytracker.app.fixtures.fakeTrailAttributes
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.AspectRatio
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.OfficialPhotoView
import io.github.solcott.activitytracker.lexicon.app.OfficialTextView
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.PathOneWay
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailDetail
import io.github.solcott.activitytracker.lexicon.app.TrailDetailInfo
import io.github.solcott.activitytracker.lexicon.app.TrailDog
import io.github.solcott.activitytracker.lexicon.app.TrailSource
import io.github.solcott.activitytracker.lexicon.app.TrailSurface
import io.github.solcott.activitytracker.lexicon.app.TrailSurfaces
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

/** The Trail page (segments/path-page): Ann's, its whole line and a stretch, and the states before and around them. */
object PathSamples {
    /** Ann's two segment groups, its ride segments rated (segments/trail-ratings): the whole line Easy, the stretch Intermediate. */
    private val groups =
        persistentListOf(
            SegmentGroupRow.groupOf(SegmentBrowseSamples.annsWhole.rated(imba = 1)),
            SegmentGroupRow.groupOf(SegmentBrowseSamples.annsStretch.rated(imba = 2)),
        )

    private fun List<SegmentView>.rated(imba: Int) = map {
        if (it.record.sport == SegmentSportGroup.RIDE) it.copy(trail = TrailAttributes(mtbScaleImba = imba)) else it
    }

    /**
     * The boards' leaders (segments/path-page): Kate leads the whole line with the viewer 12th, and the viewer leads the stretch, so one
     * row shows both lines and the other the viewer at the top.
     */
    private val leaders =
        persistentListOf(
            GetPath.SegmentLeader(
                groups[0].shown.uri,
                board = SegmentSportGroup.RIDE,
                leader = fakeLeaderboardEntry(1, fakeProfileBasic(Fixed.CAROL, displayName = "Kate"), 768),
                viewer = fakeLeaderboardEntry(12, elapsed = 842),
            ),
            GetPath.SegmentLeader(
                groups[1].shown.uri,
                board = SegmentSportGroup.RIDE,
                leader = fakeLeaderboardEntry(1, elapsed = 271),
                viewer = fakeLeaderboardEntry(1, elapsed = 271),
            ),
        )

    private val content = PathContent(SegmentBrowseSamples.annsTrail, groups, SegmentCredit.OpenStreetMap("ODbL-1.0"), leaders = leaders)

    private fun page(
        content: io.github.solcott.uistate.ContentState<PathContent>,
        sport: String? = null,
        filter: PathFilter = PathFilter(),
        query: String = "",
        selected: SegmentGroupRow? = null,
    ): PathState {
        val shown = filter.apply(content.data, query, sport, UnitSystem.Imperial)
        val profile = content.data.profile
        val base = profile?.chart(UnitSystem.Imperial)
        return PathState(
            content = content,
            sport = sport,
            filtered = shown.takeUnless { it === content.data },
            query = textFieldStateOf(query),
            filter = filter,
            options = PathFilter.options(content.data, sport, UnitSystem.Imperial),
            units = UnitSystem.Imperial,
            mapLines =
                (listOfNotNull(content.data.path?.let { MapSegmentLine(it.uri.value, Fixed.POLYLINE, lift = true) }) +
                        shown.groups.map { MapSegmentLine(it.shown.uri.value, Fixed.POLYLINE, rating = it.rating) })
                    .toImmutableList(),
            selected = selected?.shown?.uri,
            camera = MapCameraRequest(1, BURLINGTON_LAT, BURLINGTON_LNG),
            profileBase = base,
            profileChart = base?.let { profile.marked(it, shown.groups, selected?.shown?.uri?.value, UnitSystem.Imperial) },
        )
    }

    /** The page's states for each loading kind (ui/content-loading). */
    val all: Map<String, PathState>
        get() = contentSamples(PathContent(), content, ::page) + (SIGNED_OUT to signedOut)

    const val SIGNED_OUT = "signedOut"

    /**
     * The trail shared with someone who isn't signed in (segments/signed-out-segment-pages): rows keep their leaders with no "You:" line,
     * Share in the bar and the card asking them to sign in.
     */
    val signedOut: PathState
        get() =
            loaded.copy(
                shareLink = "https://activitytracker.app/trail/did:plc:draper/3kpath1",
                signedOut = SignedOutViewer(content.path?.name.orEmpty()),
            )

    val loaded: PathState
        get() = page(ContentStates.loaded(content))

    /** [loaded] with a stretch of its line from Draper's data (segments/path-page): the sheet credits OpenStreetMap, then Draper. */
    val agencyStretch: PathState
        get() =
            page(
                ContentStates.loaded(
                    content.copy(otherCredits = persistentListOf(SegmentCredit.Agency("CC-BY-4.0", "Draper City GIS Division"))),
                ),
            )

    /** [loaded] with its segments' conditions (segments/trail-reports): Ridge Run closed, on the map too. */
    val conditions: PathState
        get() = withConditions(TrailReportSamples.pathCard)

    /**
     * [loaded] with the trail officially closed by Draper City (segments/official-trail-status): its band in the card, Lone Peak (this
     * page's stretch) officially closed first, its row and line marked Closed.
     */
    val officialClosed: PathState
        get() = withConditions(TrailReportSamples.pathCardOfficial)

    /**
     * Looked after by Draper Trail Alliance, which closed it until the bridge is rebuilt and has a work day on it (segments/trail-updates).
     */
    val stewarded: PathState
        get() =
            withConditions(
                TrailReportSamples.pathCardSteward,
                content.copy(
                    path =
                        content.path?.copy(stewardship = TrailReportSamples.stewardClosedStatus, nextWorkday = TrailReportSamples.workday),
                ),
            )

    /** Draper City closed it while the alliance says it's open: both lines in the card, the city's first. */
    val stewardDisagrees: PathState
        get() =
            withConditions(
                TrailReportSamples.pathCardDisagrees,
                content.copy(path = content.path?.copy(stewardship = TrailReportSamples.stewardOpenStatus)),
            )

    /** [loaded] with [card]'s conditions, whose first, closed segment is this page's stretch, so its row and its line show it. */
    private fun withConditions(card: PathConditionsCard, content: PathContent = this.content): PathState {
        val stretch = groups[1].shown
        val rows = card.segments.mapIndexed { i, row -> if (i == 0) row.copy(uri = stretch.uri.value, name = stretch.currentName) else row }
        val loaded = page(ContentStates.loaded(content))
        return loaded.copy(
            conditions = card.copy(segments = rows.toImmutableList()),
            mapLines = loaded.mapLines.map { if (it.uri == stretch.uri.value) it.copy(closed = true) else it }.toImmutableList(),
        )
    }

    /**
     * [loaded] with its land manager's photo and description (segments/path-media), both Draper City's under CC BY 4.0, so one line credits
     * them; the description runs past 4 lines, so it shows folded with More.
     */
    val media: PathState
        get() {
            val path =
                SegmentBrowseSamples.annsTrail.copy(
                    description =
                        OfficialTextView(
                            "A rolling loop through scrub oak above the valley, with views of the Wasatch from its high point. " +
                                "Expect loose rock on the north side and sun most of the day.\n\n" +
                                "Bring water: there is none on the trail. Dogs on leash; yield to horses.",
                            attribution = "Draper City GIS Division",
                            license = "CC-BY-4.0",
                        ),
                    photo =
                        OfficialPhotoView(
                            ActivityMediaView.Image(
                                "https://appview.example/img/media/did:plc:importer/bafkreioak",
                                alt = "Ann's",
                                aspectRatio = AspectRatio(4, height = 3),
                            ),
                            attribution = "Draper City GIS Division",
                            license = "CC-BY-4.0",
                        ),
                )
            return page(ContentStates.loaded(content.copy(path = path)))
        }

    /** [media] with the description shown whole. */
    val mediaExpanded: PathState
        get() = media.copy(descriptionExpanded = true)

    /** The stretch selected on the map, marked in the list. */
    val selected: PathState
        get() = loaded.copy(selected = groups[1].shown.uri)

    /** Opened from browse with Ride chosen: only ride segments, with Ride chosen in the sport chips. */
    val ride: PathState
        get() =
            page(
                ContentStates.loaded(
                    content.copy(
                        groups =
                            groups
                                .map { group ->
                                    SegmentGroupRow.groupOf(group.members.filter { it.record.sport == SegmentSportGroup.RIDE })
                                }
                                .toImmutableList(),
                    ),
                ),
                sport = SegmentSportGroup.RIDE,
            )

    /**
     * Ann's terrain profile (segments/path-profile): its one piece, 8.69 km climbing to Potato Hill and down again, about 50 m between
     * heights, with the whole line's stretch along all of it and the Lupine Hiking → Potato Hill stretch along its middle.
     */
    private val annsProfile: PathProfile
        get() {
            val count = 175
            val heights = (0 until count).map { i -> (1_500 + 900 * sin(i.toDouble() / (count - 1) * PI)).roundToInt() * 10 }
            return checkNotNull(
                PathProfile.of(
                    GetPath.PathProfile(
                        pieces = listOf(GetPath.PieceProfile(piece = 0, heights = heights, lengthMeters = 8_690, maxGrade = 118)),
                        gain = 905,
                        loss = 902,
                        spans =
                            listOf(
                                GetPath.SegmentSpan(groups[0].shown.uri, piece = 0, startMeters = 0, endMeters = 8_690),
                                GetPath.SegmentSpan(groups[1].shown.uri, piece = 0, startMeters = 3_100, endMeters = 5_200),
                            ),
                    ),
                    SegmentBrowseSamples.annsTrail.lines,
                ),
            )
        }

    /** Ann's with its profile under the map, each row's stretch marked under it, and the climb and descent in the summary. */
    val profile: PathState
        get() = page(ContentStates.loaded(content.copy(profile = annsProfile)))

    /** [profile] with the stretch selected: its span shaded on the chart. */
    val profileSelected: PathState
        get() = page(ContentStates.loaded(content.copy(profile = annsProfile)), selected = groups[1])

    /** A road whose only segment someone else proposed: nothing listed. */
    val empty: PathState
        get() = page(ContentStates.loaded(content.copy(groups = persistentListOf())))

    /**
     * Clarks (segments/segment-direction, segments/path-page): one line run and hiked both ways and ridden one way, clearly climbing, a
     * single row "Clarks" whose details read "Run, Hike both ways · Ride uphill only", under a header reading "Trail · 1.26 mi · Run, Hike
     * · Ride uphill only".
     */
    val oneWay: PathState
        get() =
            page(
                ContentStates.loaded(
                    content.copy(
                        path =
                            fakePath(
                                "clarks",
                                name = "Clarks",
                                lengthMeters = 2_022,
                                sports = listOf(SegmentSportGroup.RIDE, SegmentSportGroup.RUN, SegmentSportGroup.HIKE),
                                oneWays = listOf(PathOneWay(SegmentSportGroup.RIDE, direction = "uphill")),
                            ),
                        groups =
                            persistentListOf(
                                SegmentGroupRow.groupOf(
                                    SegmentBrowseSamples.clarksFoot +
                                        SegmentBrowseSamples.clarksRide.copy(group = SegmentBrowseSamples.clarksFoot.first().uri),
                                ),
                            ),
                    ),
                ),
            )

    /** A downhill-only ride row of Rush named [name], [meters] long. */
    @Suppress("LongParameterList") // A row's every field a sample sets.
    private fun rushRow(
        rkey: String,
        name: String,
        meters: Long,
        sport: String = SegmentSportGroup.RIDE,
        imba: Int? = null,
        downhill: Boolean = true,
    ): SegmentGroupRow =
        SegmentGroupRow.groupOf(
            listOf(
                fakeSegment(
                        rkey,
                        record = fakeSegmentRecord(name, sport = sport, source = "osm", license = "ODbL-1.0"),
                        distanceMeters = meters,
                    )
                    .copy(
                        oneWay = downhill.takeIf { it },
                        climb = "downhill".takeIf { downhill },
                        trail = imba?.let { TrailAttributes(mtbScaleImba = it) },
                    ),
            ),
        )

    private fun section(name: String, vararg rows: SegmentGroupRow): PathListItem.Section =
        PathListItem.Section(name, rows.toList().toImmutableList(), SegmentGroupRow.groupOf(rows.flatMap { it.members }))

    private val throughTheTrees =
        section(
            "Through the Trees Trail",
            rushRow("3krushttt", "Rush › Through the Trees Trail", 6_695),
            rushRow("3krushtttch", "Rush › Through the Trees Trail → Canyon Hollow", 4_715),
            rushRow("3krushtttsec", "Rush - Through the Trees Trail", 1_722),
        )
    private val exitStageLeft =
        section(
            "Exit Stage Left",
            rushRow("3krushesl", "Rush › Exit Stage Left", 5_681),
            rushRow("3krusheslch", "Rush › Exit Stage Left → Canyon Hollow", 3_701),
            rushRow("3krusheslsec", "Rush - Exit Stage Left Trail", 1_610),
        )
    private val familySpan = rushRow("3krushbst", "Rush → Bonneville Shoreline", 3_000)
    private val limelight = rushRow("3krushlime", "Rush - Limelight", 1_448)

    /**
     * Rush (segments/path-page): its Through the Trees Trail and Exit Stage Left sections, each its whole branch, a span and its section
     * trail, then a span named after the family and a lone section's row, all downhill only.
     */
    val sections: PathState
        get() {
            val items = persistentListOf(throughTheTrees, exitStageLeft, PathListItem.Group(familySpan), PathListItem.Group(limelight))
            val rows = throughTheTrees.rows + exitStageLeft.rows + familySpan + limelight
            val rush =
                fakePath(
                    "rush",
                    name = "Rush Trail",
                    lengthMeters = 7_564,
                    sports = listOf(SegmentSportGroup.RIDE),
                    oneWays = listOf(PathOneWay(SegmentSportGroup.RIDE, direction = "downhill")),
                )
            // Rush's long rows are raced, the short section trails not yet.
            val raced =
                listOf(throughTheTrees.rows[0] to 742L, throughTheTrees.rows[1] to 515L, exitStageLeft.rows[0] to 628L, familySpan to 301L)
                    .mapIndexed { i, (row, elapsed) ->
                        GetPath.SegmentLeader(
                            row.shown.uri,
                            board = SegmentSportGroup.RIDE,
                            leader = fakeLeaderboardEntry(1, fakeProfileBasic(Fixed.BOB, displayName = "Bea Swift"), elapsed),
                            viewer = fakeLeaderboardEntry(4, elapsed = elapsed + 64).takeIf { i == 0 },
                        )
                    }
            return page(
                ContentStates.loaded(PathContent(rush, rows.toImmutableList(), content.credit, items, leaders = raced.toImmutableList())),
            )
        }

    /** Ann's with Trail details (segments/trail-attributes): every scale its data holds, the hiking grade too, under its credit. */
    val trail: PathState
        get() = page(ContentStates.loaded(content.copy(path = SegmentBrowseSamples.annsTrail.copy(trail = fakeTrailAttributes()))))

    /** Moose Meadow, a snowshoe-only loop (segments/path-page): its kicker ends "Snowshoe route" and its folded details say Winter only. */
    val snowshoe: PathState
        get() = page(ContentStates.loaded(content.copy(path = SegmentBrowseSamples.mooseMeadow)))

    /** [snowshoe] with its Trail details unfolded: the Access & season card reads "Snowshoe route" and "Winter only". */
    val snowshoeExpanded: PathState
        get() = snowshoe.copy(detailsExpanded = true)

    /** [trail] with its Trail details unfolded into their cards. */
    val trailExpanded: PathState
        get() = trail.copy(detailsExpanded = true)

    /**
     * [trailExpanded] where riders adopted "No dogs" on its first segment (segments/trail-attributes): Dogs reads "Varies along the trail"
     * with that segment listed, and the folded line says dogs vary.
     */
    val trailVarying: PathState
        get() {
            val first = groups.first()
            val changed =
                first.shown.copy(
                    trail = TrailAttributes(dog = TrailDog.NO),
                    trailDetails = listOf(TrailDetailInfo(TrailDetail.DOG, source = TrailSource.COMMUNITY, riders = 9)),
                )
            val rows = listOf(SegmentGroupRow.groupOf(listOf(changed) + first.members.drop(1))) + groups.drop(1)
            return trailExpanded.copy(content = ContentStates.loaded(trailExpanded.content.data.copy(groups = rows.toImmutableList())))
        }

    /**
     * [sections] with Draper's Limelight Trail folded into its Limelight section (segments/path-media): the lone row kept under its
     * section, with the city's photo and description.
     */
    val sectionMedia: PathState
        get() {
            val limelightSection =
                section("Limelight", limelight)
                    .copy(
                        officialText =
                            OfficialTextView(
                                "The Limelight Trail is a downhill only trail that is often open when other downhill biking trails are " +
                                    "closed due to wet conditions. Just under a mile long, it starts just below the BST.\n\n" +
                                    "Dogs, hikers, and horses are not allowed.",
                                attribution = "Draper City GIS Division",
                                license = "CC-BY-4.0",
                            ),
                        photo =
                            OfficialPhotoView(
                                ActivityMediaView.Image(
                                    "https://appview.example/img/media/did:plc:importer/bafkreilime",
                                    alt = "Limelight",
                                    aspectRatio = AspectRatio(4, height = 3),
                                ),
                                attribution = "Draper City GIS Division",
                                license = "CC-BY-4.0",
                            ),
                    )
            val shown = sections.content.data
            // Listed first, ahead of the longer sections, so snapshots show it.
            val items = listOf(limelightSection) + shown.sectioned.filterNot { it is PathListItem.Group && it.group == limelight }
            return page(ContentStates.loaded(shown.copy(sectioned = items.toImmutableList())))
        }

    /** [sectionMedia] with Limelight's description shown whole. */
    val sectionMediaExpanded: PathState
        get() = sectionMedia.copy(sectionTextsExpanded = persistentSetOf("Limelight"))

    /** [sections] with Through the Trees Trail collapsed: its rows hidden, and the control offering Expand all. */
    val sectionsCollapsed: PathState
        get() = sections.copy(collapsed = persistentSetOf("Through the Trees Trail"))

    /**
     * Corner Canyon (segments/path-filters): six ride rows of every rating but Extreme, one unrated, going both ways or downhill only,
     * short to long, so the search, sport chips, difficulty, direction, length and sort all show.
     */
    private val corner: PathContent
        get() {
            val rows =
                listOf(
                    rushRow("3kccrush", "Rush", 7_564, imba = 3),
                    rushRow("3kccclarks", "Clarks", 4_200, imba = 2, downhill = false),
                    rushRow("3kccldt", "Lower Bobsled", 3_100, imba = 3),
                    rushRow("3kccyb", "Ghost Falls", 2_400, imba = 1, downhill = false),
                    rushRow("3kccmk", "Maple Hollow", 1_300, imba = 0, downhill = false),
                    rushRow("3kccown", "Carol's Connector", 900, downhill = false),
                )
            val path =
                fakePath(
                    "corner",
                    name = "Corner Canyon",
                    lengthMeters = 12_000,
                    sports = listOf(SegmentSportGroup.RIDE, SegmentSportGroup.RUN, SegmentSportGroup.HIKE),
                    groupCount = rows.size,
                )
            return PathContent(path, rows.toImmutableList(), content.credit)
        }

    /** [corner] with nothing chosen: every chip offered. */
    val filters: PathState
        get() = page(ContentStates.loaded(corner), sport = SegmentSportGroup.RIDE)

    /** [corner] narrowed to Difficult, sorted shortest first. */
    val filtered: PathState
        get() =
            page(
                ContentStates.loaded(corner),
                sport = SegmentSportGroup.RIDE,
                filter = PathFilter(levels = persistentSetOf(TrailRating.DIFFICULT), sort = PathSort.Shortest),
            )

    /** [corner] searched for a name none has: no segments match. */
    /** Wasatch Boulevard, a road with no surface data, which takes the paved sign (ui/card-pages). */
    val pavedRoad: PathState
        get() =
            page(
                ContentStates.loaded(
                    content.copy(
                        path = fakePath("wasatch", "Wasatch Boulevard", kind = PathKind.ROAD, lengthMeters = 12_400, groupCount = 2),
                    ),
                ),
            )

    /** A paved trail whose long name wraps, to show the centre line keeps below the name's last line. */
    val pavedLongName: PathState
        get() =
            page(
                ContentStates.loaded(
                    content.copy(
                        path =
                            fakePath("jordan", "Jordan River Parkway: Legacy Nature Preserve to Center Street", lengthMeters = 5_000)
                                .copy(trail = TrailAttributes(surfaces = listOf(TrailSurface(TrailSurfaces.PAVED, percent = 100)))),
                    ),
                ),
            )

    /**
     * [loaded] with what's along the trail (places/amenities): "Along the way · 8" after the description, folded to five rows with Show all
     * 8, and their discs on the map.
     */
    val trailWithAmenities: PathState
        get() = loaded.copy(amenities = AmenitySamples.trailList())

    /** [trailWithAmenities] with the seasonal drinking water open: its Water and Season lines, its source and Directions. */
    val trailAmenitySelected: PathState
        get() = loaded.copy(amenities = AmenitySamples.trailList(selected = AmenitySamples.WATER_ID))

    val noMatches: PathState
        get() = page(ContentStates.loaded(corner), sport = SegmentSportGroup.RIDE, query = "zzz")

    /** Westwater Canyon, runnable and rising (segments/whitewater-sections; [RiverSamples]). */
    val section: PathState
        get() = RiverSamples.section

    val sectionLow: PathState
        get() = RiverSamples.sectionLow

    val sectionStale: PathState
        get() = RiverSamples.sectionStale

    val sectionNoRange: PathState
        get() = RiverSamples.sectionNoRange

    val sectionNoGauge: PathState
        get() = RiverSamples.sectionNoGauge

    val sectionClosed: PathState
        get() = RiverSamples.sectionClosed

    val sectionRapidSelected: PathState
        get() = RiverSamples.sectionRapidSelected

    /** Every shared sample and the page's states beyond content loading, for the native page's previews and snapshots. */
    val variants: Map<String, PathState>
        get() =
            all +
                mapOf(
                    "selected" to selected,
                    "agencyStretch" to agencyStretch,
                    "ride" to ride,
                    "empty" to empty,
                    ONE_WAY to oneWay,
                    SECTIONS to sections,
                    "sectionsCollapsed" to sectionsCollapsed,
                    TRAIL to trail,
                    CONDITIONS to conditions,
                    OFFICIAL_CLOSED to officialClosed,
                    STEWARDED to stewarded,
                    STEWARD_DISAGREES to stewardDisagrees,
                    TRAIL_EXPANDED to trailExpanded,
                    TRAIL_VARYING to trailVarying,
                    FILTERS to filters,
                    FILTERED to filtered,
                    NO_MATCHES to noMatches,
                    PROFILE to profile,
                    PROFILE_SELECTED to profileSelected,
                    PAVED_ROAD to pavedRoad,
                    PAVED_LONG_NAME to pavedLongName,
                    MEDIA to media,
                    MEDIA_EXPANDED to mediaExpanded,
                    SECTION_MEDIA to sectionMedia,
                    SECTION_MEDIA_EXPANDED to sectionMediaExpanded,
                    SNOWSHOE to snowshoe,
                    SNOWSHOE_EXPANDED to snowshoeExpanded,
                    TRAIL_WITH_AMENITIES to trailWithAmenities,
                    TRAIL_AMENITY_SELECTED to trailAmenitySelected,
                    SECTION to section,
                    SECTION_LOW to sectionLow,
                    SECTION_STALE to sectionStale,
                    SECTION_NO_RANGE to sectionNoRange,
                    SECTION_NO_GAUGE to sectionNoGauge,
                    SECTION_CLOSED to sectionClosed,
                    SECTION_RAPID_SELECTED to sectionRapidSelected,
                )

    const val ONE_WAY = "oneWay"

    const val MEDIA = "media"
    const val MEDIA_EXPANDED = "mediaExpanded"

    const val SECTIONS = "sections"
    const val SECTION_MEDIA = "sectionMedia"
    const val SECTION_MEDIA_EXPANDED = "sectionMediaExpanded"

    const val TRAIL = "trail"
    const val SNOWSHOE = "snowshoe"
    const val SNOWSHOE_EXPANDED = "snowshoeExpanded"
    const val CONDITIONS = "conditions"
    const val OFFICIAL_CLOSED = "officialClosed"
    const val STEWARDED = "stewarded"
    const val STEWARD_DISAGREES = "stewardDisagrees"
    const val TRAIL_EXPANDED = "trailExpanded"
    const val TRAIL_VARYING = "trailVarying"
    const val FILTERS = "filters"
    const val FILTERED = "filtered"
    const val NO_MATCHES = "noMatches"
    const val PROFILE = "profile"
    const val PROFILE_SELECTED = "profileSelected"
    const val PAVED_ROAD = "pavedRoad"
    const val PAVED_LONG_NAME = "pavedLongName"
    const val TRAIL_WITH_AMENITIES = "trailWithAmenities"
    const val TRAIL_AMENITY_SELECTED = "trailAmenitySelected"
    const val SECTION = "section"
    const val SECTION_LOW = "sectionLow"
    const val SECTION_STALE = "sectionStale"
    const val SECTION_NO_RANGE = "sectionNoRange"
    const val SECTION_NO_GAUGE = "sectionNoGauge"
    const val SECTION_CLOSED = "sectionClosed"
    const val SECTION_RAPID_SELECTED = "sectionRapidSelected"

    /** The keys of a whitewater section's samples, written in US units (segments/whitewater-sections). */
    val riverKeys: ImmutableSet<String> =
        persistentSetOf(SECTION, SECTION_LOW, SECTION_STALE, SECTION_NO_RANGE, SECTION_NO_GAUGE, SECTION_CLOSED, SECTION_RAPID_SELECTED)
}

private const val BURLINGTON_LAT = 44.4759
private const val BURLINGTON_LNG = -73.2121
