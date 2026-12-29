package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import dev.zacsweers.metro.AppScope
import io.github.solcott.activitytracker.app.MapCameraRequest
import io.github.solcott.activitytracker.app.MapSegmentLine
import io.github.solcott.activitytracker.app.MapViewport
import io.github.solcott.activitytracker.app.SegmentsMap
import io.github.solcott.activitytracker.app.amenity.AmenityList
import io.github.solcott.activitytracker.app.amenity.AmenityMark
import io.github.solcott.activitytracker.app.chart.LineChart
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.StatusMark
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.OfficialPhotoView
import io.github.solcott.activitytracker.lexicon.app.OfficialTextView
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.closed
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.ContentState
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

/**
 * The Trail page (segments/path-page): a trail or road, its line, and every segment on it the athlete may find, one row per segment group.
 * [sport], a `SegmentSportGroup` value, is the browse filter it was opened with.
 */
@CircuitSerializable(SessionScope::class) data class PathScreen(val uri: String, val sport: String? = null) : Screen

/**
 * A trail shared with someone who isn't signed in (segments/signed-out-segment-pages): the same [PathState] as [PathScreen], read without
 * an account, with no line of the viewer's. Only the web's signed-out shell opens it.
 */
@CircuitSerializable(AppScope::class) data class SharedPathScreen(val uri: String) : Screen

/**
 * The Trail page's content: the path, its segment groups, longest first, its data's [credit] and the [otherCredits] of pieces from other
 * sources, and [sectioned], the groups as the list shows them when the path has sections (sections holding two or more of them, and the
 * rest); empty when it has none; and its terrain [profile].
 */
@Immutable
data class PathContent(
    val path: PathView? = null,
    val groups: ImmutableList<SegmentGroupRow> = persistentListOf(),
    val credit: SegmentCredit? = null,
    val sectioned: ImmutableList<PathListItem> = persistentListOf(),
    /** The path's terrain profile (segments/path-profile), null when the AppView sent none. */
    val profile: PathProfile? = null,
    /** Each listed segment's leaderboard leader and the viewer's place (segments/path-page); a segment with none isn't in it. */
    val leaders: ImmutableList<GetPath.SegmentLeader> = persistentListOf(),
    /** The credits of its line's pieces from other sources than its own (segments/path-page), each once and none equal to [credit]. */
    val otherCredits: ImmutableList<SegmentCredit> = persistentListOf(),
) {
    /** [group]'s shown segment's leader, or null when its board has none (a lift, a proposed segment, no one on it). */
    fun leaderOf(group: SegmentGroupRow): GetPath.SegmentLeader? = leaders.firstOrNull { it.segment == group.shown.uri }

    /** What the list shows, in order: [sectioned], or each of [groups] as a row when there are no sections. Worked out once. */
    val items: ImmutableList<PathListItem> = sectioned.ifEmpty { groups.map { PathListItem.Group(it) }.toImmutableList() }

    /** The sections among [items]. */
    val sections: ImmutableList<PathListItem.Section> = items.filterIsInstance<PathListItem.Section>().toImmutableList()
}

/** One entry of the Trail page's list (segments/path-page): a segment group's row, or a section of rows. */
@Immutable
sealed interface PathListItem {
    /** What the list keys the item by: the row's segment group, or the section's name. */
    val key: String

    /** A segment group in no section, or alone in its section. */
    @Immutable
    data class Group(val group: SegmentGroupRow) : PathListItem {
        override val key: String
            get() = group.shown.uri.value
    }

