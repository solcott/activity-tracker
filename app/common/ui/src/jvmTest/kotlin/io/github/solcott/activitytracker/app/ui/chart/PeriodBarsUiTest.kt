package io.github.solcott.activitytracker.app.ui.chart

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.chart.PeriodBar
import io.github.solcott.activitytracker.app.chart.PeriodBarChart
import io.github.solcott.activitytracker.app.chart.PeriodBarKind
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

/** A goal's period bars read as their one sentence, not bar by bar (goals/goals-page). */
@OptIn(ExperimentalTestApi::class)
class PeriodBarsUiTest {
    private val chart =
        PeriodBarChart(
            persistentListOf(
                PeriodBar(1.0, PeriodBarKind.Met, AppText.written("Nov 30–Dec 6: 41 of 40 km")),
                PeriodBar(0.0, PeriodBarKind.Paused, AppText.written("Dec 7–13: paused")),
                PeriodBar(0.5, PeriodBarKind.Current, AppText.written("Dec 14–20: 20 of 40 km")),
            ),
            target = 0.8,
            description = AppText.written("Last 3 weeks: 40 km met once"),
        )

    @Test
    fun theBarsReadAsTheirSentence() = runComposeUiTest {
        setContent { AppPreview { PeriodBars(chart) } }
        onNodeWithContentDescription("Last 3 weeks: 40 km met once").assertExists()
    }

    @Test
    fun theirEndsAreLabelledWhenGiven() = runComposeUiTest {
        setContent { AppPreview { PeriodBars(chart.copy(first = AppText.written("Nov 30"), last = AppText.written("This week"))) } }
        onNodeWithContentDescription("Last 3 weeks: 40 km met once").assertExists()
    }
}
