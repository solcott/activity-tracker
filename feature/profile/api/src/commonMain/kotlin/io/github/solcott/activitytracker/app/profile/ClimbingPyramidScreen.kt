package io.github.solcott.activitytracker.app.profile

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.chart.PyramidChart
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.app.segment.SignFigure
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.Pyramid
import io.github.solcott.activitytracker.lexicon.app.PyramidGrade
import io.github.solcott.activitytracker.lexicon.app.PyramidKind
import io.github.solcott.activitytracker.lexicon.app.PyramidPeriod
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * An athlete's pyramid of sends (climbing/route-ticks): [actor] is a DID or handle, and [name] the name the page was opened under, shown
 * under its title; it isn't part of its link.
 */
@CircuitSerializable(SessionScope::class) data class ClimbingPyramidScreen(val actor: String, val name: String? = null) : Screen

/**
 * The pyramid page (climbing/route-ticks): the athlete's pyramids for [period] as served, one per grade system with sends, and what the
 * viewer chose of them: the [kind] chip, a [system] other than the one with the most sends, and the tapped [grade] whose routes list under
 * the chart.
 */
@Immutable
data class ClimbingPyramidState(
    val content: ContentState<ImmutableList<Pyramid>> = ContentState(persistentListOf()),
    /** The period's `PyramidPeriod` token: the last 12 months, or all time. */
    val period: String = PyramidPeriod.YEAR,
    /** The `PyramidKind` the viewer chose; [shownKind] falls back to the one with sends. */
    val kind: String = PyramidKind.ROUTES,
    /** The grade system the viewer chose within [shownKind]; null for the one with the most sends. */
    val system: String? = null,
    /** The grade tapped in the chart, whose routes list under it; null for none. */
    val grade: String? = null,
    /** Whose pyramid it is, as the page was opened; null until known. */
    val name: String? = null,
    val eventSink: (ClimbingPyramidEvent) -> Unit = {},
) : CircuitUiState {
    /** The pyramids as loaded, typed for Swift. */
    val pyramids: ImmutableList<Pyramid>
        get() = content.data

    /** The kinds with sends, Routes before Boulders: a chip each, and none for a kind without sends. */
    val kinds: ImmutableList<String>
        get() = KINDS.filter { RouteTexts.leading(pyramids, it) != null }.toImmutableList()

    /** The kind shown: the one chosen while it has sends, else the first that has. */
    val shownKind: String?
        get() = kind.takeIf { it in kinds } ?: kinds.firstOrNull()

    /** The grade systems of [shownKind] with sends, most sends first; a choice only when there are two or more. */
    val systems: ImmutableList<String>
        get() =
            pyramids
                .filter { it.kind == shownKind && it.sends > 0 }
                .sortedByDescending { it.sends }
                .map { it.gradeSystem }
                .distinct()
                .toImmutableList()

    /** Whether the page offers the other systems by name. */
    val offersSystems: Boolean
        get() = systems.size > 1

    /** The pyramid shown: the chosen system's in [shownKind], else the one with the most sends; null with no sends at all. */
    val shown: Pyramid?
        get() {
            val kind = shownKind ?: return null
            return pyramids.firstOrNull { it.kind == kind && it.gradeSystem == system && it.sends > 0 }
                ?: RouteTexts.leading(pyramids, kind)
        }

    /** The shown pyramid's figures: Hardest, Sends and Most at. */
    val figures: List<SignFigure>
        get() = shown?.let(RouteTexts::pyramidFigures).orEmpty()

    /** The shown pyramid as bars; null with no sends. */
    val chart: PyramidChart?
        get() = shown?.let(PyramidChart::of)

    /** The tapped grade of the shown pyramid, whose routes list under the chart; null when none is tapped. */
    val shownGrade: PyramidGrade?
        get() = grade?.let { g -> shown?.grades?.firstOrNull { it.grade == g } }

    /** The page's title: Climbing. */
    val title: AppText
        get() = AppText.named("pyramid_title")

    /** The caption under the chart. */
    val caption: AppText
        get() = AppText.named("pyramid_caption")

    /** What the page says with no sends the viewer may see. */
    val empty: AppText
        get() = AppText.named("pyramid_none")

    /** A kind's chip: Routes or Boulders. */
    fun kindLabel(kind: String): AppText = RouteTexts.pyramidKind(kind)

    /** The period chip's label, and each choice in its menu. */
    fun periodLabel(period: String): AppText = RouteTexts.pyramidPeriod(period)

    /** A system's name ("YDS"). */
    fun systemLabel(system: String): AppText = RouteTexts.system(system)

    /** The heading over the tapped grade's routes: "5.11c · 5 routes". */
    fun gradeHeading(grade: PyramidGrade): AppText = RouteTexts.pyramidGrade(grade)

    /** Whether [system] is the one shown. */
    fun isShown(system: String): Boolean = shown?.gradeSystem == system

    companion object {
        /** The periods the menu offers, in its order. */
        val PERIODS: ImmutableList<String> = persistentListOf(PyramidPeriod.YEAR, PyramidPeriod.ALL)

        private val KINDS = listOf(PyramidKind.ROUTES, PyramidKind.BOULDERS)
    }
}

sealed interface ClimbingPyramidEvent {
    data object Back : ClimbingPyramidEvent

    data object Retry : ClimbingPyramidEvent

    /** Shows Routes or Boulders (a `PyramidKind` token). */
    data class SelectKind(val kind: String) : ClimbingPyramidEvent

    /** Reads the pyramids again for [period] (a `PyramidPeriod` token). */
    data class SelectPeriod(val period: String) : ClimbingPyramidEvent

    /** Shows the kind's pyramid in [system]. */
    data class SelectSystem(val system: String) : ClimbingPyramidEvent

    /** Lists [grade]'s routes under the chart, or closes them when it's the one listed. */
    data class SelectGrade(val grade: String) : ClimbingPyramidEvent

    /** Opens the route at [uri]. */
    data class OpenRoute(val uri: String) : ClimbingPyramidEvent
}
