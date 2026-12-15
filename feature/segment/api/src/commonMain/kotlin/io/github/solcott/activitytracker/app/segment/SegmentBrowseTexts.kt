package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.browse.BrowseList
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.browse.BrowseSelection
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.browse.PlaceLineEnd
import io.github.solcott.activitytracker.app.browse.ValueParts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailSeason
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.location.SegmentDirection
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** What segment browse says (segments/segment-browse, dev/shared-display-text), chosen here for the shared and the native UI. */
@Suppress("TooManyFunctions") // Every line browse shows: its choices, its rows' names and details, and its messages.
object SegmentBrowseTexts {
    val searchLabel: AppText = AppText.named("segment_browse_search_label")

    /** The chip for every sport group. */
    val allSports: AppText = AppText.named("segment_browse_all_sports")

    /** A sport group's chip ("Ride"). */
    fun sport(sport: String): AppText = SegmentTexts.sportGroup(sport)

    /** One choice of the sport chip: a sport group's name, or All for every group (null). */
    fun sportChoice(sport: String?): AppText = sport?.let(::sport) ?: allSports

    /** A sport chip: a group's name ("Ride", "Snowmobile"), "Snow" for every group on snow, or All (null). */
    fun sportChip(sport: BrowseSport?): AppText =
        when (sport) {
            null -> allSports
            BrowseSport.SNOW -> AppText.named("segment_browse_sport_snow")
            else -> sport(sport.groups.single())
        }

    /** A kind of snow's chip ("Resort", "Backcountry", "Nordic", "Sled"), or All snow for all four (null). */
    fun snowChoice(snow: SnowKind?): AppText =
        when (snow) {
            null -> AppText.named("segment_browse_snow_all")
            SnowKind.RESORT -> AppText.named("segment_browse_snow_resort")
            SnowKind.BACKCOUNTRY -> AppText.named("segment_browse_snow_backcountry")
            SnowKind.NORDIC -> AppText.named("segment_browse_snow_nordic")
            SnowKind.SLED -> AppText.named("segment_browse_snow_sled")
        }

    /** A surface's chip ("Paved", "Mixed", "Unpaved"), or Any surface (null). */
    fun surfaceChoice(surface: SurfaceClass?): AppText =
        when (surface) {
            null -> AppText.named("segment_browse_surface_any")
            SurfaceClass.PAVED -> AppText.named("segment_browse_surface_paved")
            SurfaceClass.MIXED -> AppText.named("segment_browse_surface_mixed")
            SurfaceClass.UNPAVED -> AppText.named("segment_browse_surface_unpaved")
        }

    /** A name result's line under its name: its length and type ("1.2 mi · Ride"). */
    fun details(segment: SegmentView, units: UnitSystem): AppText = joined(segment, null, units)

    /**
     * A segment group's line under its name (segments/segment-groups): its length, its runs' types, and which ways each goes: Both ways,
     * one way only ("Uphill only"), or, for a mixed group, each wording after its sport groups ("Run, Hike both ways · Ride uphill only").
     * "5.40 mi · Ride, Run, Hike · Both ways".
     */
    fun details(group: SegmentGroupRow, units: UnitSystem): AppText = joined(group, null, units)

    /**
     * A row's line under its name: a trail or road's kind, length, sport groups and how many segment groups it holds ("Trail · 5.40 mi ·
     * Ride, Run, Hike · 3 segments"), or a segment group's line.
     */
    fun details(row: BrowseRow, units: UnitSystem): AppText = joined(row, null, units)

    /** An area row's line under its name: as [details], then how far its line comes to the map's centre ("… · 0.1 mi away"). */
    fun details(run: BrowsedRow, units: UnitSystem): AppText = joined(run.row, run.metersAway, units)

    /** A place row's muted line: an area row's details without the distance, which trails it ([awayParts]). */
    fun line(run: BrowsedRow, units: UnitSystem): AppText = details(run.row, units)

    /**
     * What ends a row's line (segments/segment-browse): the snowflake and "Winter only" when its served trail attributes give winter as
     * their only season (every member's, for a segment group); null for any other row. A snowshoe route says so on its Trail page's sign,
     * not here.
     */
    fun lineEnd(row: BrowseRow): PlaceLineEnd? = WINTER_ONLY.takeIf { winterOnly(row) }

    /** Whether [row]'s lines are open in winter alone: a trail's or road's own season, or every member's of a segment group. */
    fun winterOnly(row: BrowseRow): Boolean =
        when (row) {
            is BrowseRow.Path -> winterOnly(row.path.trail)
            is BrowseRow.Group -> row.group.members.all { winterOnly(it.trail) }
        }

