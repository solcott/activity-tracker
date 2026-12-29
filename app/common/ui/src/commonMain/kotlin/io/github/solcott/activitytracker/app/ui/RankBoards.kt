package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.boards.BoardChoice
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.flushEnd
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.club_stats_list_me
import io.github.solcott.activitytracker.composeApp.resources.leaderboard_your_place
import io.github.solcott.activitytracker.composeApp.resources.mayors_mayor
import io.github.solcott.activitytracker.composeApp.resources.rank_board_you
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.uistate.PagedState
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

// Pieces of a ranked board (segments' leaderboards and Mayors, dive sites' Regulars) shared by the features that show one.

/**
 * A board's [choice] as an [AppMenuChip] of its options, selected while the choice narrows the board; its label alone when there is nothing
 * to choose (segments/segment-leaderboards).
 */
@Composable
fun BoardChoiceChip(choice: BoardChoice, onSelect: (String?) -> Unit, modifier: Modifier = Modifier) {
    if (!choice.offersMenu) {
        Text(choice.label.string(), modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.labelLarge)
        return
    }
    AppMenuChip(
        label = choice.label.string(),
        selected = choice.narrows,
        items =
            choice.options.map { AppMenuItem(it.label.string(), checked = choice.isChosen(it)) { onSelect(it.value) } }.toImmutableList(),
        modifier = modifier,
    )
}

/**
 * One athlete's place on a board: [rank], as `RankBoardTexts.rank` writes it (in the accent colour when [accented]; a crown for a [crowned]
 * Mayor), avatar and name, [detail] under it and [note] under that, and [value] at the end in figures of equal width, kept whole while the
 * name wraps, with a muted [valueLabel] under it ("of 24 laps"). The viewer's [own] row is tinted, its name heavier, and it says "You" to
 * accessibility services. A row in a group of rows takes [HighlightPlacement.Row] as its [placement], so its tint and highlight fill the
 * card's width. Without [showsRank] the rank cell is left out (a route's ascents, climbing/route-ticks). [trailing], when given, is drawn
 * at the end in [value]'s place (an ascent's result chip). A [badge] after [detail] marks the entry (a race effort's Race mark).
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
    crowned: Boolean = false,
    placement: HighlightPlacement = HighlightPlacement.Bleed,
    valueLabel: String? = null,
    showsRank: Boolean = true,
    badge: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val name = LabelText.name(athlete).string()
    val you = stringResource(Res.string.rank_board_you)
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
        if (showsRank && crowned) {
            CrownMedallion(Modifier.width(RANK_WIDTH))
        } else if (showsRank) {
            Text(
                rank,
                Modifier.width(RANK_WIDTH),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (accented) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                // Centred, so every rank and the Mayor's crown share one centre line.
                textAlign = TextAlign.Center,
            )
        }
        Avatar(athlete, 36.dp)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = if (own) FontWeight.SemiBold else null)
            // A mark after the date, such as a race effort's (segments/segment-leaderboards).
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                badge?.let { MarkBadge(it) }
            }
            note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (trailing != null) {
            trailing()
        } else {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    value,
                    Modifier.testTag(RankRowValueTag),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
                valueLabel?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

/**
 * The Mayor's mark in a [RankRow]'s rank cell (segments/segment-mayors): a crown in the accent's container colour, said as "Mayor", at the
 * cell's centre like a rank number.
 */
@Composable
private fun CrownMedallion(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(28.dp).background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape).testTag(RankRowCrownTag),
            contentAlignment = Alignment.Center,
        ) {
            PlatformIcon(
                AppIcon.Crown,
                stringResource(Res.string.mayors_mayor),
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                size = 18.dp,
            )
        }
    }
}

/** The width of a [RankRow]'s rank cell, so names line up whatever the rank. */
private val RANK_WIDTH = 36.dp

/** The test tag of a crowned [RankRow]'s medallion. */
const val RankRowCrownTag = "rank-row-crown"

/**
 * How strongly the viewer's own row is washed in the brand colour: lighter than `primaryContainer`, the avatar placeholder's circle, so the
 * circle still shows on it, as iOS tints its row.
 */
private const val OWN_ROW_TINT = 0.08f

/** The test tag of a [RankRow]'s value. */
const val RankRowValueTag = "rank-row-value"

/**
 * A board's choices as one row of chips under the screen's bar (segments/segment-leaderboards), scrolling sideways when they don't fit and
 * never wrapping, so the board's first row always starts at the same place. Give it to [ListScreen]'s `header`.
 */
@Composable
fun BoardChipRow(modifier: Modifier = Modifier, chips: @Composable RowScope.() -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag(BoardChipRowTag),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = chips,
    )
}

/** The test tag of a [BoardChipRow]. */
const val BoardChipRowTag = "board-chip-row"

/** A board's [choice] as filter chips, one per option, the chosen one filled (Everyone / Following): it only narrows the list. */
@Composable
fun BoardChips(choice: BoardChoice, onSelect: (String?) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choice.options.forEach { option ->
            AppFilterChip(choice.isChosen(option), onClick = { onSelect(option.value) }, label = { Text(option.label.string()) })
        }
    }
}

