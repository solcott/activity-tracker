package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.PublishesNew
import io.github.solcott.activitytracker.app.RouteEnds
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.segment.CreatePlaceTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.boundsOf
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Creating a site from the signed-in athlete's own activity at [diveUri] (sites/site-creation): a dive site centred on a dive's entry, or,
 * with [spot] (sites/water-spots), a surf spot centred on the middle of a board session's track or a swim spot on an open-water swim's
 * start, with a name and a radius, and a duplicate check before it's published. [spot] only names the link (`new-spot`); the activity's
 * sport decides the kind.
 */
@CircuitSerializable(SessionScope::class) data class CreateSiteScreen(val diveUri: String, val spot: Boolean = false) : Screen

@Immutable
data class CreateSiteState(
    /**
     * The dive, its track and the privacy zones (ui/content-loading): loading or failed until all three first load, then loaded for good,
     * since a later load never moves the site.
     */
    val content: ContentState<Unit> = ContentState(Unit),
    /** What failed while [content] has failed: the dive, its position or the zones. */
    val loadErrorKind: UiError.Kind = UiError.Kind.LoadActivity,
    /** Why no site can be made from this dive; null once it can, or while loading. */
    val unavailable: CreateSiteUnavailable? = null,
    /** The site's radius around the dive's entry as a closed precision-5 polyline, as the maps draw routes; null until it can be made. */
    val outline: String? = null,
    val name: TextFieldState = textFieldStateOf(),
    /** [name] has more than spaces, and isn't longer than [SiteRecord.MAX_NAME_GRAPHEMES]. */
    val named: Boolean = false,
    /** The kind of site made (sites/site-kinds): dive from a dive, surf from a board session, swim from an open-water swim. */
    val kind: String = SiteKind.DIVE,
    /** A surf spot's sports, prefilled from the session's sport (sites/water-spots); empty for any other kind. */
    val sports: ImmutableList<String> = persistentListOf(),
    /** Meters, [minRadius] to [maxRadius]. */
    val radius: Int = SiteKind.boundsOf(kind).default,
    /** The dive and its Map category are public, so the site names it as its source. */
    val namesDive: Boolean = false,
    /** Existing sites the position duplicates, found by the last check; publishing is refused while there are any. */
    val duplicates: ImmutableList<SiteView> = persistentListOf(),
    /** The athlete has created as many sites as they may today. */
    val limitReached: Boolean = false,
    /** Checking and publishing. */
    override val publishing: Boolean = false,
    /** Why the last check or publish failed; never a loading failure, which is [content]'s. */
    val actionError: UiError? = null,
    /** The one strip open (Radius at first); null with all closed. */
    val openStrip: CreateSiteStrip? = CreateSiteStrip.Radius,
    val eventSink: (CreateSiteEvent) -> Unit = {},
) : CircuitUiState, PublishesNew {
    /** The publish bar's first line ([CreateSiteTexts.barTitle]). */
    override val publishTitle: AppText
        get() = CreateSiteTexts.barTitle

    /** The publish bar's second line ([CreateSiteTexts.barLine]). */
    override val publishLine: AppText
        get() = CreateSiteTexts.barLine(this)

    /** Publish, or Publishing… while it runs. */
    override val publishLabel: AppText
        get() = CreatePlaceTexts.publish(publishing)

    /** The smallest [radius] a site may have, in meters: the lexicon's minimum, which both UIs' sliders start at. */
    val minRadius: Int
        get() = SiteKind.boundsOf(kind).min

    /** The largest [radius] a site may have, in meters: the lexicon's maximum, where both UIs' sliders end. */
    val maxRadius: Int
        get() = SiteKind.boundsOf(kind).max

    /** A site that can be made, a name, and nothing pending. */
    override val canPublish: Boolean
        get() = unavailable == null && outline != null && named && !publishing && !limitReached

    /** Whether [strip] is the one open. */
    fun isOpen(strip: CreateSiteStrip): Boolean = openStrip == strip

    /** The form's title for its [kind] ([CreateSiteTexts.title]). */
    val title: AppText
        get() = CreateSiteTexts.title(kind)

    /** What the radius decides for its [kind] ([CreateSiteTexts.radiusHelp]). */
    val radiusHelp: AppText
        get() = CreateSiteTexts.radiusHelp(kind)

    /** Why no site can be made, in its [kind]'s words; null once it can, or while loading. */
    val unavailableText: AppText?
        get() = unavailable?.let { CreateSiteTexts.unavailable(it, kind) }

    /** What publishing makes public, and the activity it names ([CreateSiteTexts.publicNote]). */
    val publicNote: AppText
        get() = CreateSiteTexts.publicNote(namesDive, kind)

    /** Whether the form and its publish bar show: the site can be made from the dive. */
    val showsForm: Boolean
        get() = unavailable == null && outline != null

    /** The site's outline as a route map draws it, with no start or end marked; null until it can be made. */
    val routeMap: RouteMap?
        get() = outline?.let { RouteMap.of(it, ends = RouteEnds.HIDDEN) }
}

/** The strips of the dive site form, which open one at a time. */
enum class CreateSiteStrip {
    Radius,
    Name,
    Visibility,
}

/** Why a site can't be created from a dive. */
enum class CreateSiteUnavailable {
    /** Its track has no position, such as a logbook dive with no GPS fix. */
    NoPosition,

    /** Its entry lies inside one of the athlete's privacy zones. */
    InsideZone,

    /** Its entry lies within the distance the athlete hides at every activity's start. */
    HiddenStart,

    /** It already visits a live site. */
    AtSite,
}

sealed interface CreateSiteEvent {
    data object Back : CreateSiteEvent

    /** Loads the dive, its position and the zones again after the first load failed. */
    data object Retry : CreateSiteEvent

    /** The radius moved to [meters], kept within [minRadius] to [maxRadius]. */
    data class RadiusChanged(val meters: Int) : CreateSiteEvent

    /** Checks the position for duplicates and today's allowance, then publishes the site and returns to the dive. */
    data object Publish : CreateSiteEvent

    /** Opens an existing site the position duplicates. */
    data class OpenSite(val uri: AtUri) : CreateSiteEvent

    /** Opens [strip], closing the one open, or closes it when it's the one open. */
    data class ToggleStrip(val strip: CreateSiteStrip) : CreateSiteEvent
}
