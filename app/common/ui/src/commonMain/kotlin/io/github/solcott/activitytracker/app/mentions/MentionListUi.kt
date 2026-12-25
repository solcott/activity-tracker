package io.github.solcott.activitytracker.app.mentions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.PlaceMark
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.FootCover
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.LocalFootCover
import io.github.solcott.activitytracker.app.ui.adaptive.coveredByFoot
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import kotlin.math.roundToInt

/**
 * [content], the bar that holds a field, with [mentions]' list as a card right above it while it's open, over whatever is behind
 * (feed/mentions, "The list never moves the field"): the bar measures as if the list weren't there. The card takes [listModifier]'s width
 * and at most four and a half rows' height, less where the window has less, and scrolls. [content] must not be inside something that clips.
 */
@Composable
fun UnderMentionList(
    mentions: MentionPickerState?,
    highlight: MentionHighlight,
    modifier: Modifier = Modifier,
    listModifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(
        content = {
            Box { content() }
            Box { AnnouncedList(mentions, highlight, listModifier) }
            // The page's ground from the card's lower corners down to the bar, so what is behind doesn't show cut off between the two. As
            // wide as the card: beside it, a wide page's comments go on down to the bar.
            val ground = if (mentions?.open == true) MaterialTheme.colorScheme.background else Color.Transparent
            Box { Box(listModifier.fillMaxSize().background(ground)) }
        },
        modifier = modifier,
    ) { (bar, list, ground), constraints ->
        val placedBar = bar.measure(constraints)
        val gap = LIST_GAP.roundToPx()
        val room = constraints.maxHeight - placedBar.height - gap - LIST_CLEARANCE.roundToPx()
        val most = if (constraints.hasBoundedHeight) room.coerceAtLeast(0) else constraints.maxHeight
        val placedList = list.measure(constraints.copy(minHeight = 0, maxHeight = most))
        val placedGround = ground.measure(Constraints.fixed(placedBar.width, gap + LIST_CORNER.roundToPx()))
        layout(placedBar.width, placedBar.height) {
            placedGround.place(0, -placedGround.height)
            placedBar.place(0, 0)
            placedList.place(0, -gap - placedList.height)
        }
    }
}

/**
 * A form's page or sheet, [content], with [mentions]' list over its foot while it's open: just above the keyboard, as wide as the cards of
 * what scrolls ([coveredByFoot]), [inset] from its sides (feed/mentions, "The list in a form"). It covers a save bar, [ground] and all, so
 * no part of the bar shows beside or under it, and is as many whole rows as fit under the line being written, at least one. With a pointer
 * the list hangs from its field instead ([MentionTextField]).
 */
@Composable
fun MentionHost(
    mentions: MentionPickerState?,
    modifier: Modifier = Modifier,
    inset: Dp = 16.dp,
    ground: Color = MaterialTheme.colorScheme.background,
    content: @Composable () -> Unit,
) {
    // The same for a phone and a pointer, so the page keeps its state whatever it's drawn for.
    val cover = remember { FootCover() }
    val atFoot = mentions.takeIf { !LocalUiPlatform.current.hasPointer }
    // What is at the sides, the page says itself ([FootCover.leftInset]).
    val insets = WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom)
    val open = atFoot?.open == true
    if (!open) SideEffect { cover.placed(null) }
    Layout(
        content = {
            Box { CompositionLocalProvider(LocalFootCover provides cover, content = content) }
            Box(Modifier.windowInsetsPadding(insets)) {
                Box(Modifier.readableWidth(inset = inset).padding(start = inset, end = inset, bottom = LIST_GAP)) {
                    AnnouncedList(
                        atFoot,
                        rememberMentionHighlight(atFoot),
                        Modifier.fillMaxWidth().onGloballyPositioned(cover::placed),
                        wholeRows = true,
                    )
                }
            }
            // As tall as what of the insets no sheet around this has made room for yet.
            Box(Modifier.windowInsetsPadding(insets))
            // Under the list, over what is left of the page: it takes the taps too, since what it covers can't be seen.
            Box(if (open) Modifier.background(ground).pointerInput(Unit) { detectTapGestures {} } else Modifier)
        },
        modifier = modifier,
    ) { (page, list, below, under), constraints ->
        val placedPage = page.measure(constraints)
        val scrolls = cover.viewport
        val placedBelow = below.measure(Constraints(maxHeight = placedPage.height))
        val least = placedBelow.height + LEAST_LIST.roundToPx()
        val room = maxOf(placedPage.height - (LIST_CLEARANCE + LINE).roundToPx(), least)
        val width = scrolls?.width?.roundToInt()?.takeIf { it > 0 } ?: placedPage.width
        val clearOfLeft = cover.leftInset.roundToInt()
        val clear = (width - clearOfLeft - cover.rightInset.roundToInt()).coerceAtLeast(0)
        val placedList = list.measure(Constraints(maxWidth = clear, maxHeight = room))
        layout(placedPage.width, placedPage.height) {
            placedPage.place(0, 0)
            val origin = coordinates?.positionInRoot() ?: Offset.Zero
            val left = scrolls?.left?.minus(origin.x)?.roundToInt() ?: 0
            if (open) {
                // From where the page's bar starts, or the card's lower corners when they are higher.
                val corners = placedPage.height - placedBelow.height - (LIST_GAP + LIST_CORNER).roundToPx()
                val top = minOf(cover.bar?.minus(origin.y)?.roundToInt() ?: corners, corners)
                under.measure(Constraints.fixed(width, (placedPage.height - top).coerceAtLeast(0))).place(left, top)
            }
            placedList.place(left + clearOfLeft, placedPage.height - placedList.height)
        }
    }
}

