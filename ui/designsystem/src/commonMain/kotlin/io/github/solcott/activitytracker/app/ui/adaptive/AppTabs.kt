package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.TestTags
import kotlinx.collections.immutable.ImmutableList

/**
 * A page's views (ui/card-pages "Switching a page's views"): their names in one row over a hairline, the [selected] one bold with a violet
 * mark on the line. Each tab is as wide as its name at every window width, the first one's text on the page's gutter once the row starts at
 * the page's edge ([inset] moves it). A row that doesn't fit scrolls sideways, brings the selected tab into view and fades at an edge with
 * more past it. For a value the app keeps use [AppChoiceRow], and to narrow a list [AppFilterChip].
 *
 * By keyboard, Tab reaches each view and Space or Enter opens it; Left and Right move between them without opening one.
 */
@Composable
fun AppTabs(labels: ImmutableList<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, inset: Dp = 0.dp) {
    val scroll = rememberScrollState()
    val focus = remember(labels.size) { List(labels.size) { FocusRequester() } }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val colors = MaterialTheme.colorScheme
    SecondaryScrollableTabRow(
        selectedTabIndex = selected,
        modifier = modifier.testTag(TestTags.VIEW_ROW).edgeFades(scroll, FADE_WIDTH),
        scrollState = scroll,
        containerColor = Color.Transparent,
        contentColor = colors.onSurface,
        edgePadding = inset,
        minTabWidth = 0.dp,
        indicator = {
            // Under the name alone, not the tab's padding.
            TabRowDefaults.SecondaryIndicator(
                Modifier.tabIndicatorOffset(selected, matchContentSize = false).padding(horizontal = TAB_PADDING).clip(MARK_SHAPE),
                height = MARK_HEIGHT,
                color = colors.primary,
            )
        },
        divider = { AppStripDivider() },
    ) {
        labels.forEachIndexed { index, label ->
            val source = rememberFocusRingSource()
            Tab(
                selected = index == selected,
                onClick = { onSelect(index) },
                modifier =
                    Modifier.height(TAB_HEIGHT)
                        .focusRequester(focus[index])
                        .onPreviewKeyEvent { event ->
                            arrowTo(event, index, labels.size, rtl)?.let { focus[it].requestFocus() } != null
                        }
                        .focusRing(source, AppHighlight.shape)
                        .handCursor(),
                selectedContentColor = colors.onSurface,
                unselectedContentColor = colors.onSurfaceVariant,
                interactionSource = source,
            ) {
                Text(
                    label,
                    Modifier.padding(horizontal = TAB_PADDING),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (index == selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

private val TAB_HEIGHT = 48.dp
private val TAB_PADDING = 16.dp
private val MARK_HEIGHT = 3.dp
private val MARK_SHAPE = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)
private val FADE_WIDTH = 24.dp
