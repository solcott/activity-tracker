// Westwater Canyon as a sample: its line, gauge, range, readings and rapids are the samples themselves.
@file:Suppress("MagicNumber")

package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.MapCameraRequest
import io.github.solcott.activitytracker.app.MapSegmentLine
import io.github.solcott.activitytracker.app.amenity.AmenityCard
import io.github.solcott.activitytracker.app.amenity.AmenityCards
import io.github.solcott.activitytracker.app.amenity.AmenityList
import io.github.solcott.activitytracker.app.amenity.AmenityPlace
import io.github.solcott.activitytracker.app.amenity.AmenitySamples
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.fakeEffort
import io.github.solcott.activitytracker.app.fixtures.fakePath
import io.github.solcott.activitytracker.app.fixtures.fakeSegment
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentBasic
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentRecord
import io.github.solcott.activitytracker.data.rivers.FlowUnits
import io.github.solcott.activitytracker.data.rivers.RiverVerdict
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetPathConditions
import io.github.solcott.activitytracker.lexicon.app.OfficialStatus
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.RiverTrend
import io.github.solcott.activitytracker.lexicon.app.RiverView
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone

/**
 * Westwater Canyon (segments/whitewater-sections): a 17.1 mi section of the Colorado, class III with a hardest rapid of IV, its USGS gauge
 * "Colorado River near CO-UT state line" (USGS-09163500) reading 4,860 cfs 25 minutes before [Fixed.NOW] and rising in its range of 1,500
 * to 12,000 cfs, its four segments, eleven rapids, put-in, take-out and portage, as the Trail page, a segment's page and browse take them.
 */
object RiverSamples {
    /** The section's line down the canyon, upstream to downstream. */
    const val LINE: String =
        """sdrmFvtyxSCfY~Aj_@vGnd@fOdh@fW|i@n^ti@xc@lg@hf@jc@te@|]|a@tWv[fQ`TjKbLnFdEhCj@~AOxBVpE`D~IrJtOnR`VhZl\z`@bb@de@pf@lf@hi@pd@bj@v_@xh@xXpe@zPv`@dIzZ~BlTFdNKvHbAtDlFlBtMbBtU|Cd]rG|b@vL`f@zR"""

    /** The gauge's monitoring location, as USGS ids it. */
    const val SITE: String = "USGS-09163500"

    /** The gauge's name, as USGS writes it. */
    const val GAUGE: String = "Colorado River near CO-UT state line"

    private fun lps(cfs: Int): Int = FlowUnits.cfsToLps(cfs.toDouble()).roundToInt()

    /** The gauge reading 4,860 cfs 25 minutes ago, rising, in a range of 1,500 to 12,000 cfs. */
    val runnable: RiverView =
        RiverView(
            usgsSite = SITE,
            gaugeName = GAUGE,
            runnableFromLps = lps(1_500),
            runnableToLps = lps(12_000),
            flowLps = lps(4_860),
            observedAt = Fixed.NOW - 25.minutes,
            trend = RiverTrend.RISING,
            rapidCount = 11,
        )

    /** The section's path view, its trail attributes class III with a hardest rapid of IV, reading [river]. */
    fun path(river: RiverView? = runnable): PathView =
        fakePath(
                "westwater",
                name = "Westwater Canyon",
                kind = PathKind.RIVER,
                lengthMeters = AmenitySamples.SECTION_METERS.toLong(),
                sports = listOf(SegmentSportGroup.PADDLE),
                groupCount = 4,
            )
            .copy(lines = listOf(LINE), trail = TrailAttributes(whitewaterClass = 3, whitewaterHardest = 4), river = river)

    private val points = SegmentGeometry.decodePolyline(LINE).orEmpty().toImmutableList()

