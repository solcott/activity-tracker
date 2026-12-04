package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.uistate.ContentState

/**
 * The line of the segment at [uri] on a full-screen map the viewer can pan and zoom, with its data credit (`segments/segment-map-viewer`).
 */
@CircuitSerializable(SessionScope::class) data class SegmentMapScreen(val uri: String) : Screen

@Immutable
data class SegmentMapState(
    /** The segment's map, name and credit, loaded (ui/content-loading); null until it first loads. */
    val content: ContentState<SegmentMapContent?> = ContentState(null),
    val eventSink: (SegmentMapEvent) -> Unit = {},
) : CircuitUiState {
    /** The card's figures once the segment loads; none before. A copy, for Swift. */
    fun figures(units: UnitSystem): List<SegmentFigure> = content.data?.figures(units).orEmpty().toList()
}

@Immutable
data class SegmentMapContent(
    /** The segment's line at precision 5, as the segment screen draws it; null when it doesn't decode. */
    val polyline: String?,
    /** The segment's name. */
    val name: String,
    /** Credit for the data its line came from, in the card under the map; null for an athlete's segment. */
    val credit: SegmentCredit?,
    /** The segment as the AppView serves it, for its figures; null where only its line is known. */
    val segment: SegmentView? = null,
) {
    /**
     * The card's figures (segments/segment-map-viewer): the first three the segment page shows, Length, Climb and Grade, any it lacks left
     * out.
     */
    fun figures(units: UnitSystem): List<SegmentFigure> =
        segment?.let { SegmentPageTexts.figures(it, null, units).take(MAP_FIGURES) }.orEmpty()

    /** The line as every route map draws it, its ends marked as on the segment page; null when it doesn't decode. */
    val routeMap: RouteMap?
        get() = polyline?.let { RouteMap.of(it) }
}

sealed interface SegmentMapEvent {
    data object Back : SegmentMapEvent

    /** Loads the segment again after it failed to. */
    data object Retry : SegmentMapEvent
}

/** How many figures the card under the enlarged map shows. */
private const val MAP_FIGURES = 3
