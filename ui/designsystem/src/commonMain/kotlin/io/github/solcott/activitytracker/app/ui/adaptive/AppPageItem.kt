package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.theme.LocalDarkTheme

/**
 * How far the page's edge is from its text while the column fills a phone's width, so a picture can run edge to edge ([pageBleed]). A
 * [ReadableList] sets it from its own width unless something around it has (a page with a pane beside the list gives 0dp, since the list's
 * edge there is mid-window); null outside one.
 */
val LocalPageBleed = compositionLocalOf<Dp?> { null }

/** Whether a picture runs edge to edge here ([LocalPageBleed]). */
val bleedsToPage: Boolean
    @Composable @ReadOnlyComposable get() = (LocalPageBleed.current ?: 0.dp) > 0.dp

/** Draws a picture or band across the page on a phone, and as wide as its column otherwise ([LocalPageBleed]). */
@Composable
fun Modifier.pageBleed(): Modifier {
    val bleed = LocalPageBleed.current ?: 0.dp
    return if (bleed > 0.dp) outdent(bleed) else this
}

/**
 * One item of a list whose items open pages (an activity, a post), on the page itself with no container (feed/feed-cards): [divider] draws
 * the grey band ([AppItemBand]) that splits it from the item before, which the first under a heading leaves out. With [onClick] the whole
 * item is one button, its highlight rounded and reaching past its text, or across the page on a phone. [content] sits 8dp apart on the
 * page's gutter.
 */
@Composable
fun AppPageItem(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    divider: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (divider) AppItemBand()
        val bleed = LocalPageBleed.current ?: 0.dp
        val wide = bleed == 0.dp
        val reach = if (wide) AppHighlight.Horizontal else bleed
        val shape = if (wide) AppHighlight.shape else RectangleShape
        val item =
            if (onClick == null) {
                Modifier
            } else {
                Modifier.outdent(reach)
                    .clip(shape)
                    .clickable(
                        interactionSource = null,
                        indication = FocusRing.indication(shape),
                        onClickLabel = onClickLabel,
                        role = Role.Button,
                        onClick = onClick,
                    )
                    .handCursor()
                    .padding(horizontal = reach)
            }
        CompositionLocalProvider(LocalOnPage provides true) {
            Column(
                item.fillMaxWidth().padding(top = if (divider) DIVIDED_TOP else ITEM_TOP),
                verticalArrangement = Arrangement.spacedBy(ITEM_SPACING),
                content = content,
            )
        }
    }
}

/**
 * The band between two items of a list ([AppPageItem]): 10dp of grey a step past a tile's, across the page on a phone and as wide as the
 * items' text otherwise. It is what tells one activity from the next, since nothing else outlines them.
 */
@Composable
fun AppItemBand(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val grey = if (LocalDarkTheme.current) colors.surfaceContainerHigh else colors.surfaceContainerHighest
    Box(modifier.pageBleed().fillMaxWidth().height(BAND).background(grey))
}

private val BAND: Dp = 10.dp

/** Over an item's author line, whose touch height adds the rest: more under a band than under a heading. */
private val ITEM_TOP: Dp = 4.dp
private val DIVIDED_TOP: Dp = 8.dp
private val ITEM_SPACING: Dp = 8.dp
