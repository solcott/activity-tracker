package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.solcott.activitytracker.app.boards.BoardLeader
import io.github.solcott.activitytracker.app.boards.RankBoardTexts
import io.github.solcott.activitytracker.app.ui.adaptive.AppHighlight
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.DuskColors
import io.github.solcott.activitytracker.app.ui.adaptive.FocusRing
import io.github.solcott.activitytracker.app.ui.adaptive.LocalPageBleed
import io.github.solcott.activitytracker.app.ui.adaptive.OnPodiumGold
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.PodiumGold
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.adaptive.isLargeText
import io.github.solcott.activitytracker.app.ui.adaptive.pageBleed
import io.github.solcott.activitytracker.app.ui.adaptive.tabular

/**
 * The winner's band (segments/segment-leaderboards, DESIGN.md "Winner's band"), in the first entry's place on a full board: the app's dusk
 * with the athlete's picture, their name (with "You" when it is the viewer's) and the entry's day line (with a race effort's mark), and the
 * time or count as the largest figure on the screen, in gold, led by a Mayor's crown and followed by a count's unit. On a phone it runs
 * across the page with the figure under the name; in a wider window it keeps to the list's width, rounded, with the figure at its trailing
 * edge. The figure never wraps: it shrinks to the width. [onClick] opens what the entry's row would, and a screen reader reads the band as
 * one, in the shared words.
 */
@Composable
fun WinnerBand(leader: BoardLeader, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // The list's text stops short of the page's edge only on a phone, where the band crosses it ([LocalPageBleed]).
    val wide = (LocalPageBleed.current ?: 0.dp) == 0.dp
    val spoken = leader.spoken.string()
    val shape = if (wide) AppHighlight.shape else RectangleShape
    DuskColors {
        val who: @Composable (Modifier) -> Unit = { Who(leader, it) }
        val figure: @Composable (Modifier) -> Unit = { Figure(leader, it) }
        val box =
            modifier
                .pageBleed()
                .fillMaxWidth()
                .testTag(WinnerBandTag)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .clickable(interactionSource = null, indication = FocusRing.indication(shape), role = Role.Button, onClick = onClick)
                .handCursor()
                .semantics(mergeDescendants = true) { contentDescription = spoken }
                .padding(horizontal = 16.dp, vertical = 20.dp)
        if (wide) {
            Row(
                box,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                who(Modifier.weight(1f))
                figure(Modifier)
            }
        } else {
            Column(box, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                who(Modifier)
                figure(Modifier)
            }
        }
    }
}

/** The picture beside the name and day, or over them at large text sizes, where a long name has no room beside it. */
@Composable
private fun Who(leader: BoardLeader, modifier: Modifier = Modifier) {
    // Said by the band as one.
    val silent = modifier.clearAndSetSemantics {}
    val picture: @Composable () -> Unit = {
        Box(Modifier.border(2.dp, Color.White, CircleShape)) { Avatar(leader.athlete, PICTURE_SIZE, name = leader.name.string()) }
    }
    if (isLargeText()) {
        Column(silent, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            picture()
            Names(leader)
        }
    } else {
        Row(silent, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            picture()
            Names(leader)
        }
    }
}

/** The name, "You" after the viewer's own, over the day line. */
@Composable
private fun Names(leader: BoardLeader) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                breakingAtHyphens(leader.name.string()),
                Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (leader.own) {
                Text(
                    RankBoardTexts.you.string(),
                    Modifier.background(PodiumGold, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = OnPodiumGold,
                    maxLines = 1,
                )
            }
        }
        // A race board says the day above, so its band has no line here at all.
        if (leader.day != null || leader.mark != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                leader.day?.let {
                    Text(
                        it.string(),
                        Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                leader.mark?.let { MarkBadge(it.string()) }
            }
        }
    }
}

/** The time or count on one line, shrinking to the width; its size grows with the text only a little, being the largest already. */
@Composable
private fun Figure(leader: BoardLeader, modifier: Modifier = Modifier) {
    // Sized in dp and turned back into sp, which Android's steeper-for-small-text font scaling would otherwise shrink.
    val largest = with(LocalDensity.current) { (FIGURE_SIZE * fontScale.coerceAtMost(FIGURE_MAX_SCALE)).toSp() }
    Row(modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (leader.crowned) {
            PlatformIcon(
                AppIcon.Crown,
                null,
                Modifier.align(Alignment.CenterVertically).testTag(WinnerBandCrownTag),
                tint = PodiumGold,
                size = 32.dp,
            )
        }
        Text(
            leader.figure.string(),
            Modifier.weight(1f, fill = false).alignByBaseline().testTag(WinnerBandFigureTag),
            style = MaterialTheme.typography.displayLarge.copy(lineHeight = FIGURE_LINE).tabular(),
            fontWeight = FontWeight.Bold,
            color = PodiumGold,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = FIGURE_MIN, maxFontSize = largest),
        )
        leader.unit?.let {
            Text(
                it.string(),
                Modifier.alignByBaseline(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = PodiumGold,
                maxLines = 1,
            )
        }
    }
}

private val PICTURE_SIZE = 72.dp

private val FIGURE_SIZE = 56.dp
private const val FIGURE_MAX_SCALE = 1.2f
private val FIGURE_MIN = 20.sp
private val FIGURE_LINE = 1.15.em

/** The test tag of a [WinnerBand]. */
const val WinnerBandTag = "winner-band"

/** The test tag of a [WinnerBand]'s time or count. */
const val WinnerBandFigureTag = "winner-band-figure"

/** The test tag of a [WinnerBand]'s crown, a Mayor's. */
const val WinnerBandCrownTag = "winner-band-crown"