    /**
     * A section of the path's trail family holding [rows], longest first. [summary] gathers every row's members, the longest row's first,
     * so it reads like a segment group's row: its longest length, its sport groups and which ways they go. [photo] and [officialText] are
     * the land manager's, from the trail folded into it (segments/path-media); null for none.
     */
    @Immutable
    data class Section(
        val name: String,
        val rows: ImmutableList<SegmentGroupRow>,
        val summary: SegmentGroupRow,
        val officialText: OfficialTextView? = null,
        val photo: OfficialPhotoView? = null,
    ) : PathListItem {
        override val key: String
            get() = "section:$name"

        /** Whether it has a photo or a description, so it stays a section even holding one row (segments/path-page). */
        val hasMedia: Boolean
            get() = officialText != null || photo != null

        /** [officialText]'s paragraphs, in order; empty without one. */
        val paragraphs: List<String>
            get() = officialText?.let(PathMediaTexts::paragraphs).orEmpty()

        /** The line under its photo, crediting its description too when they share a source; null without a photo. */
        val photoCredit: CreditLine?
            get() = PathMediaTexts.photoCredit(photo, officialText)

        /** The line after its description; null without one, or when [photoCredit] credits both. */
        val descriptionCredit: CreditLine?
            get() = PathMediaTexts.descriptionCredit(officialText, photo)

        /** What its photo's button reads as; null without a photo. */
        val photoLabel: AppText?
            get() = photo?.let { PathMediaTexts.photoLabel(it, name) }

        /** Its rows' shown segments, by URI, as the map holds their lines. */
        val lineUris: Set<String>
            get() = rows.mapTo(mutableSetOf()) { it.shown.uri.value }
    }
}