    /** The section's four segments, one-way downstream, each a quarter of its line. */
    val segments: ImmutableList<SegmentView> =
        listOf("Ranger Station to Marble Canyon", "Marble Canyon to Wild Horse", "Wild Horse to Skull", "Skull to Cisco Landing")
            .mapIndexed { i, name ->
                val from = points.size * i / 4
                val to = (points.size * (i + 1) / 4).coerceAtMost(points.lastIndex)
                fakeSegment(
                        "3kwestwater$i",
                        record =
                            fakeSegmentRecord(
                                name,
                                sport = SegmentSportGroup.PADDLE,
                                line = SegmentGeometry.encodePolyline(points.subList(from, to + 1)),
                                source = SegmentSource.OSM,
                                license = "ODbL-1.0",
                            ),
                        distanceMeters = (AmenitySamples.SECTION_METERS / 4).toLong(),
                    )
                    .copy(
                        oneWay = true,
                        trail = TrailAttributes(whitewaterClass = if (i == 2) 3 else 2, whitewaterHardest = if (i == 2) 4 else 3),
                    )
            }
            .toImmutableList()

    /** The section's terrain profile: falling 154 ft (47 m) along its length, so its gradient reads 9 ft/mi. */
    private val profile: PathProfile
        get() {
            val count = 60
            val heights = (0 until count).map { i -> (13_100 - 470.0 * i / (count - 1)).roundToInt() }
            return checkNotNull(
                PathProfile.of(
                    GetPath.PathProfile(
                        pieces = listOf(GetPath.PieceProfile(piece = 0, heights = heights, lengthMeters = SECTION_METERS, maxGrade = 12)),
                        gain = 0,
                        loss = 47,
                        spans = emptyList(),
                    ),
                    listOf(LINE),
                ),
            )
        }

    private const val SECTION_METERS: Long = 27_520

    private fun content(river: RiverView?, status: OfficialStatus? = null): PathContent {
        val groups = segments.map { SegmentGroupRow.groupOf(listOf(it)) }.toImmutableList()
        return PathContent(
            path(river).copy(officialStatus = status),
            groups,
            SegmentCredit.OpenStreetMap("ODbL-1.0"),
            profile = profile,
        )
    }

    /** The section's rapids and access as their two cards' rows, in order down the river, in US units. */
    private val cards: AmenityCards
        get() =
            AmenityCards.of(
                AmenitySamples.rows(
                    AmenitySamples.river(LINE),
                    AmenityPlace.Trail,
                    AmenitySamples.SECTION_METERS,
                    UnitSystem.Imperial,
                ),
            )

    /** "Rapids · 11", folded to five, or with [selected] open (Skull, shown with every row). */
    fun rapids(selected: String? = null): AmenityList = AmenitySamples.list(AmenityCard.Rapids, cards.rapids, selected)

    /** "Along the way · 3": the put-in, the portage and the take-out. */
    fun along(): AmenityList = AmenitySamples.list(AmenityCard.AlongTheWay, cards.along)

    private fun page(content: PathContent, conditions: PathConditionsCard? = null, selected: String? = null): PathState {
        val path = content.path
        return PathState(
            content = ContentStates.loaded(content),
            units = UnitSystem.Imperial,
            mapLines =
                (listOfNotNull(path?.let { MapSegmentLine(it.uri.value, LINE, lift = true, downstream = true) }) +
                        content.groups.map { MapSegmentLine(it.shown.uri.value, it.shown.record.line) })
                    .toImmutableList(),
            camera = MapCameraRequest(1, WESTWATER_LAT, WESTWATER_LNG),
            profileBase = content.profile?.chart(UnitSystem.Imperial),
            profileChart = content.profile?.chart(UnitSystem.Imperial),
            conditions = conditions,
            amenities = along(),
            rapids = rapids(selected),
        )
    }

    /** Westwater Canyon, runnable and rising: the flow leads Conditions, then Rapids · 11 and Along the way · 3. */
    val section: PathState
        get() = page(content(runnable))

    /** Reading 1,120 cfs 20 minutes ago and falling, below its range: Low, the marker left of the range. */
    val sectionLow: PathState
        get() = page(content(runnable.copy(flowLps = lps(1_120), observedAt = Fixed.NOW - 20.minutes, trend = RiverTrend.FALLING)))

