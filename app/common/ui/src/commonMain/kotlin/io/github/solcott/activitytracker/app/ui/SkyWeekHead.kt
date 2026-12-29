package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.solcott.activitytracker.app.layout.LayoutSizes
import io.github.solcott.activitytracker.app.ui.adaptive.webChromeColors
import io.github.solcott.activitytracker.app.week.YourWeekTexts
import io.github.solcott.activitytracker.data.activity.WeekSummary

/**
 * The athlete's week over the ranges in the Android feed's sky (ui/phone-sky), in place of the Your week card: its dates, then its time,
 * distance and activities, large in white. With nothing recorded yet one line says so. It keeps one height while the [week] loads and when
 * it is empty, so the feed under it doesn't move. A screen reader reads one sentence ([YourWeekTexts.spoken]).
 */
@Composable
fun SkyWeekHead(week: WeekSummary?, modifier: Modifier = Modifier) {
    val colors = webChromeColors()
    val units = LocalUnitSystem.current
    val spoken = week?.let { YourWeekTexts.spoken(it, units).string() }
    val folded = week != null && YourWeekTexts.folded(week)
    Column(
        modifier.widthIn(max = MAX_WIDTH).fillMaxWidth().padding(horizontal = 16.dp).testTag(SKY_WEEK_HEAD_TAG).clearAndSetSemantics {
            spoken?.let { contentDescription = it }
        },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            week?.let { YourWeekTexts.heading(it).string() }.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSkyMuted,
        )
        Box(contentAlignment = Alignment.CenterStart) {
            Row(
                Modifier.fillMaxWidth().alpha(if (week == null || folded) 0f else 1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Blank figures hold the row's height until the week loads.
                val figures = week?.let { YourWeekTexts.figures(it, units) } ?: List(FIGURES) { null }
                figures.forEach { figure ->
                    Column(Modifier.weight(1f)) {
                        Text(
                            figure?.value?.string().orEmpty(),
                            // One line, smaller when a long distance or large text doesn't fit, so the sky keeps its height.
                            maxLines = 1,
                            autoSize =
                                TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = MaterialTheme.typography.headlineSmall.fontSize),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSky,
                        )
                        Text(
                            figure?.label?.string().orEmpty(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSkyMuted,
                        )
                    }
                }
            }
            if (folded) {
                Text(YourWeekTexts.nothingYet().string(), style = MaterialTheme.typography.titleMedium, color = colors.onSky)
            }
        }
    }
}

/** The figures' test tag. */
const val SKY_WEEK_HEAD_TAG = "skyWeekHead"

private const val FIGURES = 3

private val MAX_WIDTH = LayoutSizes.SKY_WEEK_MAX_WIDTH.dp