@Immutable
@Suppress("TooManyFunctions") // The rules both UIs ask of the page: its selection, sections and filters, each once.
data class PathState(
    /** The path and its segment groups (ui/content-loading), before the search and filters. */
    val content: ContentState<PathContent>,
    /** Only segments of this `SegmentSportGroup`, or every group when null. */
    val sport: String? = null,
    /** [content] as the search and filters leave it (segments/path-filters); null while they leave it whole. */
    val filtered: PathContent? = null,
    /** The search field, which the presenter owns. */
    val query: TextFieldState = textFieldStateOf(""),
    /** The filter and sort choices. */
    val filter: PathFilter = PathFilter(),
    /** What the chips offer. */
    val options: PathFilterOptions = PathFilterOptions(),
    /** The athlete's units, which the length bands are named in. */
    val units: UnitSystem = UnitSystem.Metric,
    /** The lines the map draws: the path's, muted under them, and each segment group's shown segment. */
    val mapLines: ImmutableList<MapSegmentLine> = persistentListOf(),
    /** The segment group tapped on the map or in the list, by its shown segment, marked in the list. */
    val selected: AtUri? = null,
    /** Where the map should move: the whole path when loaded, or a selected row's line; a new [MapCameraRequest.id] moves it once. */
    val camera: MapCameraRequest? = null,
    /** The names of the sections collapsed; every section starts expanded. */
    val collapsed: ImmutableSet<String> = persistentSetOf(),
    /** Whether the Trail details cards show under their folded line (segments/trail-attributes); every visit starts folded. */
    val detailsExpanded: Boolean = false,
    /** The terrain profile's chart in [units] with no stretches marked (segments/path-profile); null without a profile. */
    val profileBase: LineChart? = null,
    /** [profileBase] with the listed rows' stretches marked and the selected one's shaded. */
    val profileChart: LineChart? = null,
    /** The trail's conditions rolled up from its segments (segments/trail-reports); null while none of them has reports or photos. */
    val conditions: PathConditionsCard? = null,
    /** Whether the official description shows whole rather than folded to 4 lines (segments/path-media); every visit starts folded. */
    val descriptionExpanded: Boolean = false,
    /** The names of the sections whose description shows whole rather than folded to 3 lines; every visit starts folded. */
    val sectionTextsExpanded: ImmutableSet<String> = persistentSetOf(),
    /**
     * What's along the path (places/amenities), in order from its start: the Along the way card after the description and before Trail
     * details, and the map's amenity marks, sharing the page's selection with the segment rows (selecting one clears [selected]). Null with
     * none, and while they load or when they failed, which shows no card and no error. The page's [camera] frames a selected mark.
     */
    val amenities: AmenityList? = null,
    /**
     * A race organizer's line under the name, between the land manager's and the steward's (segments/trail-updates), worded at the
     * presenter's clock; null when none says anything here, which on a trail the AppView doesn't serve yet.
     */
    val raceOrganizer: StewardLine? = null,
    /**
     * A section's rapids in order down the river (segments/path-page): the Rapids card before Along the way and the map's class marks,
     * sharing the page's one selection with [amenities] and the segment rows. Null with none, and on every other path.
     */
    val rapids: AmenityList? = null,
    /** The trail's link Share hands on (ui/share-link), for every viewer; null until it loads, or when the build has no link host. */
    val shareLink: String? = null,
    /**
     * Set when the page is shared with someone who isn't signed in (segments/signed-out-segment-pages), naming the trail for its sign-in
     * card: rows keep their leaders with no "You:" line. Null for a signed-in viewer.
     */
    val signedOut: SignedOutViewer? = null,
    val eventSink: (PathEvent) -> Unit = {},
) : CircuitUiState {
    /** A row says the viewer's own time ("You:"): never on a trail shared signed out, which has no viewer. */
    val showsOwnPlace: Boolean
        get() = signedOut == null

    /** What the list and map show: [filtered], or all of [content] while nothing narrows it. */
    val shown: PathContent
        get() = filtered ?: content.data

    /** The path, once loaded. */
    val path: PathView?
        get() = content.data.path

    /** "Looked after by Draper Trail Alliance" under the name, for a stewarded trail (segments/trail-updates); null for none. */
    val steward: StewardLine?
        get() = path?.stewardship?.let(TrailStewardTexts::line)

    /** "Managed by Salt Lake County" under the name, for a trail within a land manager's jurisdiction (clubs/organization-accounts). */
    val landManager: StewardLine?
        get() = path?.landManager?.let(TrailStewardTexts::landManagerLine)

    /** The lines under the sign, in order: the land manager, the race organizer, then the steward (segments/trail-updates). */
    val stewardLines: ImmutableList<StewardLine>
        get() = listOfNotNull(landManager, raceOrganizer, steward).toImmutableList()

    /** The path's terrain profile, once loaded; null when it has none (segments/path-profile). */
    val profile: PathProfile?
        get() = content.data.profile

    /**
     * The path's sign in [units] (segments/path-page, ui/card-pages): its look by its surface and kind, its kicker, name, official status,
     * the levels of its listed segments, easiest first, and its figures; null before it loads.
     */
    fun sign(units: UnitSystem): PlaceSign? = path?.let { p ->
        val rows =
            content.data.items.flatMap { item ->
                when (item) {
                    is PathListItem.Group -> listOf(item.group)
                    is PathListItem.Section -> item.rows
                }
            }
        val status = p.officialStatus?.let { StatusMark.trail(it.closed) }
        if (p.kind == PathKind.RIVER) {
            // A section's water sign with current lines, its class tile and its own figures (segments/path-page).
            val rapids = p.river?.rapidCount ?: this.rapids?.total
            PlaceSign(
                look = PlaceSignLook.River,
                kicker = RiverTexts.kicker,
                name = p.name,
                status = status,
                figures =
                    RiverTexts.signFigures(p.lengthMeters, profile?.lossMeters?.toDouble(), profile?.gainMeters?.toDouble(), rapids, units)
                        .toImmutableList(),
                riverClass = RiverTexts.signClass(p.trail),
            )
        } else {
            PlaceSign(
                look = PlaceSignLook.of(p.trail, road = p.kind == PathKind.ROAD),
                kicker = PathTexts.signKicker(p),
                name = p.name,
                status = status,
                ratings = rows.mapNotNull { it.rating }.distinct().sorted().map(::SignRating).toImmutableList(),
                figures = PathTexts.signFigures(p, conditions?.segments?.count { it.closed } ?: 0, units).toImmutableList(),
            )
        }
    }

    /** Whether the path is a whitewater section (segments/whitewater-sections), which leads its Conditions card with its flow. */
    val isRiver: Boolean
        get() = path?.kind == PathKind.RIVER

    /** The details' heading: "Section details" on a river section, else "Trail details". */
    val trailTitle: AppText
        get() = TrailTexts.title(river = isRiver)

    /**
     * A section's flow at [now] in [units] for the head of its Conditions card (segments/path-page): its word, figure, trend, range bar and
     * gauge line, or "No flow gauge for this section."; null on any other path. The UI passes the clock it reads, so "25 min ago" follows
     * the device's.
     */
    fun flow(now: Instant, units: UnitSystem): RiverFlowBlock? = path?.takeIf { isRiver }?.let { RiverTexts.block(it.river, now, units) }

    /** Whether the page shows its Conditions card: with reports, a status or a steward's word, and always on a section, for its flow. */
    val showsConditions: Boolean
        get() = conditions != null || isRiver

    /** Every amenity mark the map draws: the rapids' numerals and what's along the way, sharing one selection. */
    val amenityMarks: ImmutableList<AmenityMark>
        get() = (rapids?.marks.orEmpty() + amenities?.marks.orEmpty()).toImmutableList()

    /** A tap on the map's mark [id]: opens its row in the Rapids card or Along the way, whichever holds it. */
    fun selectMark(id: String) {
        val list = listOfNotNull(rapids, amenities).firstOrNull { list -> list.rows.any { it.id == id } } ?: return
        list.eventSink(list.markEvent(id))
    }

    /** The line under the path's name in [units], with the trail's climb and descent when it has a profile. */
    fun summary(units: UnitSystem): AppText? = path?.let { PathTexts.summary(it, units, profile) }

    /**
     * How much the trail climbs and descends in [units], beside the profile's heading ("2,969 ft up · 2,959 ft down"); null with no
     * profile.
     */
    fun climb(units: UnitSystem): AppText? = profile?.let { AppText.dotted(PathProfileTexts.climb(it, units)) }

    /** The profile's heading over its chart. */
    val profileTitle: AppText
        get() = AppText.named("path_profile_title")

    /** [profileChart] with [hovered]'s stretch shaded instead (a row's shown segment under the pointer), or as it is when none is. */
    fun profileChart(hovered: String?): LineChart? {
        val base = profileBase ?: return profileChart
        val listed = hovered?.takeIf { uri -> groups.any { it.shown.uri.value == uri } }
        return listed?.let { profile?.marked(base, groups, it, units) } ?: profileChart
    }

    /** Where on the trail the map marks for a profile readout at [x] along the chart; null without one or outside every piece. */
    fun profilePoint(x: Double?): GeoPoint? = x?.let { profile?.pointAt(it, units) }

    /** The land manager's photo of the trail (segments/path-media); null for none. */
    val photo: OfficialPhotoView?
        get() = path?.photo

    /**
     * The land manager's description of the trail (segments/path-media); null for none. Not `description`, which Swift export leaves out.
     */
    val officialText: OfficialTextView?
        get() = path?.description

    /** [officialText]'s paragraphs, in order; empty without one. */
    val paragraphs: List<String>
        get() = officialText?.let(PathMediaTexts::paragraphs).orEmpty()

    /** The line under the photo, crediting the description too when they share a source; null without a photo. */
    val photoCredit: CreditLine?
        get() = PathMediaTexts.photoCredit(path)

    /** The line after the description; null without one, or when [photoCredit] credits both. */
    val descriptionCredit: CreditLine?
        get() = PathMediaTexts.descriptionCredit(path)

    /** What the photo's button reads as; null without a photo. */
    val photoLabel: AppText?
        get() = path?.let { p -> p.photo?.let { PathMediaTexts.photoLabel(it, p.name) } }

    /** Who to credit for the path's line, as a segment page credits its line. */
    val credit: SegmentCredit?
        get() = content.data.credit

    /** Every credit the sheet ends with, in order: [credit], then the other sources' (segments/path-page). Swift reads it as an array. */
    val credits: List<SegmentCredit>
        get() = listOfNotNull(content.data.credit) + content.data.otherCredits

    /** The segment groups listed: of [sport] when one is chosen, as the search and filters leave them. Swift reads it as an array. */
    val groups: List<SegmentGroupRow>
        get() = shown.groups.toList()

    /**
     * The Trail details rows (segments/trail-attributes): every difficulty scale the served `trail` holds; empty when the AppView sent
     * none, so the section is left out.
     */
    fun trailDetails(): List<TrailDetail> = TrailTexts.rows(path?.trail, sport = null)

    /** [trailDetails] in their cards, every scale shown; empty when the AppView sent no `trail`. */
    fun trailGroups(): List<TrailDetailGroup> = TrailContributionTexts.pathGroups(path, pathSegments)

    /** The folded Trail details line; null when there's nothing in it (the control still shows while [offersDetails]). */
    fun detailsSummary(): AppText? = TrailContributionTexts.pathSummary(path, pathSegments)

    /** The event opening the segment [uri] a Trail details row lists as varying, for Swift, which builds no `AtUri`. */
    fun openSegmentEvent(uri: String): PathEvent = PathEvent.Open(io.github.solcott.activitytracker.lexicon.AtUri(uri))

    /** Every segment the page lists, before the search and filters: riders' values on them vary its details (segments/trail-attributes). */
    private val pathSegments: List<SegmentView>
        get() = content.data.groups.flatMap { it.members }

    /** Whether the Trail details line and its control show: the AppView sent a `trail` with anything in it. */
    val offersDetails: Boolean
        get() = trailGroups().isNotEmpty()

    /** Whether the search field shows. */
    val searchable: Boolean
        get() = options.searchable

    /** The sport chips: All sports, then each group; empty when the chips don't show. A copy, for Swift. */
    val sportOptions: List<SportOption>
        get() = if (options.sports.isEmpty()) emptyList() else (listOf(null) + options.sports).map(::SportOption)

    /** The difficulty choices; empty when the filter doesn't show. */
    val levels: List<LevelOption>
        get() = options.levels.toList()

    /** The direction choices; empty when the filter doesn't show. */
    val ways: List<WayChoice>
        get() = options.ways.toList()

    /** The length choices; empty when the filter doesn't show. */
    val lengths: List<LengthOption>
        get() = options.lengths.toList()

    /** The sort choices, Longest first. */
    val sorts: List<SortOption>
        get() = PathFilter.sorts.toList()

    /** Whether any filter is chosen (the iOS menu's filled icon). */
    val filtersActive: Boolean
        get() = filter.active

    fun isChosen(sport: SportOption): Boolean = sport.sport == this.sport

    fun isChosen(level: LevelOption): Boolean = level.rating in filter.levels

    fun isChosen(way: WayChoice): Boolean = way in filter.ways

    fun isChosen(length: LengthOption): Boolean = length.band in filter.lengths

    fun isChosen(sort: SortOption): Boolean = sort.sort == filter.sort

    /** The chosen sort. */
    val sortChoice: SortOption
        get() = SortOption(filter.sort)

    /** The difficulty chip: "Difficulty", the level chosen ("Intermediate"), or the first and how many more ("Intermediate +1"). */
    val difficultyLabel: AppText
        get() = PathTexts.filterChip(PathTexts.difficulty, levels.filter { isChosen(it) }.map(PathTexts::level))

    /** The direction chip, as [difficultyLabel] ("Downhill only"). */
    val directionLabel: AppText
        get() = PathTexts.filterChip(PathTexts.direction, ways.filter { isChosen(it) }.map(PathTexts::way))

    /** The length chip, as [difficultyLabel] ("1–3 mi"). */
    val lengthLabel: AppText
        get() = PathTexts.filterChip(PathTexts.length, lengths.filter { isChosen(it) }.map(::lengthText))

    /** What the sort chip, its icon and the chosen sort, reads as to assistive technology: "Sort: Longest". */
    val sortLabel: AppText
        get() = PathTexts.sortChip(sortChoice)

    /** [option]'s name, in the athlete's units. */
    fun lengthText(option: LengthOption): AppText = PathTexts.length(option, units)

    fun sportEvent(sport: SportOption): PathEvent = PathEvent.SportChanged(sport.sport)

    fun levelEvent(level: LevelOption): PathEvent = PathEvent.ToggleLevel(level)

    fun wayEvent(way: WayChoice): PathEvent = PathEvent.ToggleWay(way)

    fun lengthEvent(length: LengthOption): PathEvent = PathEvent.ToggleLength(length)

    fun sortEvent(sort: SortOption): PathEvent = PathEvent.SortChanged(sort)

    /** Whether the search and filters leave nothing of a path that has segments to list. */
    val noMatches: Boolean
        get() = !empty && content.data.path != null && shown.groups.isEmpty()

    /**
     * What the list holds, in order: sections and the rows in none. Swift reads it as an array, empty or not: a copy, since the immutable
     * library's shared empty list stops the iOS app when read through a `List`.
     */
    val items: List<PathListItem>
        get() = shown.items.toList()

    /** The sections listed, a copy as [items] is. */
    val sections: List<PathListItem.Section>
        get() = shown.sections.toList()

    /** Whether [section]'s rows are shown. */
    fun isExpanded(section: PathListItem.Section): Boolean = section.name !in collapsed

    /** Whether [section]'s description shows whole (segments/path-media). */
    fun isTextExpanded(section: PathListItem.Section): Boolean = section.name in sectionTextsExpanded

    /** The event [section]'s More or Less control sends. */
    fun toggleTextEvent(section: PathListItem.Section): PathEvent = PathEvent.ToggleSectionDescription(section.name)

    /** The event a tap on [section]'s photo sends. */
    fun openPhotoEvent(section: PathListItem.Section): PathEvent = PathEvent.OpenSectionPhoto(section.name)

    /** Whether the list offers to expand or collapse every section at once: with two or more sections. */
    val offersAllSections: Boolean
        get() = sections.size >= 2

    /** Whether every section is expanded, so the all-sections control collapses them; else it expands them. */
    val allSectionsExpanded: Boolean
        get() = sections.none { it.name in collapsed }

    /** The event for the all-sections control. */
    val allSectionsEvent: PathEvent
        get() = PathEvent.SetAllSections(expanded = !allSectionsExpanded)

    /** The event for a tap on [section]'s row. */
    fun toggleEvent(section: PathListItem.Section): PathEvent = PathEvent.ToggleSection(section.name)

    /** Whether there's nothing to list once loaded. */
    val empty: Boolean
        get() = content.data.path != null && content.data.groups.isEmpty()

    /** The map's lines with the selected group highlighted. */
    val segmentsMap: SegmentsMap
        get() = SegmentsMap.of(mapLines, selected?.value)

    /** The URIs of the map's lines its riders say are closed (segments/trail-reports), which the map labels Closed. A copy, for Swift. */
    val closedUris: List<String>
        get() = mapLines.filter { it.closed }.map { it.uri }

    /** [segmentsMap] with [hovered], a row or line under the pointer (a UI's own state), highlighted too. */
    fun segmentsMap(hovered: String?): SegmentsMap = SegmentsMap.of(mapLines, selected?.value, hovered)

    /** Whether [group]'s row is the one selected. */
    fun isSelected(group: SegmentGroupRow): Boolean = group.shown.uri == selected

    /** [group]'s leader at its row's end (segments/path-page), for both UIs; null when its board has none. */
    fun leaderOf(group: SegmentGroupRow): GetPath.SegmentLeader? = content.data.leaderOf(group)

    /** The event for a tap on the map that found [uri] (a line's URI as the map holds it), or none. */
    fun selectEvent(uri: String?): PathEvent = PathEvent.Select(uri?.let(::AtUri))

    /** The event for a tap on [group]'s row on a touch screen: it selects the row, or opens it when it's selected. */
    fun tapRowEvent(group: SegmentGroupRow): PathEvent = PathEvent.TapRow(group.shown.uri)

    /** The event for a click on [group]'s row with a pointer: opens it. */
    fun openEvent(group: SegmentGroupRow): PathEvent = PathEvent.Open(group.shown.uri)
}