    /** Its last reading 7 hours old: the figure muted, "Last reading 7 hours ago · USGS gauge · …", no word, trend or bar. */
    val sectionStale: PathState
        get() = page(content(runnable.copy(observedAt = Fixed.NOW - 7.hours)))

    /** A gauge the mapping gives no range: the figure and Steady, no word or bar. */
    val sectionNoRange: PathState
        get() = page(content(runnable.copy(runnableFromLps = null, runnableToLps = null, trend = RiverTrend.STEADY)))

    /** A section the mapping links to no gauge, served with its rapid count alone: "No flow gauge for this section." */
    val sectionNoGauge: PathState
        get() = page(content(RiverView(rapidCount = 11)))

    /** Closed by the BLM's river office: its official status leads the card, then the flow. */
    val sectionClosed: PathState
        get() {
            val closed =
                OfficialStatus(
                    OfficialTrailState.CLOSED,
                    since = Fixed.NOW - 2.hours,
                    checkedAt = Fixed.NOW - 15.minutes,
                    source = "BLM Moab",
                )
            val card =
                PathConditionsTexts.card(
                    GetPathConditions.Output(segments = emptyList(), segmentCount = 0, photoCount = 0),
                    Fixed.NOW,
                    TimeZone.UTC,
                    closed,
                )
            return page(content(runnable, closed), conditions = card)
        }

    /** Skull tapped on the map: the Rapids card showing every row, Skull open with its description and no Directions. */
    val sectionRapidSelected: PathState
        get() = page(content(runnable), selected = AmenitySamples.SKULL_ID)

    /** The third segment, Wild Horse to Skull: 4 mi from 6.7 mi down, Funnel Falls 1.2 mi in and Skull 1.9 mi in. */
    private val canyonSegment: SegmentView
        get() {
            // The stretch of the line from 6.7 to 10.7 mi down, as the rapids are placed along it.
            val from = (points.lastIndex * 6.7 * METERS_PER_MILE / SECTION_METERS).roundToInt()
            val to = (points.lastIndex * 10.7 * METERS_PER_MILE / SECTION_METERS).roundToInt()
            val line = SegmentGeometry.encodePolyline(points.subList(from, to + 1))
            return segments[2].copy(
                record = segments[2].record.copy(line = line),
                distanceMeters = (4 * METERS_PER_MILE).toLong(),
                paths = listOf(path().uri),
            )
        }

    /** A river segment's page: the Rapids card with Funnel Falls and Skull after the profile, then Along the way with the portage. */
    val riverSegment: SegmentState
        get() {
            val start = (6.7 * METERS_PER_MILE).roundToInt()
            val stretch =
                AmenityCards.of(
                    AmenitySamples.rows(
                        AmenitySamples.riverStretch(LINE, start, start + (4 * METERS_PER_MILE).roundToInt()),
                        AmenityPlace.Segment,
                        4 * METERS_PER_MILE,
                        UnitSystem.Imperial,
                    ),
                )
            val segment = canyonSegment
            return SegmentState(
                content = ContentStates.loaded(segment),
                polyline = segment.record.line,
                efforts = persistentListOf(fakeEffort(fakeSegmentBasic(segment), best = true)),
                starred = false,
                credit = SegmentCredit.OpenStreetMap("ODbL-1.0"),
                rapids = AmenitySamples.list(AmenityCard.Rapids, stretch.rapids),
                amenities = AmenitySamples.list(AmenityCard.AlongTheWay, stretch.along),
            )
        }

    /** Westwater Canyon as browse lists it: "Section · 17.1 mi · Class III (IV) · Runnable now · 4 segments". */
    val sectionRow: BrowseRow.Path
        get() =
            BrowseRow.Path(
                path(),
                segments.map { SegmentGroupRow.groupOf(listOf(it)) }.toImmutableList(),
                verdict = RiverVerdict.Runnable,
            )

    private const val METERS_PER_MILE = 1_609.344

    /** The canyon's put-in, where the samples' map is centred. */
    const val WESTWATER_LAT = 39.0921
    const val WESTWATER_LNG = -109.1002
}
