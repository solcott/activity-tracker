package io.github.solcott.activitytracker.app.map

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.ShownRoute
import io.github.solcott.activitytracker.app.text.CardStatsText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.uistate.ContentState

/** The route of the activity at [uri] on a full-screen map the viewer can pan and zoom (`feed/route-map-viewer`). */
@CircuitSerializable(SessionScope::class) data class RouteMapScreen(val uri: String) : Screen

@Immutable
data class RouteMapState(
    /** The activity's map and title, loaded (ui/content-loading); null until it first loads. */
    val content: ContentState<RouteMapContent?> = ContentState(null),
    val eventSink: (RouteMapEvent) -> Unit = {},
) : CircuitUiState {
    /** The card's figures once the activity loads; none before. A copy, for Swift. */
    fun figures(units: UnitSystem): List<LabeledText> = content.data?.figures(units).orEmpty().toList()
}

@Immutable
data class RouteMapContent(
    /** What the map draws, as the activity's detail page draws it for this viewer; null when it has no route. */
    val route: ShownRoute?,
    /** The activity's title, when it has one. */
    val title: String?,
    /** The activity's type, for a title when it has none. */
    val activityType: ActivityType,
    /** The activity's record as this viewer was served it, for its figures; null where only its route is known. */
    val record: ActivityRecord? = null,
) {
    /** The card's figures (feed/route-map-viewer): the three its feed card shows, any the viewer may not see left out. */
    fun figures(units: UnitSystem): List<LabeledText> = record?.let { CardStatsText.of(it, units) }.orEmpty()
}

sealed interface RouteMapEvent {
    data object Back : RouteMapEvent

    /** Loads the activity again after it failed to. */
    data object Retry : RouteMapEvent
}