sealed interface PathEvent {
    data object Back : PathEvent

    /** The sign-in card on a trail shared signed out: the front page, saying [reason], on Create an account when [createAccount]. */
    data class AskSignIn(val reason: SignInReason, val createAccount: Boolean = false) : PathEvent

    data object Retry : PathEvent

    /** The map stopped moving and shows [viewport]. */
    data class ViewportChanged(val viewport: MapViewport) : PathEvent

    /** A tap on a segment's line on the map, or null for a tap away from every line. */
    data class Select(val uri: AtUri?) : PathEvent

    /** A tap on a row on a touch screen: opens it when selected, else selects it, moving the map to show its line when off screen. */
    data class TapRow(val uri: AtUri) : PathEvent

    /** Opens a segment group's page: a click on its row, or a tap on the selected one. */
    data class Open(val uri: AtUri) : PathEvent

    /** A sport chip: lists [sport]'s segments, or every group's for null. */
    data class SportChanged(val sport: String?) : PathEvent

    /** Chooses a difficulty level, or unchooses it. */
    data class ToggleLevel(val level: LevelOption) : PathEvent

    /** Chooses a direction, or unchooses it. */
    data class ToggleWay(val way: WayChoice) : PathEvent

    /** Chooses a length band, or unchooses it. */
    data class ToggleLength(val length: LengthOption) : PathEvent

