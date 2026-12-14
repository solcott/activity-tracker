package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.RouteEnds
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.amenity.AmenityList
import io.github.solcott.activitytracker.app.boards.BoardChoice
import io.github.solcott.activitytracker.app.club.TrailStatusSheet
import io.github.solcott.activitytracker.app.media.MediaItem
import io.github.solcott.activitytracker.app.media.mediaItems
import io.github.solcott.activitytracker.app.moderation.Revealed
import io.github.solcott.activitytracker.app.names.PlaceNameFields
import io.github.solcott.activitytracker.app.names.PlaceNameTexts
import io.github.solcott.activitytracker.app.segment.CragTexts
import io.github.solcott.activitytracker.app.segment.PlaceSign
import io.github.solcott.activitytracker.app.segment.ReportFields
import io.github.solcott.activitytracker.app.segment.SignElevation
import io.github.solcott.activitytracker.app.segment.SignFigure
import io.github.solcott.activitytracker.app.segment.SiteKindTexts
import io.github.solcott.activitytracker.app.segment.SpotTexts
import io.github.solcott.activitytracker.app.segment.VenueTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DiveSiteConditions
import io.github.solcott.activitytracker.lexicon.app.ELEVATIONS
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentNameAdoption
import io.github.solcott.activitytracker.lexicon.app.SegmentNameProposalView
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteRegularEntry
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewerVisits
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.app.isWater
import io.github.solcott.activitytracker.lexicon.app.showsElevation
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.pagedStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The dive site at [uri] (dive-sites): its centre and radius on a map, its names, its conditions in the viewer's units, its top Regular and
 * the dives at it the viewer may see, newest first.
 */
@CircuitSerializable(SessionScope::class) data class SiteScreen(val uri: String) : Screen