    private fun winterOnly(trail: TrailAttributes?): Boolean = trail?.seasons?.distinct() == listOf(TrailSeason.WINTER)

    private val WINTER_ONLY = PlaceLineEnd(icon = "ac_unit", sfSymbol = "snowflake", text = AppText.named("trail_season_only_winter"))

    /** How far an area row is, value and unit apart, trailing its place row: "0.12" over "km away". */
    fun awayParts(metersAway: Int, units: UnitSystem): ValueParts = MapBrowseTexts.awayParts(metersAway, units)

    /** A row's name: a trail or road's, or a segment group's ([groupName]). */
    fun name(row: BrowseRow): AppText =
        when (row) {
            is BrowseRow.Path -> AppText.written(row.path.name)
            is BrowseRow.Group -> groupName(row.group)
        }

    /**
     * A trail or road's [sports] and which of them go it one way only (segments/segment-browse): "Ride · Downhill only" when every one goes
     * the same one way, else the others plain and then each one-way wording after its sport groups ("Run, Hike · Ride uphill only"); just
     * the sports when none does.
     */
    fun pathSports(path: PathView, sports: List<String>): AppText? = pathSportParts(path, sports).let(AppText::dotted)

    /** What a path is: "Trail", "Road" or a whitewater "Section". */
    fun kind(path: BrowseRow.Path): AppText =
        when {
            path.river -> RiverTexts.section
            path.road -> AppText.named("path_kind_road")
            else -> AppText.named("path_kind_trail")
        }

    /** What leads a row and its pinned card: a section's sea-glass swatch holding the river glyph, else the line's rating swatch. */
    fun mark(row: BrowseRow): BrowseMark =
        if ((row as? BrowseRow.Path)?.river == true) BrowseMark.Water(SpotGlyph.River) else BrowseMark.Line(row.rating)

    /**
     * A section's line (segments/segment-browse): "Section · 17.1 mi · Class III (IV) · Runnable now · 4 segments", its flow's word only
     * while it reads so, and no sport or one-way wording.
     */
    private fun sectionParts(row: BrowseRow.Path, units: UnitSystem): List<AppText> =
        listOfNotNull(
            kind(row),
            RiverTexts.length(row.path.lengthMeters, units),
            RiverTexts.classLine(row.path.trail),
            row.verdict?.let(RiverTexts::nowWord),
            AppText.count("path_segment_count", row.shownGroupCount),
        )

    /** [row]'s line in its parts, for a section or any other path. */
    internal fun pathParts(row: BrowseRow.Path, units: UnitSystem): List<AppText> =
        if (row.river) {
            sectionParts(row, units)
        } else {
            listOf(kind(row), StatText.distance(row.path.lengthMeters.toDouble(), units)) +
                pathSportParts(row.path, row.shownSports) +
                AppText.count("path_segment_count", row.shownGroupCount)
        }

    /**
     * A segment group's row's name (segments/segment-groups): its shown run's current name without the direction the segment importer adds,
     * and, when the row runs both ways, its one "→" read as "↔". A name that doesn't end in a direction is shown as it is.
     */
    fun groupName(group: SegmentGroupRow): AppText = AppText.written(SegmentGroupRow.displayName(group.shown.currentName, group.bothWays))

    /** What the list says in place of runs or results ([BrowseList.Names] and [BrowseList.Area] show those); null for those two. */
    fun message(list: BrowseList): AppText? =
        when (list) {
            BrowseList.Locating -> MapBrowseTexts.locating
            BrowseList.Nowhere -> AppText.named("segment_browse_nowhere")
            BrowseList.TooWide -> AppText.named("segment_browse_zoom_in")
            BrowseList.Names,
            BrowseList.Area -> null
        }

    /** Over the area's runs when it holds more than were read. */
    val capped: AppText = AppText.named("segment_browse_capped")

    /** The area has no runs. */
    val noneHere: AppText = AppText.named("segment_browse_none_here")

    /** No segment matches the searched name: here, when This area was searched, or anywhere. */
    fun noResults(state: SegmentBrowseState): AppText =
        AppText.named(
            if (state.browse.offersSearchEverywhere) "segment_browse_no_results_here" else "segment_browse_no_results",
            AppText.written(state.browse.nameQuery),
        )

    /** The Sport chip's label: "Sport" while every group is browsed, else the chosen sport ("Ride", "Snow"). */
    fun sportChipLabel(sport: BrowseSport?): AppText = sport?.let(::sportChip) ?: AppText.named("segment_browse_chip_sport")

