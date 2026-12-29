package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Whether this content sits on the page ([AppGroup]) rather than in a surface, so a row takes the page's highlight, not a card's. */
internal val LocalOnPage = compositionLocalOf { false }

/**
 * A group of content on the page itself, with no outline, fill or shadow (ui/card-pages): the gap above it, its [title] when it has one
 * ([AppGroupHeader]), then [content] on the page's gutter. It owns the space over itself ([top]), so a page of groups adds none between
 * them; pass 0dp for the first thing on a page. An [inset] of 0dp suits a group in a column that pads itself.
 */
@Composable
fun AppGroup(
    modifier: Modifier = Modifier,
    title: String? = null,
    detail: String? = null,
    help: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    top: Dp = if (title != null) PageRhythm.SectionGap else PageRhythm.GroupGap,
    inset: Dp = PageRhythm.Gutter,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().padding(top = top)) {
        title?.let { AppGroupHeader(it, detail = detail, help = help, trailing = trailing, top = 0.dp, inset = inset) }
        CompositionLocalProvider(LocalOnPage provides true) {
            Column(Modifier.fillMaxWidth().padding(horizontal = inset), verticalArrangement = verticalArrangement, content = content)
        }
    }
}

/** An [AppGroup] of [items], each drawn by [row] and split from the one before by an [AppStripDivider]. */
@Composable
inline fun <T> AppRowGroup(
    items: Iterable<T>,
    modifier: Modifier = Modifier,
    title: String? = null,
    detail: String? = null,
    help: String? = null,
    noinline trailing: (@Composable RowScope.() -> Unit)? = null,
    top: Dp = if (title != null) PageRhythm.SectionGap else PageRhythm.GroupGap,
    inset: Dp = PageRhythm.Gutter,
    crossinline row: @Composable ColumnScope.(index: Int, item: T) -> Unit,
) {
    AppGroup(modifier, title, detail, help, trailing, top, inset) { AppStripRows(items) { index, item -> row(index, item) } }
}

/**
 * One row of an [AppRowGroup] drawn a row at a time in a lazy list, on the page as the group draws it: a hairline over every row but the
 * [first]. An [inset] of 0dp suits a list that already insets its content.
 */
@Composable
fun AppGroupRow(
    first: Boolean,
    modifier: Modifier = Modifier,
    inset: Dp = PageRhythm.Gutter,
    content: @Composable ColumnScope.() -> Unit,
) {
    AppGroup(modifier, top = 0.dp, inset = inset) {
        if (!first) AppStripDivider()
        content()
    }
}

/** A group heading's text button ("All goals", "Clear"), as [AppGroupHeader]'s `trailing`: its label ends where the page's text does. */
@Composable
fun AppGroupAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    AppTextButton(onClick = onClick, modifier.offset(x = AppHighlight.Horizontal), enabled = enabled) { Text(label) }
}

/**
 * The heading of an [AppGroup], or of a run of list items that make one group (a day's activities): [title] as a heading to screen readers,
 * a muted [detail] on its line while it fits ("9 sets · 96 reps") and under it otherwise, [help] under both, and [trailing] (a count, a
 * small action) at the end. [gap] is the space under it, less for a first row whose own height keeps some.
 */
@Composable
fun AppGroupHeader(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    help: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    top: Dp = PageRhythm.SectionGap,
    inset: Dp = PageRhythm.Gutter,
    gap: Dp = PageRhythm.HeadingGap,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.fillMaxWidth().padding(start = inset, end = inset, top = top, bottom = gap),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    title,
                    Modifier.alignByBaseline().semantics { heading() },
                    color = MaterialTheme.colorScheme.onSurface,
                    style = PageRhythm.heading,
                )
                detail?.let { Text(it, Modifier.alignByBaseline(), color = muted, style = MaterialTheme.typography.bodyMedium) }
            }
            trailing?.invoke(this)
        }
        help?.let { Text(it, color = muted, style = MaterialTheme.typography.bodySmall) }
    }
}