@Immutable
data class SiteState(
    /** The site, with whether it's loading or failed to; null until it first loads. */
    val content: ContentState<SiteView?> = ContentState(null),
    /** The site's radius as a closed precision-5 polyline around its centre, as the maps draw routes; null until loaded. */
    val outline: String? = null,
    /** The site's conditions (sites/site-conditions); null while loading, when it has none, or when they failed to load. */
    val conditions: DiveSiteConditions? = null,
    /**
     * The all-time leader of the Regulars board and the viewer's own entry (sites/site-regulars); null until it loads, or for a site that
     * isn't active.
     */
    val regulars: RegularsSummary? = null,
    /** The dives at the site the viewer may see, newest first, a page at a time (ui/content-loading). */
    val dives: PagedState<ActivityView, Unit> = pagedStateOf(),
    /** The site's names: the sheet, a deletion being confirmed, the last failure, and their events. */
    val names: PlaceNameFields = PlaceNameFields(),
    /** The signed-in viewer's DID, whose own dives' cards show their locks. */
    val viewerDid: String = "",
    /** Labeled photos the viewer revealed on this screen. */
    val revealed: Revealed = Revealed(),
    /** The one strip open under the leader cards (Conditions, Names or About); null with all closed, as on arrival. */
    val openStrip: SiteStrip? = null,
    /** A crag's Conditions card, report sheet and their events (sites/crags); empty for any other kind of site. */
    val reports: ReportFields = ReportFields(),
    /** The steward's status sheet on a crag, while a viewer who may post for its steward has it open (sites/crags). */
    val status: TrailStatusSheet? = null,
    /** Whether an official or steward closure applies to the crag now ([CragPageTexts.closed]), read by the presenter. */
    val closed: Boolean = false,
    /**
     * A crag's Routes card (sites/crags, climbing/route-records); null for any other site, until it loads, and for a crag without routes.
     */
    val routes: CragRoutesCard? = null,
    /**
     * The sport narrowing a venue's Regulars and Activities (sites/venues), an activity sport; null for All, and on every other kind of
     * site.
     */
    val sport: String? = null,
    /**
     * What's near the site, nearest first (places/amenities): "Dive centres nearby" on a dive site, else "Nearby", before the Names and
     * About strips, and the map's amenity marks, whose camera follows [AmenityList.focus]. Null with none, and while they load or when they
     * failed; the sheet's lead card is unchanged by it.
     */
    val amenities: AmenityList? = null,
    val eventSink: (SiteEvent) -> Unit = {},
) : CircuitUiState {
    /** [content]'s site: the last loaded, or null before the first. */
    val site: SiteView?
        get() = content.data

    /** The site's original name (its record's) when a community name replaced it, else null. */
    val originalName: String?
        get() = site?.let { it.record.name.takeIf { original -> original != it.currentName } }

    /** The site's kind (sites/site-kinds); a dive site's before it loads. */
    val kind: String
        get() = site?.kind ?: SiteKind.DIVE

    /** Whether the site is a crag (sites/crags): its sign carries the grade tile and its page climbers' conditions. */
    val isCrag: Boolean
        get() = site?.kind == SiteKind.CRAG

    /** Whether the site is an indoor venue (sites/venues): its steel sign carries its facility chips, its page Sports here. */
    val isVenue: Boolean
        get() = site?.kind == SiteKind.VENUE

    /** A venue's Sports here rows, most visits first; empty for any other site and a venue with no counted visits. */
    val sportRows: ImmutableList<VenueSportRow>
        get() = site?.takeIf { isVenue }?.let(VenuePageTexts::sportRows).orEmpty().toImmutableList()

    /** [sportRows] as a plain list, a copy, for Swift. */
    val shownSportRows: List<VenueSportRow>
        get() = sportRows.toList()

    /** The sport choice narrowing Regulars and Activities: All and each sport in Sports here; null with fewer than two sports. */
    val sportChoice: BoardChoice?
        get() = VenuePageTexts.sportChoice(sportRows.map { it.sport }, sport)

    /** Whether [sportChoice] is a segmented control (two to four sports) rather than a menu. */
    val sportSegmented: Boolean
        get() = VenuePageTexts.segmented(sportRows.size)

    /** Whether the site is a surf or swim spot (sites/water-spots): its sign carries the glyph tile and its page people's conditions. */
    val isSpot: Boolean
        get() = SiteKind.isWater(site?.kind)

    /** Whether the page leads with a Conditions card of people's reports and has a report sheet: a crag's or a spot's. */
    val hasReports: Boolean
        get() = isCrag || isSpot

    /** About's lines for a spot (sites/water-spots): its break or water, and its sports; empty for any other site. */
    val spotAbout: ImmutableList<AppText>
        get() =
            site
                ?.takeIf { isSpot }
                ?.let { listOfNotNull(SpotTexts.about(it.kind, it.record.water), SpotTexts.sports(it.record.water)) }
                .orEmpty()
                .toImmutableList()

    /** [spotAbout] as a plain list, a copy, for Swift. */
    val shownSpotAbout: List<AppText>
        get() = spotAbout.toList()

    /** Whether the site is a summit or pass (sites/summits): its sign carries the elevation tile and its page the viewer's log. */
    val isSummitOrPass: Boolean
        get() = SiteKind.showsElevation(site?.kind)

    /**
     * The viewer's own visits to a summit or pass, for the Your summits card, or to a venue, for Your sessions here (sites/venues); null
     * for any other site or without a visit.
     */
    val yourVisits: SiteViewerVisits?
        get() = site?.viewer?.visits?.takeIf { isSummitOrPass || isVenue }

    /** The viewer's own log card's title: Your sessions here at a venue, else Your summits or Your crossings. */
    val yourVisitsTitle: AppText
        get() = if (isVenue) VenuePageTexts.yourSessionsTitle else SitePageTexts.yourVisitsTitle(kind)

    /** Propose a name is offered: the AppView says the viewer may propose now. */
    val canPropose: Boolean
        get() = site?.viewer?.canProposeName == true

    /** The viewer may vote, having visited the site; [PlaceNameFields.canVoteHere] says whether this session can send it. */
    val canVote: Boolean
        get() = site?.viewer?.canVoteOnNames == true

    /** The site's centre and radius as a route map draws it: [outline] with no start or end marked; null until loaded. */
    val routeMap: RouteMap?
        get() = outline?.let { RouteMap.of(it, ends = RouteEnds.HIDDEN) }

    /** Where the map draws a cave's or cavern's line arrow: the site's centre; null for any other site, and until loaded. */
    val lineArrowAt: GeoPoint?
        get() = site?.let(SiteTexts::lineArrowAt)

    /** The site's open name proposals, for a UI that can't read the lexicon view's list. */
    val proposals: ImmutableList<SegmentNameProposalView>
        get() = site?.nameProposals.orEmpty().toImmutableList()

    /**
     * The site's sign in [units] (sites/site-records, ui/card-pages): its kind ("Dive site", "Cave · Dive site"), its name and status, a
     * cave's or cavern's overhead band, and a dive site's Deepest, Dives and Water, or a summit's or pass's elevation on its tile and its
     * Visits, This year and Athletes (sites/summits); null before it loads.
     */
    fun sign(units: UnitSystem): PlaceSign? = site?.let {
        if (isCrag) return@let cragSign(it)
        if (isSpot) return@let spotSign(it)
        if (isVenue) return@let venueSign(it)
        val summit = isSummitOrPass
        PlaceSign(
            look = SiteKindTexts.look(it.kind),
            kicker = SiteTexts.kicker(it),
            name = it.currentName,
            status = PlaceSign.statusMark(it.status),
            figures =
                (if (summit) SitePageTexts.summitFigures(it.visitCounts) else SitePageTexts.signFigures(conditions, units))
                    .toImmutableList(),
            original = originalName?.let(PlaceNameTexts::originally),
            elevation = it.record.elevation?.takeIf { m -> summit && m in SiteRecord.ELEVATIONS }?.let { m -> SignElevation.of(m, units) },
            warning = SiteTexts.warning(it),
        )
    }

    /**
     * A crag's sandstone sign (sites/crags): the kicker ("Sport · Trad · Crag", "Boulder field"), its name with the area under it, the
     * grade tile, Routes or Problems, Visits and Climbers, and Closed in the status slot under an official or steward closure.
     */
    private fun cragSign(site: SiteView): PlaceSign {
        val climbing = site.record.climbing
        return PlaceSign(
            look = SiteKindTexts.look(site.kind),
            kicker = CragTexts.kicker(climbing),
            name = site.currentName,
            status = if (closed) PlaceSign.closedMark else PlaceSign.statusMark(site.status),
            figures = CragPageTexts.figures(site, site.visitCounts).toImmutableList(),
            original = originalName?.let(PlaceNameTexts::originally),
            grades = CragTexts.grades(climbing),
            subtitle = CragTexts.area(climbing),
        )
    }

    /**
     * A surf or swim spot's sea-glass sign (sites/water-spots): the kicker ("Surf · Kite · Spot", "Swim spot"), its name, the glyph tile
     * with its break or water, Visits, This year and Surfers, Riders or Swimmers, and Advisory in the status slot under an agency's.
     */
    private fun spotSign(site: SiteView): PlaceSign =
        PlaceSign(
            look = SiteKindTexts.look(site.kind),
            kicker = SpotTexts.kicker(site.kind, site.record.water),
            name = site.currentName,
            status = if (SpotPageTexts.advisory(site)) PlaceSign.advisoryMark else PlaceSign.statusMark(site.status),
            figures = SpotPageTexts.figures(site, site.visitCounts).toImmutableList(),
            original = originalName?.let(PlaceNameTexts::originally),
            spot = SpotTexts.tile(site.kind, site.record.water),
        )

    /**
     * An indoor venue's steel sign (sites/venues): "Indoor venue", its name, the roof tile, its facility chips, and Visits, This year and
     * Athletes.
     */
    private fun venueSign(site: SiteView): PlaceSign =
        PlaceSign(
            look = SiteKindTexts.look(site.kind),
            kicker = VenueTexts.kicker,
            name = site.currentName,
            status = PlaceSign.statusMark(site.status),
            figures = VenuePageTexts.figures(site).toImmutableList(),
            original = originalName?.let(PlaceNameTexts::originally),
            chips = VenueTexts.chips(site.record.venue).toImmutableList(),
        )

    /**
     * The Your summits card's figures (sites/summits), or Your sessions here's at a venue: times, first and latest; empty without
     * [yourVisits].
     */
    val yourVisitFigures: ImmutableList<SignFigure>
        get() =
            yourVisits
                ?.let { if (isVenue) VenuePageTexts.yourSessionFigures(it) else SitePageTexts.yourVisitFigures(it) }
                .orEmpty()
                .toImmutableList()

    /** [yourVisitFigures] as a plain list, a copy, for Swift. */
    val shownYourVisitFigures: List<SignFigure>
        get() = yourVisitFigures.toList()

    /** The Conditions card's figures in [units]: water, visibility and typical depth; empty without conditions. */
    fun conditionFigures(units: UnitSystem): List<SignFigure> = SitePageTexts.conditionFigures(conditions, units)

    /**
     * The photo strip (sites/site-records): the newest photos from the dives loaded so far, at most [MAX_PHOTOS], leaving out any whose
     * dive a label blurs; empty when there are none.
     */
    val photos: ImmutableList<SitePhoto>
        get() = allPhotos.take(MAX_PHOTOS).toImmutableList()

    /** "+9": the loaded dives' photos beyond [photos]; null when it shows them all. */
    val morePhotos: AppText?
        get() = SitePageTexts.morePhotos(allPhotos.size - MAX_PHOTOS)

    /** [photos] as a plain list, a copy, for Swift. */
    val shownPhotos: List<SitePhoto>
        get() = photos.toList()

    private val allPhotos: List<SitePhoto>
        get() =
            dives.items
                .filter { ModerationDecision.mediaOf(it.labels, it.author.labels) == null }
                .flatMap { dive ->
                    dive.mediaItems().mapIndexedNotNull { index, item ->
                        (item as? MediaItem.Photo)?.let { SitePhoto(dive.uri, index, it.url, it.alt) }
                    }
                }

    /** Whether [strip] is the one open. */
    fun isOpen(strip: SiteStrip): Boolean = openStrip == strip

    /** The site's adopted names, newest first. */
    val history: ImmutableList<SegmentNameAdoption>
        get() = site?.nameHistory.orEmpty().toImmutableList()
}

