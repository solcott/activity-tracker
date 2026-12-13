package io.github.solcott.activitytracker.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ShellColors
import io.github.solcott.activitytracker.app.ui.adaptive.StripMotion
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.adaptive.shellColors
import io.github.solcott.activitytracker.app.ui.theme.LocalDarkTheme
import io.github.solcott.activitytracker.app.week.WeekBar
import io.github.solcott.activitytracker.app.week.WeekDayWhen
import io.github.solcott.activitytracker.app.week.YourWeekTexts
import io.github.solcott.activitytracker.data.activity.WeekSummary
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The Your week card at the head of the athlete's feed (ui/app-shell): on dusk, "Your week" and the dates, this week's time, distance and
 * activities, then seven day bars with today's white. Narrow, the figures sit over the bars; wide, beside them. With no activities yet it
 * folds to one row with Add, which opens the shell's Add ([LocalShellAdd]) where the shell offers one, else [addItems] in a menu; the
 * week's first activity opens it on [StripMotion]. A screen reader reads it as one sentence ([YourWeekTexts.spoken]).
 *
 * What it says and draws is [YourWeekTexts]', which the native card draws too.
 */
@Composable
fun YourWeekCard(
    week: WeekSummary,
    addLabel: String,
    addItems: ImmutableList<AppMenuItem>,
    modifier: Modifier = Modifier,
    /** The web feed's side column (ui/web-shell): the week's time beside small bars, in a card too narrow for the figures. */
    compact: Boolean = false,
    /** Opens what the card sums up (Goals, from the web's side column); null leaves the card inert. */
    onClick: (() -> Unit)? = null,
) {
    val colors = shellColors()
    val dark = LocalDarkTheme.current
    val units = LocalUnitSystem.current
    val spoken = YourWeekTexts.spoken(week, units).string()
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .testTag(YOUR_WEEK_TAG)
            .clip(CARD_SHAPE)
            .background(colors.dusk)
            .then(if (dark) Modifier.border(BorderStroke(1.dp, colors.hairline), CARD_SHAPE) else Modifier)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick).handCursor() else Modifier)
            .animateContentSize(StripMotion.size),
    ) {
        val wide = maxWidth >= WIDE_MIN
        when {
            YourWeekTexts.folded(week) -> Folded(spoken, addLabel, addItems, colors)
            compact -> Compact(week, spoken, colors)
            else -> Full(week, spoken, wide, colors)
        }
    }
}

@Composable
private fun Folded(spoken: String, addLabel: String, addItems: ImmutableList<AppMenuItem>, colors: ShellColors) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = FOLDED_HEIGHT).padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken }) {
            Kicker(colors)
            Text(YourWeekTexts.nothingYet().string(), style = MaterialTheme.typography.bodySmall, color = colors.onDuskMuted)
        }
        FoldedAdd(addLabel, addItems, colors)
    }
}

/** The folded card's Add: the shell's own choices where it offers them, else a menu of [items]. */
@Composable
private fun FoldedAdd(label: String, items: ImmutableList<AppMenuItem>, colors: ShellColors) {
    val shellAdd = LocalShellAdd.current
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            // At least 48dp to touch, the visible pill inside it.
            Modifier.minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(colors.selected)
                .clickable(role = Role.Button, onClickLabel = null) { if (shellAdd != null) shellAdd.expanded = true else open = true }
                .handCursor()
                .clearAndSetSemantics { contentDescription = label }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlatformIcon(AppIcon.Add, null, tint = colors.onDusk, size = 18.dp)
            Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = colors.onDusk)
        }
        AppMenu(expanded = open, onDismiss = { open = false }, items = items)
    }
}

@Composable
private fun Full(week: WeekSummary, spoken: String, wide: Boolean, colors: ShellColors) {
    val bars = YourWeekTexts.bars(week).toImmutableList()
    val semantics = Modifier.clearAndSetSemantics { contentDescription = spoken }
    if (wide) {
        // The heading spans the card, so the dates end it as they do narrow; the figures and the bars share the row under it, their
        // labels and initials along one line.
        Column(semantics.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Heading(week, colors)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Box(Modifier.weight(1f)) { Figures(week, colors) }
                Spacer(Modifier.width(28.dp))
                DayBars(bars, colors, Modifier.weight(1f, fill = false).widthIn(max = BARS_MAX_WIDTH))
            }
        }
    } else {
        Column(semantics.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Heading(week, colors)
            Figures(week, colors)
            DayBars(bars, colors, Modifier.fillMaxWidth().padding(top = 2.dp))
        }
    }
}