/** [mentions]' list in its [frame] while it's open, and what a screen reader hears of it. */
@Composable
internal fun AnnouncedList(
    mentions: MentionPickerState?,
    highlight: MentionHighlight,
    modifier: Modifier = Modifier,
    wholeRows: Boolean = false,
    frame: @Composable (list: @Composable () -> Unit) -> Unit = { it() },
) {
    if (mentions == null) return
    // There before the list is, so a screen reader hears it open: how many suggestions there are, then nothing once closed.
    val announced = mentions.announced?.string().orEmpty()
    Box(
        Modifier.size(1.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = announced
        },
    )
    KeepArrowsFromBrowser(mentions.open)
    if (mentions.open) frame { MentionList(mentions, highlight, wholeRows, modifier) }
}

/** The list's card. With [wholeRows], one with too little height for four and a half rows ends after a whole one, so none is cut. */
@Composable
private fun MentionList(mentions: MentionPickerState, highlight: MentionHighlight, wholeRows: Boolean, modifier: Modifier = Modifier) {
    var rowHeight by remember { mutableIntStateOf(0) }
    AppCard(modifier.testTag(TestTags.MENTION_LIST)) {
        // From the top again whenever the rows change, where the best matches are.
        val scroll = key(mentions.rows) { rememberScrollState() }
        val height = Modifier.heightIn(max = LIST_MAX).then(if (wholeRows) Modifier.wholeRows { rowHeight } else Modifier)
        Column(Modifier.fillMaxWidth().then(height).verticalScroll(scroll).padding(vertical = LIST_PADDING)) {
            mentions.rows.forEachIndexed { index, row ->
                key(row.key) {
                    Box(if (index == 0) Modifier.onSizeChanged { rowHeight = it.height } else Modifier) {
                        MentionListRow(row, row.key == highlight.key) { mentions.eventSink(MentionEvent.Pick(row.key)) }
                    }
                }
            }
        }
    }
}

/** As many rows of [rowHeight] as fit, and at least one, where there is less room than the list takes at most. */
private fun Modifier.wholeRows(rowHeight: () -> Int): Modifier = layout { measurable, constraints ->
    val row = rowHeight()
    val padding = LIST_PADDING.roundToPx()
    val short = row > 0 && constraints.maxHeight < LIST_MAX.roundToPx()
    val most = if (short) maxOf((constraints.maxHeight - padding * 2) / row, 1) * row + padding * 2 else constraints.maxHeight
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = most))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/**
 * One suggestion: a person's picture or a place's mark, both in one slot so every name lines up, its name in semibold and a muted line
 * under it. One that can't be picked is dimmed, but not its line, which says why. A screen reader reads the row as one phrase.
 */
@Composable
private fun MentionListRow(row: MentionRow, highlighted: Boolean, onPick: () -> Unit) {
    val spoken = row.spoken.string()
    val view = remember { BringIntoViewRequester() }
    LaunchedEffect(highlighted) { if (highlighted) view.bringIntoView() }
    val placement = HighlightPlacement.Gutter
    val shown = if (row.available) 1f else DIMMED
    AppItemRow(
        title = {
            Text(
                row.name.string(),
                Modifier.alpha(shown),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier =
            Modifier.fillMaxWidth()
                .bringIntoViewRequester(view)
                // Outside the inset, so a screen reader's focus is around the whole row.
                .clearAndSetSemantics {
                    contentDescription = spoken
                    role = Role.Button
                    // Said only of the row the keys are on: "not selected" before every other says nothing.
                    if (highlighted) selected = true
                    if (row.available) onClick { onPick().let { true } } else disabled()
                }
                .highlight(selected = highlighted, placement = placement)
                // A click leaves the cursor in the field, to write on; the keys reach a row through the field too.
                .focusProperties { canFocus = false }
                .then(if (row.available) Modifier.clickable(role = Role.Button, onClick = onPick) else Modifier)
                .highlightInset(clickable = row.available, placement = placement),
        placement = null,
        lineSpacing = 0.dp,
        leading = {
            Box(Modifier.width(PICTURE).alpha(shown), contentAlignment = Alignment.Center) {
                when (row) {
                    is MentionRow.Person ->
                        Avatar(row.account.avatar, spoken, PICTURE, blur = ModerationDecision.mediaOf(null, row.account.labels))
                    is MentionRow.Place -> PlaceMark(row.mark, showUnrated = true)
                }
            }
        },
    ) {
        row.line?.let {
            Text(
                it.string(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A person's picture, and the slot a place's mark is centred in. */
private val PICTURE = 36.dp

/** Between the list and the bar under it. */
internal val LIST_GAP = 8.dp

/** How far up the card's lower corners curve. */
private val LIST_CORNER = 16.dp

/** Four rows and half of the fifth, so a longer list shows that it scrolls. */
internal val LIST_MAX = 260.dp

/** Above its first row and under its last. */
private val LIST_PADDING = 8.dp

/** One row with the list's padding and the gap under it: what shows however little room there is. */
private val LEAST_LIST = 84.dp

/** The line being written, over the list. */
private val LINE = 32.dp

/** What the list leaves free above it: the page's own bar. */
private val LIST_CLEARANCE = 72.dp

/** How strongly someone who can't be mentioned shows. */
private const val DIMMED = 0.5f