    /** The second chip's label: "Surface" or "Snow type" at its first choice, else the choice; null where there's no second chip. */
    fun secondChipLabel(row: BrowseSecondRow, snow: SnowKind?, surface: SurfaceClass?): AppText? =
        when (row) {
            BrowseSecondRow.SURFACE -> surface?.let(::surfaceChoice) ?: AppText.named("segment_browse_chip_surface")
            BrowseSecondRow.SNOW -> snow?.let(::snowChoice) ?: AppText.named("segment_browse_chip_snow")
            BrowseSecondRow.NONE -> null
        }

    /** A filter chip as a screen reader names it: the filter, then its choice ("Sport: Ride"). */
    fun chipSpoken(filter: AppText, choice: AppText): AppText = AppText.named("map_browse_chip_spoken", filter, choice)

    /** The Sport filter's name. */
    val sportFilter: AppText = AppText.named("segment_browse_chip_sport")

    /** The second chip's filter name: "Surface" or "Snow type"; null where there's none. */
    fun secondFilter(row: BrowseSecondRow): AppText? =
        when (row) {
            BrowseSecondRow.SURFACE -> AppText.named("segment_browse_chip_surface")
            BrowseSecondRow.SNOW -> AppText.named("segment_browse_chip_snow")
            BrowseSecondRow.NONE -> null
        }

    /**
     * The card pinned over the list while [row] is selected (segments/segment-browse): what it is ("Trail · Ride", a segment group's sports
     * and ways), Length, Segments and, for an area row ([metersAway]), Away, and the Open label for its kind.
     */
    fun selection(row: BrowseRow, metersAway: Int?, units: UnitSystem): BrowseSelection {
        val (line, length, count, open) =
            when (row) {
                is BrowseRow.Path -> {
                    val count = row.shownGroupCount
                    // A section's card reads its row's line (segments/segment-browse).
                    val parts = if (row.river) sectionParts(row, units) else listOf(kind(row)) + pathSportParts(row.path, row.shownSports)
                    SelectionParts(
                        checkNotNull(AppText.dotted(parts)),
                        row.path.lengthMeters.toDouble(),
                        count,
                        when {
                            row.river -> "map_browse_open_section"
                            row.road -> "map_browse_open_road"
                            else -> "map_browse_open_trail"
                        },
                    )
                }
                is BrowseRow.Group -> {
                    val group = row.group
                    val types =
                        if (group.sports.size == 1) SegmentTexts.type(group.shown.record.sport, group.shown.record.kind, group.shown.track)
                        else AppText.joined(group.sports.map(SegmentTexts::sportGroup))
                    val parts =
                        if (group.ways.isEmpty()) listOfNotNull(types, BOTH_WAYS.takeIf { group.bothWays })
                        else sportsAndWays(group.ways, plainFirst = false) { types }
                    SelectionParts(
                        checkNotNull(AppText.dotted(parts)),
                        group.shown.distanceMeters.toDouble(),
                        group.members.size,
                        "map_browse_open_segment",
                    )
                }
            }
        val figures =
            listOfNotNull(
                MapBrowseTexts.lengthFigure(length, units),
                LabeledText(AppText.Plural("map_browse_figure_segments", count, persistentListOf()), AppText.whole(count)),
                metersAway?.let { MapBrowseTexts.awayFigure(it, units) },
            )
        return BrowseSelection(mark(row), name(row), line, figures.toImmutableList(), AppText.named(open))
    }
}

/** What a selection's card takes from its row, before its figures are made. */
private data class SelectionParts(val line: AppText, val length: Double, val count: Int, val open: String)

private fun joined(segment: SegmentView, metersAway: Int?, units: UnitSystem): AppText =
    joined(
        StatText.distance(segment.distanceMeters.toDouble(), units),
        SegmentTexts.type(segment.record.sport, segment.record.kind, segment.track),
        null,
        metersAway,
        units,
    )

private fun joined(row: BrowseRow, metersAway: Int?, units: UnitSystem): AppText =
    when (row) {
        is BrowseRow.Group -> joined(row.group, metersAway, units)
        is BrowseRow.Path -> {
            // With one sport group chosen, the row says what that group holds where the list knows it; else the whole path's, as served.
            val parts =
                SegmentBrowseTexts.pathParts(row, units) +
                    listOfNotNull(metersAway?.let { AppText.named("segment_browse_away", StatText.distance(it.toDouble(), units)) })
            checkNotNull(AppText.dotted(parts))
        }
    }