/** The side column's card: the heading, then the week's time beside the days' bars at half height. */
@Composable
private fun Compact(week: WeekSummary, spoken: String, colors: ShellColors) {
    val units = LocalUnitSystem.current
    val time = YourWeekTexts.figures(week, units).first()
    Column(
        Modifier.clearAndSetSemantics { contentDescription = spoken }.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Heading(week, colors)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(
                    time.value.string(),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.onDusk,
                    maxLines = 1,
                )
                Text(time.label.string(), style = MaterialTheme.typography.labelSmall, color = colors.onDuskMuted, maxLines = 1)
            }
            Spacer(Modifier.width(16.dp))
            DayBars(YourWeekTexts.bars(week).toImmutableList(), colors, Modifier.width(COMPACT_BARS_WIDTH), barMax = COMPACT_BAR_MAX)
        }
    }
}

/** "Your week" and the week's dates. */
@Composable
private fun Heading(week: WeekSummary, colors: ShellColors) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Kicker(colors, Modifier.weight(1f))
        Text(YourWeekTexts.dates(week).string(), style = MaterialTheme.typography.labelMedium, color = colors.onDuskMuted)
    }
}

/** Time, Distance and Activities, each value over its label. */
@Composable
private fun Figures(week: WeekSummary, colors: ShellColors) {
    val units = LocalUnitSystem.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        YourWeekTexts.figures(week, units).forEach { figure ->
            Column(Modifier.weight(1f)) {
                Text(
                    figure.value.string(),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.onDusk,
                    maxLines = 1,
                )
                Text(figure.label.string(), style = MaterialTheme.typography.labelSmall, color = colors.onDuskMuted, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Kicker(colors: ShellColors, modifier: Modifier = Modifier) {
    Text(
        YourWeekTexts.kicker().string(),
        modifier,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = colors.onDusk,
    )
}

/** The seven days' bars, Monday first, each over its initial: past days violet, today white and its initial bold, later days faint. */
@Composable
private fun DayBars(bars: ImmutableList<WeekBar>, colors: ShellColors, modifier: Modifier = Modifier, barMax: Dp = BAR_MAX) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(BAR_GAP)) {
        bars.forEach { bar ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(barMax), contentAlignment = Alignment.BottomCenter) {
                    val height = if (bar.active) barMax * bar.fraction.toFloat() else EMPTY_BAR
                    Box(
                        Modifier.fillMaxWidth().height(height.coerceAtLeast(EMPTY_BAR)).clip(BAR_SHAPE).background(barColor(bar, colors)),
                    )
                }
                Spacer(Modifier.height(6.dp))
                val today = bar.day == WeekDayWhen.Today
                Text(
                    bar.initial.string(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (today) FontWeight.Bold else FontWeight.Normal),
                    color = if (today) colors.onDusk else colors.onDuskMuted,
                )
            }
        }
    }
}

private fun barColor(bar: WeekBar, colors: ShellColors) =
    when {
        bar.day == WeekDayWhen.Today -> colors.barToday
        bar.day == WeekDayWhen.Future -> colors.barFuture
        bar.active -> colors.barPast
        else -> colors.barEmpty
    }

/** The card's test tag. */
const val YOUR_WEEK_TAG = "yourWeek"

private val CARD_SHAPE = RoundedCornerShape(20.dp)
private val FOLDED_HEIGHT = 56.dp
private val BAR_MAX: Dp = 48.dp
private val COMPACT_BAR_MAX: Dp = 28.dp
private val COMPACT_BARS_WIDTH: Dp = 140.dp
private val EMPTY_BAR = 4.dp
private val BAR_GAP = 6.dp
private val BAR_SHAPE = RoundedCornerShape(4.dp)
private val BARS_MAX_WIDTH = 360.dp

/**
 * From this wide the figures sit beside the bars: a card in a window of 600dp (Material's medium class, ui/window-layout) less the page's
 * margins.
 */
private val WIDE_MIN = 560.dp