    data class SortChanged(val sort: SortOption) : PathEvent

    /** Clears the search and every filter; the sport and sort stay. */
    data object ClearFilters : PathEvent

    /** A tap on a section's row: collapses it when expanded, else expands it. */
    data class ToggleSection(val name: String) : PathEvent

    /** Expands every section, or collapses every one. */
    data class SetAllSections(val expanded: Boolean) : PathEvent

    /** A tap on the Trail details control: unfolds the cards, or folds them. */
    data object ToggleDetails : PathEvent

    /** Opens photo [index] (from 0) of the Conditions card's strip in the viewer (segments/trail-reports). */
    data class OpenPhoto(val index: Int) : PathEvent

    /** Opens the trail's photos at its official photo, which leads them (segments/path-media). */
    data object OpenOfficialPhoto : PathEvent

    /** A tap on the description's More or Less control: shows it whole, or folds it to 4 lines again. */
    data object ToggleDescription : PathEvent

    /** A tap on section [name]'s description control: shows it whole, or folds it to 3 lines again (segments/path-media). */
    data class ToggleSectionDescription(val name: String) : PathEvent

    /** Opens the trail's photos at section [name]'s official photo, which then leads them (segments/path-media). */
    data class OpenSectionPhoto(val name: String) : PathEvent

