package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.RouteRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppChartPanel
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppRowGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.chart.PyramidBars
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.PyramidGrade
import kotlinx.collections.immutable.toImmutableList

/**
 * An athlete's pyramid of sends (climbing/route-ticks): chips for Routes and Boulders (each only with sends) and the period's menu chip,
 * the other grade systems by name when a kind has several, the figures Hardest, Sends and Most at, the pyramid, whose grades list their
 * routes under it, and the caption.
 */
@CircuitInject(ClimbingPyramidScreen::class, SessionScope::class)
@Composable
fun ClimbingPyramidUi(state: ClimbingPyramidState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(ClimbingPyramidEvent.Retry) }
    ListScreen(
        title = state.title.string(),
        onBack = { state.eventSink(ClimbingPyramidEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadPyramid,
        onRetry = retry,
        modifier = modifier,
        subtitle = state.name?.let { LabelText.name(it).string() },
        verticalPadding = 12.dp,
    ) { _ ->
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadPyramid, retry) }
        item(key = "chips") { Choices(state) }
        val chart = state.chart
        if (chart == null) {
            item(key = "empty") {
                Text(state.empty.string(), Modifier.padding(vertical = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@ListScreen
        }
        item(key = "figures") {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                state.figures.forEach { AppStat(it.value.string(), it.label.string(), Modifier.weight(1f)) }
            }
        }
        item(key = "chart") {
            Column(Modifier.testTag(PYRAMID_CHART_TAG), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AppChartPanel {
                    PyramidBars(chart, selected = state.grade, onGrade = { state.eventSink(ClimbingPyramidEvent.SelectGrade(it)) })
                }
                Text(
                    state.caption.string(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        state.shownGrade?.let { grade -> item(key = "grade-${grade.grade}") { GradeRoutes(state, grade) } }
    }
}

/** The kind chips, the period's menu chip and, when the kind has several systems, a chip per system. */
@Composable
private fun Choices(state: ClimbingPyramidState) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.kinds.forEach { kind ->
                AppFilterChip(
                    selected = kind == state.shownKind,
                    onClick = { state.eventSink(ClimbingPyramidEvent.SelectKind(kind)) },
                    label = { Text(state.kindLabel(kind).string()) },
                )
            }
            val items =
                ClimbingPyramidState.PERIODS.map { period ->
                    AppMenuItem(state.periodLabel(period).string(), checked = period == state.period) {
                        state.eventSink(ClimbingPyramidEvent.SelectPeriod(period))
                    }
                }
            AppMenuChip(state.periodLabel(state.period).string(), selected = false, items = items.toImmutableList())
        }
        if (state.offersSystems) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.systems.forEach { system ->
                    AppFilterChip(
                        selected = state.isShown(system),
                        onClick = { state.eventSink(ClimbingPyramidEvent.SelectSystem(system)) },
                        label = { Text(state.systemLabel(system).string()) },
                    )
                }
            }
        }
    }
}

/** The tapped grade's routes under the chart: "5.11c · 5 routes", then a row per route, opening it. */
@Composable
private fun GradeRoutes(state: ClimbingPyramidState, grade: PyramidGrade) {
    AppRowGroup(grade.routes, title = state.gradeHeading(grade).string(), inset = 0.dp) { _, sent ->
        RouteRow(
            sent.route,
            onClick = { state.eventSink(ClimbingPyramidEvent.OpenRoute(sent.route.uri.value)) },
            best = sent.result,
        )
    }
}

/** Where tests find the pyramid. */
internal const val PYRAMID_CHART_TAG = "pyramid-chart"
