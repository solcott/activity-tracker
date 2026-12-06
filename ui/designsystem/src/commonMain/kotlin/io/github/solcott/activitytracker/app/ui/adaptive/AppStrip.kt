package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.detail_section_collapsed
import io.github.solcott.activitytracker.composeApp.resources.detail_section_expanded
import org.jetbrains.compose.resources.stringResource

/**
 * The one chevron of everything that opens in place: [AppIcon.ChevronDown], turned half way round on [StripMotion.turn] when [open], in the
 * muted text colour. Only a picture of the state its row announces, so it has no description.
 */
@Composable
fun AppStripChevron(open: Boolean, modifier: Modifier = Modifier) {
    val turn by animateFloatAsState(if (open) HALF_TURN else 0f, StripMotion.turn)
    PlatformIcon(AppIcon.ChevronDown, null, modifier.graphicsLayer { rotationZ = turn }, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * Makes a row the one control that opens and closes what follows it: a button that announces whether it's expanded or collapsed and offers
 * the matching expand or collapse action. Put it after the row's highlight and before its inset.
 */
@Composable
fun Modifier.stripToggle(open: Boolean, onToggle: () -> Unit, onClickLabel: String? = null): Modifier {
    val state = stringResource(if (open) Res.string.detail_section_expanded else Res.string.detail_section_collapsed)
    return clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onToggle).handCursor().semantics {
        stateDescription = state
        if (open) {
            collapse {
                onToggle()
                true
            }
        } else {
            expand {
                onToggle()
                true
            }
        }
    }
}

/**
 * A card of strips split by [AppStripDivider]s, as Edit profile's details, the zone pages and the activity page's strips are: an [AppCard]
 * with the 16dp side padding a strip's text lines up with, and none above or below, so each strip's highlight fills the card to its edges
 * ([HighlightPlacement.Fill]; DESIGN.md "Card rows"). A row of its own in one takes that placement too.
 */
@Composable
fun AppStripCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    AppCard(modifier) { Column(Modifier.padding(horizontal = AppHighlight.CardHorizontal), content = content) }
}

/** An [AppStripCard] of [items], each drawn by [row] and split from the one before by an [AppStripDivider]. */
@Composable
inline fun <T> AppStripCard(
    items: Iterable<T>,
    modifier: Modifier = Modifier,
    crossinline row: @Composable ColumnScope.(index: Int, item: T) -> Unit,
) {
    AppStripCard(modifier) { AppStripRows(items) { index, item -> row(index, item) } }
}

/** [items] as rows of an [AppStripCard], each drawn by [row] and split from the one before by an [AppStripDivider]. */
@Composable
inline fun <T> ColumnScope.AppStripRows(items: Iterable<T>, row: @Composable ColumnScope.(index: Int, item: T) -> Unit) {
    items.forEachIndexed { index, item ->
        if (index > 0) AppStripDivider()
        row(index, item)
    }
}

/** The 1dp `outlineVariant` line between two strips of an [AppStripCard]. */
@Composable
fun AppStripDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

/**
 * One strip of an [AppStripCard]: anything [leading] (a report's author's avatar), [title] in `bodyLarge` over [summary], muted and at most
 * [summaryMaxLines] lines (two unless the whole of it matters: an author's note), anything [trailing] (who sees it), and an
 * [AppStripChevron]. The whole row is one control ([stripToggle]) with a highlight filling the card to its edges. A [note] about the group
 * (a warning that it changed) shows under the row whether it's open or not. [onClickLabel] says what a tap does where "expand" alone
 * wouldn't, and [rowModifier] reaches the row itself (a test tag). Open, [content] grows out from under the row on [StripMotion]; with no
 * [content], what it opens lives outside the card (the trail page's detail cards). A strip that has nothing to open yet ([opens] false: a
 * dive site with no conditions) is the title and summary alone, with no chevron and no control.
 */
@Composable
fun AppSummaryStrip(
    title: String,
    summary: String?,
    isOpen: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    rowModifier: Modifier = Modifier,
    leading: (@Composable RowScope.() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    note: (@Composable () -> Unit)? = null,
    onClickLabel: String? = null,
    opens: Boolean = true,
    muted: Boolean = false,
    summaryMaxLines: Int = 2,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    Column(modifier) {
        val row = rowModifier.fillMaxWidth().highlight(placement = HighlightPlacement.Fill)
        Row(
            (if (opens) row.stripToggle(isOpen, onToggle, onClickLabel) else row.semantics(mergeDescendants = true) {}).highlightInset(
                clickable = opens,
                placement = HighlightPlacement.Fill,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke(this)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
                )
                summary?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = summaryMaxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            trailing?.invoke(this)
            if (opens) AppStripChevron(isOpen)
        }
        note?.let { Box(Modifier.padding(bottom = 12.dp)) { it() } }
        if (content != null && opens) {
            AnimatedVisibility(visible = isOpen, enter = StripMotion.enter, exit = StripMotion.exit) {
                Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
            }
        }
    }
}

private const val HALF_TURN = 180f
