package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.segment.GradeCard
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.theme.PlaceSignColors
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic

/**
 * A route's grade in a list (climbing/route-records, DESIGN.md "Grade chip"): a small chip in the crag sign's colours, cream on rust, the
 * grade as written, or a dash without one. It reads as "Grade 5.11c".
 */
@Composable
fun GradeChip(grade: String?, modifier: Modifier = Modifier) {
    val colors = PlaceSignColors.Crag
    val spoken = RouteTexts.gradeSpoken(grade).string()
    Box(
        modifier
            .widthIn(min = CHIP_MIN_WIDTH)
            .background(colors.panel, CHIP_SHAPE)
            .padding(horizontal = 6.dp, vertical = 3.dp)
            .testTag(TestTags.GRADE_CHIP)
            .clearAndSetSemantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            RouteTexts.gradeChip(grade).string(),
            color = colors.ink,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/**
 * A tick's result (climbing/route-ticks, DESIGN.md "Result chip"): an outlined chip in ink, a dark outline for a send and a light one for
 * anything else, never coloured. A boulder problem's redpoint reads as Send.
 */
@Composable
fun ResultChip(result: String, modifier: Modifier = Modifier, boulder: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val send = RouteTexts.isSend(result)
    val outline = if (send) colors.onSurface else colors.outlineVariant
    val ink = if (send) colors.onSurface else colors.onSurfaceVariant
    Box(
        modifier
            .border(if (send) SEND_OUTLINE else OTHER_OUTLINE, outline, CHIP_SHAPE)
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .testTag(if (send) TestTags.RESULT_CHIP_SEND else TestTags.RESULT_CHIP_OTHER),
        contentAlignment = Alignment.Center,
    ) {
        Text(RouteTexts.result(result, boulder).string(), color = ink, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

/**
 * A route's row (climbing/route-records): the grade chip, the name, its style and length with the viewer's best result ("Sport · 20 m · ✓
 * Flash", the check an icon), and its ascents trailing; opens the route. A [badge] sits solid under the line ("New hardest send").
 */
@Composable
fun RouteRow(
    route: RouteViewBasic,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    best: String? = null,
    ascents: Int? = null,
    line: AppText? = RouteTexts.rowLine(route, LocalUnitSystem.current),
    badge: AppText? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val count = RouteTexts.ascents(ascents)
    AppItemRow(
        // Large text leaves the name little room beside its ascents, so it wraps; beside a control it would break inside a word.
        title = { Text(route.name, maxLines = if (trailing == null) 2 else 1, overflow = TextOverflow.Ellipsis) },
        modifier = modifier,
        onClick = onClick,
        leading = { GradeChip(route.grade) },
        trailing =
            when {
                trailing != null -> ({ trailing() })
                count != null -> ({
                        Text(
                            count.string(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    })
                else -> null
            },
    ) {
        val result = RouteTexts.rowBest(route, best)
        if (result != null) RouteRowLine(RouteTexts.beforeBest(line).string(), result.string()) else line?.let { RouteRowLine(it.string()) }
        badge?.let { MarkBadge(it.string(), Modifier.padding(top = 4.dp), icon = AppIcon.Trophy, solid = true) }
    }
}

/** A route row's line: [text], then the viewer's [best] result led by a check icon ([AppIcon.Check]). */
@Composable
private fun RouteRowLine(text: String, best: String? = null) {
    val style = MaterialTheme.typography.bodySmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val content = buildAnnotatedString {
        append(text)
        if (best != null) {
            appendInlineContent(CHECK, "✓")
            append("\u00A0")
            append(best)
        }
    }
    val check =
        mapOf(
            CHECK to
                InlineTextContent(Placeholder(style.fontSize, style.fontSize, PlaceholderVerticalAlign.TextCenter)) {
                    PlatformIcon(
                        AppIcon.Check,
                        contentDescription = null,
                        size = with(LocalDensity.current) { style.fontSize.toDp() },
                        tint = color,
                    )
                },
        )
    Text(content, style = style, color = color, maxLines = 2, overflow = TextOverflow.Ellipsis, inlineContent = check)
}

private const val CHECK = "check"

/**
 * A route's Grade card body (climbing/route-ticks): a bar per grade climbers said, in the system's order, the given grade bold, the most
 * said in the chart violet and the rest grey, each with its count; then the line naming it ("Most say 5.11c, as given").
 */
@Composable
fun GradeBars(card: GradeCard, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        card.bars.forEach { bar ->
            val spoken = bar.spoken.string()
            Row(
                Modifier.fillMaxWidth().testTag(TestTags.GRADE_BAR).clearAndSetSemantics { contentDescription = spoken },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    bar.grade,
                    Modifier.widthIn(min = GRADE_LABEL),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (bar.given) FontWeight.Bold else FontWeight.Normal,
                )
                Box(Modifier.weight(1f)) {
                    Box(
                        Modifier.fillMaxWidth(bar.fraction.toFloat().coerceIn(MIN_BAR, 1f))
                            .height(BAR_HEIGHT)
                            .background(if (bar.most) colors.primary else colors.outlineVariant, BAR_SHAPE),
                    )
                }
                Text(bar.count.string(), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }
        Text(card.line.string(), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, textAlign = TextAlign.Start)
    }
}

private val CHIP_SHAPE = RoundedCornerShape(4.dp)
private val CHIP_MIN_WIDTH = 44.dp
private val SEND_OUTLINE = 1.5.dp
private val OTHER_OUTLINE = 1.dp
private val GRADE_LABEL = 48.dp
private val BAR_HEIGHT = 12.dp
private val BAR_SHAPE = RoundedCornerShape(3.dp)
private const val MIN_BAR = 0.04f