/**
 * A board's rows (ui/content-loading): [entries]' refresh status, each entry's [row] split by hairlines, then the next page's spinner or
 * failure, or [emptyText] when the board lists no one. The viewer's own place, when it isn't among them, goes in an [OwnPlaceBar].
 */
@Suppress("LongParameterList") // A paged board's state, its error and retry and the pieces a board fills in.
fun <E : Any> LazyListScope.rankBoardRows(
    entries: PagedState<E, *>,
    errorKind: UiError.Kind,
    onRetry: () -> Unit,
    emptyText: String,
    key: (E) -> Any,
    row: @Composable (E) -> Unit,
) {
    pagedRows(entries, errorKind, onRetry, key, empty = null, row)
    pagedFooter(entries, errorKind, onRetry) {
        EmptyListText(emptyText, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * A rank board's screen (segments' leaderboards and Mayors, a dive site's Regulars): a [ListScreen] titled [title], with [header] under its
 * bar and [top] items over the [rankBoardRows] of [entries], each drawn by [row], which loads the next page at the end, and [bottom] items
 * after them (a race board's footnote); and [ownPlace], the viewer's own row while it isn't among them, in an [OwnPlaceBar].
 */
@Composable
@Suppress("LongParameterList") // A paged board's state, its events and the pieces a board fills in.
fun <E : Any> RankBoardScreen(
    title: String,
    entries: PagedState<E, *>,
    errorKind: UiError.Kind,
    emptyText: String,
    onBack: () -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    key: (E) -> Any,
    ownPlace: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    verticalPadding: Dp = 4.dp,
    header: (@Composable () -> Unit)? = null,
    top: LazyListScope.() -> Unit = {},
    bottom: LazyListScope.() -> Unit = {},
    row: @Composable (E) -> Unit,
) {
    ListScreen(
        title = title,
        onBack = onBack,
        modifier = modifier,
        canLoadMore = entries.canLoadMore,
        onLoadMore = onLoadMore,
        verticalPadding = verticalPadding,
        header = header,
        bottomBar = { OwnPlaceBar(ownPlace) },
    ) {
        top()
        rankBoardRows(entries, errorKind, onRetry, emptyText, key, row)
        bottom()
    }
}

/**
 * A board in brief on its place's page: [title], the [leader] and their [leaderValue], or [noneText] while it has none (nothing when
 * [noneText] is null too, a board that hasn't loaded), and [viewerText], the viewer's own place, when they're on it. It is one control on
 * the page, opening the board. [stacked] puts the value under the name, for a board that shares its row with another ([LeaderCardGap]).
 */
@Composable
@Suppress("LongParameterList") // A summary's parts.
fun LeaderCard(
    title: String,
    leader: ProfileViewBasic?,
    leaderValue: String,
    noneText: String?,
    viewerText: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    stacked: Boolean = false,
) {
    Column(
        modifier.highlight(placement = HighlightPlacement.Bleed).clickable(role = Role.Button, onClick = onClick).highlightInset(),
        verticalArrangement = Arrangement.spacedBy(PageRhythm.HeadingGap),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f, fill = false).semantics { heading() }, style = PageRhythm.heading)
            PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 20.dp)
        }
        if (leader == null) {
            noneText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            val name = LabelText.name(leader).string()
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(leader, 36.dp)
                if (stacked) {
                    Column(Modifier.weight(1f)) {
                        Text(leaderValue, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(leaderValue, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        viewerText?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Between two [LeaderCard]s side by side: room for both rounded highlights. */
val LeaderCardGap: Dp = 24.dp

/** Over a [LeaderCard], whose highlight keeps some of [PageRhythm.SectionGap] itself. */
val LeaderCardTop: Dp = PageRhythm.SectionGap - 8.dp

/**
 * The viewer's own place, fixed under a board's list while it isn't among the rows loaded: "Your place" over [row], their row, on the next
 * surface step with a hairline above it and no shadow. Nothing when there is no [row].
 */
@Composable
fun OwnPlaceBar(row: (@Composable () -> Unit)?, modifier: Modifier = Modifier) {
    row ?: return
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).testTag(OwnPlaceBarTag)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            Modifier.align(Alignment.CenterHorizontally)
                .widthIn(max = ReadableMaxWidth)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
        ) {
            Text(
                stringResource(Res.string.leaderboard_your_place),
                Modifier.padding(horizontal = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            row()
        }
    }
}

/** The test tag of an [OwnPlaceBar]. */
const val OwnPlaceBarTag = "own-place-bar"

/**
 * A member a club's stats leave out (clubs/club-stats): [text], the note saying so, with List me beside it when [onListMe] is given. A
 * member who left every club's stats gets the note alone, since only Settings lists them again.
 */
@Composable
fun NotListedRow(text: String, onListMe: (() -> Unit)?, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        onListMe?.let { AppTextButton(onClick = it, Modifier.flushEnd()) { Text(stringResource(Res.string.club_stats_list_me)) } }
    }
}
