package io.github.solcott.activitytracker.app.mentions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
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
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.PlaceMark
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.moderation.ModerationDecision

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
            // wide
            // as the card: beside it, a wide page's comments go on down to the bar.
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

/** [mentions]' list while it's open, and what a screen reader hears of it. */
@Composable
private fun AnnouncedList(mentions: MentionPickerState?, highlight: MentionHighlight, modifier: Modifier = Modifier) {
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
    if (mentions.open) MentionList(mentions, highlight, modifier)
}

@Composable
private fun MentionList(mentions: MentionPickerState, highlight: MentionHighlight, modifier: Modifier = Modifier) {
    AppCard(modifier.testTag(TestTags.MENTION_LIST)) {
        // From the top again whenever the rows change, where the best matches are.
        val scroll = key(mentions.rows) { rememberScrollState() }
        Column(Modifier.fillMaxWidth().heightIn(max = LIST_MAX).verticalScroll(scroll).padding(vertical = 8.dp)) {
            mentions.rows.forEach { row ->
                key(row.key) { MentionListRow(row, row.key == highlight.key) { mentions.eventSink(MentionEvent.Pick(row.key)) } }
            }
        }
    }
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
private val LIST_GAP = 8.dp

/** How far up the card's lower corners curve. */
private val LIST_CORNER = 16.dp

/** Four rows and half of the fifth, so a longer list shows that it scrolls. */
private val LIST_MAX = 260.dp

/** What the list leaves free above it: the page's own bar. */
private val LIST_CLEARANCE = 72.dp

/** How strongly someone who can't be mentioned shows. */
private const val DIMMED = 0.5f
