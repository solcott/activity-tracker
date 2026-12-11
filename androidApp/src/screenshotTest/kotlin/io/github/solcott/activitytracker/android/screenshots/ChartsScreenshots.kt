package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.chart.LineChartSamples
import io.github.solcott.activitytracker.app.goals.GoalDetailSamples
import io.github.solcott.activitytracker.app.ui.chart.LineChartUi
import io.github.solcott.activitytracker.app.ui.chart.PaceChart
import io.github.solcott.activitytracker.app.ui.chart.PeriodBars
import io.github.solcott.activitytracker.app.ui.chart.ZoneBar
import io.github.solcott.activitytracker.app.ui.chart.ZoneBars
import kotlinx.collections.immutable.persistentListOf

@PreviewTest
@PreviewComponentVariants
@Composable
private fun Charts() {
    ComponentPreview {
        // The shared chart: a heart rate line with the elevation behind it and its average, a pace line drawn inverted, and a profile
        // with two stretches marked in their rating colours, the second selected.
        LineChartUi(LineChartSamples.heartRate)
        LineChartUi(LineChartSamples.pace)
        LineChartUi(LineChartSamples.spanned)
        ZoneBars(
            persistentListOf(
                ZoneBar("Z1 Recovery", "< 120 bpm", "5:00", "8%", "Z1 Recovery, < 120 bpm: 5:00, 8%", 0.08f),
                ZoneBar("Z2 Endurance", "120–145 bpm", "35:00", "58%", "Z2 Endurance, 120–145 bpm: 35:00, 58%", 0.58f),
                ZoneBar("Z3 Tempo", "145–160 bpm", "15:00", "25%", "Z3 Tempo, 145–160 bpm: 15:00, 25%", 0.25f),
                ZoneBar("Z4 Threshold", "160–175 bpm", "5:00", "8%", "Z4 Threshold, 160–175 bpm: 5:00, 8%", 0.08f),
                ZoneBar("Z5 Anaerobic", "> 175 bpm", "0:10", "<1%", "Z5 Anaerobic, > 175 bpm: 0:10, <1%", 0.003f),
            ),
        )
    }
}

@PreviewTest
@PreviewComponentVariants
@Composable
private fun BreakCharts() {
    ComponentPreview {
        // Where lines break: the sample ride's heart rate with its pause and its strap's dropout each labelled over its band, and a line
        // whose three close pauses share one label beside a dropout labelled on its own.
        LineChartUi(LineChartSamples.heartRate)
        LineChartUi(LineChartSamples.clustered)
    }
}

@PreviewTest
@PreviewComponentVariants
@Composable
private fun GoalCharts() {
    ComponentPreview {
        // A weekly goal's periods (met, missed, skipped hatched, paused flat, the current one lighter) against its target, and a span
        // goal's running total against even pace with the Today rule (goals/goals-page).
        val weekly = GoalDetailSamples.loaded
        weekly.content.data?.let { detail -> weekly.bars(detail)?.let { PeriodBars(it) } }
        val span = GoalDetailSamples.variants.getValue("span")
        span.content.data?.let { detail -> span.paceChart(detail)?.let { PaceChart(it) } }
    }
}
