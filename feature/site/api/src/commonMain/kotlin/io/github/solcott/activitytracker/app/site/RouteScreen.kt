package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.RouteEnds
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.segment.GradeCard
import io.github.solcott.activitytracker.app.segment.PlaceSign
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.AscentView
import io.github.solcott.activitytracker.lexicon.app.RouteView
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.pagedStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * A climbing route (climbing/route-records): a place page over its crag's map and ring, headed by the route's sign, then its Grade card and
 * its Ascents (climbing/route-ticks). [cragName] names the way back (iOS's back button) until the route loads; a link leaves it out.
 */
@CircuitSerializable(SessionScope::class) data class RouteScreen(val uri: String, val cragName: String? = null) : Screen

@Immutable
data class RouteState(
    /** The route, with whether it's loading or failed to; null until it first loads. */
    val content: ContentState<RouteView?> = ContentState(null),
    /** The crag's radius as a closed polyline around its centre; null until the crag loads. */
    val outline: String? = null,
    /** The route's ascents the viewer may see, newest first, a page at a time. */
    val ascents: PagedState<AscentView, Unit> = pagedStateOf(),
    /** The signed-in viewer's DID, whose own ascents are pinned first. */
    val viewerDid: String = "",
    /** The crag's name the route was opened from, until the route loads. */
    val cragName: String? = null,
    val eventSink: (RouteEvent) -> Unit = {},
) : CircuitUiState {
    companion object {
        /** An ascent is one tick: its activity, the route it names (a duplicate's ticks count here too) and its result. */
        fun ascentKey(ascent: AscentView): String = "${ascent.activity.value} ${ascent.tick.route.uri.value} ${ascent.tick.result}"
    }

    val route: RouteView?
        get() = content.data

    /** The way back's name: the crag's. */
    val backTitle: String?
        get() = route?.crag?.name ?: cragName

    /** The route's sign: the crag's sandstone with its grade in the tile, kicker, crag line, Ascents and Climbers; null before it loads. */
    fun sign(units: UnitSystem): PlaceSign? = route?.let { RouteTexts.sign(it, units) }

    /** The Grade card: the consensus bars and their line, or the given grade alone. */
    val gradeCard: GradeCard?
        get() = route?.let { RouteTexts.gradeCard(it.record.grade, it.record.gradeSystem, it.consensus) }

    /** Whether the route is proposed: only its creator and its tickers see it. */
    val proposed: Boolean
        get() = route?.status == SegmentStatus.PROPOSED

    /** The crag's ring as a route map draws it; null until it loads. */
    val routeMap: RouteMap?
        get() = outline?.let { RouteMap.of(it, ends = RouteEnds.HIDDEN) }

    /** The ascents loaded so far, the viewer's own first (in the "you" tint), then the rest as served. */
    val shownAscents: ImmutableList<AscentView>
        get() = ascents.items.partition { isOwn(it) }.let { (own, others) -> own + others }.toImmutableList()

    /** [shownAscents] as a plain list, a copy, for Swift. */
    val shownAscentList: List<AscentView>
        get() = shownAscents.toList()

    /** Whether [ascent] is the viewer's own. */
    fun isOwn(ascent: AscentView): Boolean = ascent.athlete.did.value == viewerDid

    /** Whether the route is a boulder problem, whose redpoint reads as Send. */
    val boulder: Boolean
        get() = route?.let { RouteTexts.isBoulder(RouteTexts.basic(it)) } == true

    /** An ascent's line under the name: its activity's day, and which go a send took ("Dec 6, 2026 · 2nd go"). */
    fun ascentDetail(ascent: AscentView): AppText {
        val day = DateText.isoDate(ascent.startedOn)
        return AppText.dotted(listOfNotNull(day, RouteTexts.go(ascent.go))) ?: day
    }

    /** An ascent's note, quoted; null without one. */
    fun ascentNote(ascent: AscentView): AppText? =
        ascent.tick.note?.trim()?.takeIf { it.isNotEmpty() }?.let { AppText.named("activity_routes_quoted", AppText.written(it)) }

    /** The key a list holds [ascent] by ([ascentKey]). */
    fun keyOf(ascent: AscentView): String = ascentKey(ascent)

    /** An ascent's result ("Redpoint"; "Send" for a boulder problem's). */
    fun ascentResult(ascent: AscentView): AppText = RouteTexts.result(ascent.tick.result, boulder)
}

sealed interface RouteEvent {
    data object Back : RouteEvent

    /** Loads the route and its ascents again after they failed. */
    data object Retry : RouteEvent

    /** Opens the route's crag. */
    data object OpenCrag : RouteEvent

    /** Opens the activity [ascent] was ticked on. */
    data class OpenAscent(val ascent: AscentView) : RouteEvent

    data object LoadMoreAscents : RouteEvent

    data object RetryAscents : RouteEvent

    /** Opens an earlier route a duplicate duplicates. */
    data object OpenOriginal : RouteEvent
}
