package io.github.solcott.activitytracker.app.divesite

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.RouteEnds
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.media.MediaItem
import io.github.solcott.activitytracker.app.media.mediaItems
import io.github.solcott.activitytracker.app.moderation.Revealed
import io.github.solcott.activitytracker.app.names.PlaceNameFields
import io.github.solcott.activitytracker.app.names.PlaceNameTexts
import io.github.solcott.activitytracker.app.segment.PlaceSign
import io.github.solcott.activitytracker.app.segment.PlaceSignLook
import io.github.solcott.activitytracker.app.segment.SignFigure
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DiveSiteConditions
import io.github.solcott.activitytracker.lexicon.app.DiveSiteRegularEntry
import io.github.solcott.activitytracker.lexicon.app.DiveSiteView
import io.github.solcott.activitytracker.lexicon.app.SegmentNameAdoption
import io.github.solcott.activitytracker.lexicon.app.SegmentNameProposalView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.pagedStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The dive site at [uri] (dive-sites): its centre and radius on a map, its names, its conditions in the viewer's units, its top Regular and
 * the dives at it the viewer may see, newest first.
 */
@CircuitSerializable(SessionScope::class) data class DiveSiteScreen(val uri: String) : Screen

@Immutable
data class DiveSiteState(
    /** The site, with whether it's loading or failed to; null until it first loads. */
    val content: ContentState<DiveSiteView?> = ContentState(null),
    /** The site's radius as a closed precision-5 polyline around its centre, as the maps draw routes; null until loaded. */
    val outline: String? = null,
    /** The site's conditions (dive-sites/site-conditions); null while loading, when it has none, or when they failed to load. */
    val conditions: DiveSiteConditions? = null,
    /**
     * The all-time leader of the Regulars board and the viewer's own entry (dive-sites/site-regulars); null until it loads, or for a site
     * that isn't active.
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
    val openStrip: DiveSiteStrip? = null,
    val eventSink: (DiveSiteEvent) -> Unit = {},
) : CircuitUiState {
    /** [content]'s site: the last loaded, or null before the first. */
    val site: DiveSiteView?
        get() = content.data

    /** The site's original name (its record's) when a community name replaced it, else null. */
    val originalName: String?
        get() = site?.let { it.record.name.takeIf { original -> original != it.currentName } }

    /** Propose a name is offered: the AppView says the viewer may propose now. */
    val canPropose: Boolean
        get() = site?.viewer?.canProposeName == true

    /** The viewer may vote, having visited the site; [PlaceNameFields.canVoteHere] says whether this session can send it. */
    val canVote: Boolean
        get() = site?.viewer?.canVoteOnNames == true

    /** The site's centre and radius as a route map draws it: [outline] with no start or end marked; null until loaded. */
    val routeMap: RouteMap?
        get() = outline?.let { RouteMap.of(it, ends = RouteEnds.HIDDEN) }

    /** The site's open name proposals, for a UI that can't read the lexicon view's list. */
    val proposals: ImmutableList<SegmentNameProposalView>
        get() = site?.nameProposals.orEmpty().toImmutableList()

    /**
     * The site's sign in [units] (dive-sites/site-records, ui/card-pages): "Dive site", its name and status, and its Deepest, Dives and
     * Water; null before it loads.
     */
    fun sign(units: UnitSystem): PlaceSign? = site?.let {
        PlaceSign(
            look = PlaceSignLook.Dive,
            kicker = AppText.named("dive_site_kind"),
            name = it.currentName,
            status = PlaceSign.statusMark(it.status),
            figures = DiveSitePageTexts.signFigures(conditions, units).toImmutableList(),
            original = originalName?.let(PlaceNameTexts::originally),
        )
    }

    /** The Conditions card's figures in [units]: water, visibility and typical depth; empty without conditions. */
    fun conditionFigures(units: UnitSystem): List<SignFigure> = DiveSitePageTexts.conditionFigures(conditions, units)

    /**
     * The photo strip (dive-sites/site-records): the newest photos from the dives loaded so far, at most [MAX_PHOTOS], leaving out any
     * whose dive a label blurs; empty when there are none.
     */
    val photos: ImmutableList<DiveSitePhoto>
        get() = allPhotos.take(MAX_PHOTOS).toImmutableList()

    /** "+9": the loaded dives' photos beyond [photos]; null when it shows them all. */
    val morePhotos: AppText?
        get() = DiveSitePageTexts.morePhotos(allPhotos.size - MAX_PHOTOS)

    /** [photos] as a plain list, a copy, for Swift. */
    val shownPhotos: List<DiveSitePhoto>
        get() = photos.toList()

    private val allPhotos: List<DiveSitePhoto>
        get() =
            dives.items
                .filter { ModerationDecision.mediaOf(it.labels, it.author.labels) == null }
                .flatMap { dive ->
                    dive.mediaItems().mapIndexedNotNull { index, item ->
                        (item as? MediaItem.Photo)?.let { DiveSitePhoto(dive.uri, index, it.url, it.alt) }
                    }
                }

    /** Whether [strip] is the one open. */
    fun isOpen(strip: DiveSiteStrip): Boolean = openStrip == strip

    /** The site's adopted names, newest first. */
    val history: ImmutableList<SegmentNameAdoption>
        get() = site?.nameHistory.orEmpty().toImmutableList()
}

/**
 * A photo in the site's strip: the [dive] it came from, its [index] among that dive's media (where its gallery opens), its [url] and [alt].
 */
@Immutable data class DiveSitePhoto(val dive: AtUri, val index: Int, val url: String, val alt: String?)

/** The most photos the site's strip shows. */
const val MAX_PHOTOS = 8

/** An active site's Regulars board in brief: its [leader], null when it has none yet, and the [viewer]'s own entry when on it. */
@Immutable data class RegularsSummary(val leader: DiveSiteRegularEntry?, val viewer: DiveSiteRegularEntry?)

sealed interface DiveSiteEvent {
    data object Back : DiveSiteEvent

    /** Loads the site again after it failed to load ([DiveSiteState.content]). */
    data object Retry : DiveSiteEvent

    /** Opens a dive at the site. */
    data class OpenDive(val uri: AtUri) : DiveSiteEvent

    /** Loads the next page of dives; ignored while a page is loading or when there are no more. */
    data object LoadMoreDives : DiveSiteEvent

    /** Tries the page of dives that failed to load again. */
    data object RetryDives : DiveSiteEvent

    /** Opens the earlier site a duplicate duplicates. */
    data object OpenOriginal : DiveSiteEvent

    /** Opens the site's Regulars board; offered only for an active site. */
    data object OpenRegulars : DiveSiteEvent

    /** Opens [photo] full screen, in its dive's photos. */
    data class OpenPhoto(val photo: DiveSitePhoto) : DiveSiteEvent

    /** Opens [strip], closing the one open, or closes it when it's the one open. */
    data class ToggleStrip(val strip: DiveSiteStrip) : DiveSiteEvent
}