    /** Opens the club [did] that looks after it, from the steward line (segments/trail-updates). */
    data class OpenClub(val did: String) : PathEvent

    /** Opens the work day [uri] (a club event's AT-URI), from the Conditions card's Help out. */
    data class OpenWorkday(val uri: String) : PathEvent
}

/**
 * The Trail page's Conditions card (segments/trail-reports): [summary] ("Reports on 3 of 8 segments, last 14 days"), each segment with
 * current conditions, closed ones first, and the trail's photo strip.
 */
@Immutable
data class PathConditionsCard(
    val summary: AppText?,
    /** What the land manager says about the trail itself (segments/official-trail-status); null for nothing. */
    val official: OfficialStatusBand? = null,
    /** What the trail's steward says, leading the card (segments/trail-updates); null for none. */
    val steward: StewardCard? = null,
    val segments: ImmutableList<PathConditionRow> = persistentListOf(),
    val photos: ImmutableList<PhotoThumb> = persistentListOf(),
    val morePhotos: AppText? = null,
    val seeAll: AppText? = null,
) {
    val shownSegments: List<PathConditionRow>
        get() = segments.toList()

    val shownPhotos: List<PhotoThumb>
        get() = photos.toList()

    /**
     * The list row's line for [uri] when its segment is closed: "Closed by Draper City" when officially closed, else the riders' "Closed ·
     * 1 day ago"; null when it isn't.
     */
    fun closedLine(uri: String): AppText? = segments.firstOrNull { it.uri == uri && it.closed }?.let { it.officialClosed ?: it.closedLine }
}

/**
 * One segment in the Trail page's Conditions card: its [name], [lead] tags ("Muddy · Downed tree"), [riders] line, and whether [closed]
 * (officially or by its riders); [officialClosed] ("Closed by Draper City") when its land manager closed it
 * (segments/official-trail-status).
 */
@Immutable
data class PathConditionRow(
    val uri: String,
    val name: String,
    val lead: AppText?,
    val riders: AppText?,
    val closed: Boolean,
    val closedLine: AppText?,
    val officialClosed: AppText? = null,
    /** "Closed per Draper Trail Alliance", when the segment's steward closed it (segments/trail-updates). */
    val stewardClosed: AppText? = null,
) {
    /** Whether the riders' lead is Closed, which the chip marks; an official closure alone says so on its own line. */
    val ridersClosed: Boolean
        get() = closed && closedLine != null
}