/**
 * A photo in the site's strip: the [dive] it came from, its [index] among that dive's media (where its gallery opens), its [url] and [alt].
 */
@Immutable data class SitePhoto(val dive: AtUri, val index: Int, val url: String, val alt: String?)

/** The most photos the site's strip shows. */
const val MAX_PHOTOS = 8

/** An active site's Regulars board in brief: its [leader], null when it has none yet, and the [viewer]'s own entry when on it. */
@Immutable data class RegularsSummary(val leader: SiteRegularEntry?, val viewer: SiteRegularEntry?)

sealed interface SiteEvent {
    data object Back : SiteEvent

    /** Loads the site again after it failed to load ([SiteState.content]). */
    data object Retry : SiteEvent

    /** Opens a dive at the site. */
    data class OpenDive(val uri: AtUri) : SiteEvent

    /** Loads the next page of dives; ignored while a page is loading or when there are no more. */
    data object LoadMoreDives : SiteEvent

    /** Tries the page of dives that failed to load again. */
    data object RetryDives : SiteEvent

    /** Opens the earlier site a duplicate duplicates. */
    data object OpenOriginal : SiteEvent

    /** Opens the site's Regulars board; offered only for an active site. */
    data object OpenRegulars : SiteEvent

    /** Opens [photo] full screen, in its dive's photos. */
    data class OpenPhoto(val photo: SitePhoto) : SiteEvent

    /** Opens [strip], closing the one open, or closes it when it's the one open. */
    data class ToggleStrip(val strip: SiteStrip) : SiteEvent

    /** Opens a route of a crag's Routes card. */
    data class OpenRoute(val route: RouteViewBasic) : SiteEvent

    /** Opens the crag's Crag routes page ("All 64 routes"). */
    data object OpenCragRoutes : SiteEvent

    /** Shows [style]'s routes in the Routes card, or every style's for null. */
    data class RouteStyleChosen(val style: String?) : SiteEvent

    /** Narrows a venue's Regulars and Activities to [sport], an activity sport, or shows every sport's for null (sites/venues). */
    data class SportChosen(val sport: String?) : SiteEvent
}