/** [SegmentBrowseTexts.pathSports] as the parts a line joins. */
internal fun pathSportParts(path: PathView, sports: List<String>): List<AppText> {
    val oneWays = path.oneWays.associate { it.sport to SegmentDirection.ofWord(it.direction) }
    val ways = sports.map { SportWay(it, oneWays[it], bothWays = false) }
    return sportsAndWays(ways, plainFirst = true) { AppText.joined(sports.map(SegmentTexts::sportGroup)) }
}

/**
 * [ways]' sport groups with how each goes, as the parts of a line: [types] then the wording once when they all go one way, or every phrase
 * in order joined as one part (both ways, then one way by direction, with the groups that say nothing first when [plainFirst], else last).
 * A one-way paddle group goes "Downstream only" whatever its line's direction (segments/segment-direction), after every other one way.
 */
private fun sportsAndWays(ways: List<SportWay>, plainFirst: Boolean, types: () -> AppText?): List<AppText> {
    val phrases = ways.groupBy { WayWording.of(it) }
    if (phrases.size <= 1) {
        val wording =
            when (val way = ways.firstOrNull()?.let(WayWording::of)) {
                null,
                WayWording.Plain -> null
                WayWording.Both -> AppText.named("segment_browse_both_ways")
                WayWording.Downstream -> RiverTexts.downstreamOnly
                is WayWording.OneWay -> AppText.named("segment_one_way_${way.direction.word}")
            }
        return listOfNotNull(types(), wording)
    }
    val plain = if (plainFirst) Int.MIN_VALUE else Int.MAX_VALUE
    val ordered =
        phrases.entries.sortedBy { (wording, _) ->
            when (wording) {
                WayWording.Both -> -1
                is WayWording.OneWay -> wording.direction.ordinal
                WayWording.Downstream -> SegmentDirection.entries.size
                WayWording.Plain -> plain
            }
        }
    val parts = ordered.map { (wording, phrase) ->
        val sports = checkNotNull(AppText.joined(phrase.map { SegmentTexts.sportGroup(it.sport) }))
        when (wording) {
            WayWording.Both -> AppText.named("segment_sports_both_ways", sports)
            is WayWording.OneWay -> AppText.named("segment_sports_one_way_${wording.direction.word}", sports)
            WayWording.Downstream -> RiverTexts.downstreamOnly(sports)
            WayWording.Plain -> sports
        }
    }
    return listOf(checkNotNull(AppText.dotted(parts)))
}

/** How a sport group's way is worded in a line: both ways, one way by its direction, downstream for paddle, or not at all. */
private sealed interface WayWording {
    data object Both : WayWording

    data object Downstream : WayWording

    data object Plain : WayWording

    data class OneWay(val direction: SegmentDirection) : WayWording

    companion object {
        fun of(way: SportWay): WayWording {
            val direction = way.direction
            return when {
                way.bothWays -> Both
                direction == null -> Plain
                way.sport == SegmentSportGroup.PADDLE -> Downstream
                else -> OneWay(direction)
            }
        }
    }
}

private fun joined(group: SegmentGroupRow, metersAway: Int?, units: UnitSystem): AppText {
    val shown = group.shown
    val length = StatText.distance(shown.distanceMeters.toDouble(), units)
    val types = {
        if (group.sports.size == 1) SegmentTexts.type(shown.record.sport, shown.record.kind, shown.track)
        else AppText.joined(group.sports.map(SegmentTexts::sportGroup))
    }
    // A name showing ↔ already says both ways, so a lone Both ways isn't said again (segments/segment-groups).
    fun said(way: AppText?) = way.takeUnless { it == BOTH_WAYS && '↔' in SegmentGroupRow.displayName(shown.currentName, group.bothWays) }
    // Rows built before ways were known: the sports, then Both ways when they go both ways.
    if (group.ways.isEmpty()) {
        return joined(length, types(), said(BOTH_WAYS.takeIf { group.bothWays }), metersAway, units)
    }
    // The sports then one wording, or, mixed, each wording after its sport groups, the groups that say nothing last.
    val parts = sportsAndWays(group.ways, plainFirst = false, types)
    return joined(length, parts.getOrNull(0), said(parts.getOrNull(1)), metersAway, units)
}

private val BOTH_WAYS = AppText.named("segment_browse_both_ways")

private fun joined(length: AppText, types: AppText?, bothWays: AppText?, metersAway: Int?, units: UnitSystem): AppText {
    val parts =
        listOfNotNull(
            length,
            types,
            bothWays,
            metersAway?.let { AppText.named("segment_browse_away", StatText.distance(it.toDouble(), units)) },
        )
    return checkNotNull(AppText.dotted(parts))
}
