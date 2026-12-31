package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.boards.RowGap
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.OnPodiumGold
import io.github.solcott.activitytracker.app.ui.adaptive.PodiumGold
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.isLargeText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.rank_board_you
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import org.jetbrains.compose.resources.stringResource

/**
 * One athlete's place on a board: [rank], as `RankBoardTexts.rank` writes it (on a gold medallion when [accented]), avatar and name,
 * [detail] under it and [note] under that, and [value] at the end in figures of equal width, kept whole while the name wraps, with how far
 * it is behind first ([gap], "+0:15") muted under it. The viewer's [own] row is tinted, its name heavier, and it says "You" to
 * accessibility services. A row in a group of rows takes [HighlightPlacement.Row] as its [placement], so its tint and highlight fill the
 * card's width. Without [showsRank] the rank cell is left out (a route's ascents, climbing/route-ticks). [trailing], when given, is drawn
 * at the end in [value]'s place (an ascent's result chip). A [badge] after [detail] marks the entry (a race effort's Race mark). At large
 * text what stands at the end goes under the words, still at the trailing edge, so no name breaks apart beside it.
 */
@Composable
@Suppress("LongParameterList") // A board row's parts.
fun RankRow(
    rank: String,
    accented: Boolean,
    athlete: ProfileViewBasic,
    detail: String?,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    own: Boolean = false,
    note: String? = null,
    placement: HighlightPlacement = HighlightPlacement.Bleed,
    gap: RowGap? = null,
    showsRank: Boolean = true,
    badge: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val name = LabelText.name(athlete).string()
    val you = stringResource(Res.string.rank_board_you)
    val large = isLargeText()
    val end: @Composable () -> Unit = trailing ?: { RankValue(value, gap) }
    Row(
        modifier
            .fillMaxWidth()
            .highlight(placement = placement)
            // The athlete's own place: a "you" marker, not a selection, so it keeps its own tint inside the highlight's shape.
            .then(if (own) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = OWN_ROW_TINT)) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { if (own) stateDescription = you }
            .highlightInset(placement = if (placement == HighlightPlacement.Row) placement else HighlightPlacement.Inside),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Without a rank cell the avatar leads.
        if (showsRank) RankMark(rank, accented, Modifier.widthIn(min = maxOf(RANK_WIDTH, medallionSize())))
        Avatar(athlete, 36.dp)
        Column(Modifier.weight(1f)) {
            Text(breakingAtHyphens(name), style = MaterialTheme.typography.bodyLarge, fontWeight = if (own) FontWeight.SemiBold else null)
            // A mark after the date, such as a race effort's (segments/segment-leaderboards), under it where the line is too short for
            // both.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                badge?.let { MarkBadge(it) }
            }
            note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (large) Box(Modifier.align(Alignment.End).padding(top = 4.dp)) { end() }
        }
        if (!large) end()
    }
}

/** [name], which may wrap after its hyphens: Android's own wrapping won't, and splits a long double name inside a word instead. */
internal fun breakingAtHyphens(name: String): String = name.replace("-", "-\u200B")

/** A row's [value], whole on one line, with its [gap] to first under it. */
@Composable
private fun RankValue(value: String, gap: RowGap?) {
    Column(horizontalAlignment = Alignment.End) {
        Text(
            value,
            Modifier.testTag(RankRowValueTag),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
        gap?.let {
            val spoken = it.spoken.string()
            Text(
                it.short.string(),
                Modifier.semantics { contentDescription = spoken },
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * A row's rank, at its cell's centre: an accented one on a gold medallion, the same in light and dark, else the plain number (DESIGN.md
 * "Winner's band").
 */
@Composable
private fun RankMark(rank: String, accented: Boolean, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        val number: @Composable (Color) -> Unit = {
            Text(
                rank,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = it,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (accented) {
            // A circle at any text size: it grows with the text, and the digit's line box may overhang it.
            Box(
                Modifier.size(medallionSize()).background(PodiumGold, CircleShape).testTag(RankRowMedallionTag),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.wrapContentSize(unbounded = true)) { number(OnPodiumGold) }
            }
        } else {
            number(MaterialTheme.colorScheme.onSurface)
        }
    }
}

private val MEDALLION_SIZE = 28.dp

/** A medallion's size at the text's scale, which the rank cell widens for. */
@Composable @ReadOnlyComposable private fun medallionSize(): Dp = MEDALLION_SIZE * LocalDensity.current.fontScale.coerceAtLeast(1f)

/** The least width of a [RankRow]'s rank cell, so names line up whatever the rank. */
private val RANK_WIDTH = 36.dp

/** The test tag of an accented [RankRow]'s medallion. */
const val RankRowMedallionTag = "rank-row-medallion"

/**
 * How strongly the viewer's own row is washed in the brand colour: lighter than `primaryContainer`, the avatar placeholder's circle, so the
 * circle still shows on it, as iOS tints its row.
 */
private const val OWN_ROW_TINT = 0.08f

/** The test tag of a [RankRow]'s value. */
const val RankRowValueTag = "rank-row-value"
