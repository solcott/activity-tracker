package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.TestTags
import kotlinx.collections.immutable.ImmutableList

/**
 * A page's views (DESIGN.md "A page's views"): the segmented control's choices, for a page with more views than fit a phone's width. From
 * Medium width (600dp) they sit in one row as [AppSegmentedControl]. Narrower, each is a pill of its own in a row that scrolls sideways,
 * the selected one filled with a check as a segment is; the row scrolls the selected pill into view whenever the choice changes, and fades
 * out the edge that has more pills past it. [selected] is an index into [labels], or -1 for none.
 */
@Composable
fun AppViewRow(
    labels: ImmutableList<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Room kept at the row's ends inside the scroll, so the first and last pills line up with the page's content. */
    edgePadding: Dp = 0.dp,
) {
    BoxWithConstraints(modifier) {
        if (maxWidth >= WindowWidth.MEDIUM_MIN) {
            AppSegmentedControl(labels, selected, onSelect, Modifier.padding(horizontal = edgePadding))
            return@BoxWithConstraints
        }
        val scroll = rememberScrollState()
        // Each pill's start and end in the row, in pixels, as last laid out.
        val bounds = remember(labels) { mutableStateMapOf<Int, Pair<Int, Int>>() }
        val viewport = constraints.maxWidth
        val pad = with(LocalDensity.current) { edgePadding.roundToPx() }
        LaunchedEffect(selected, bounds[selected], viewport) {
            val (start, end) = bounds[selected] ?: return@LaunchedEffect
            val target =
                when {
                    start - pad < scroll.value -> start - pad
                    end + pad > scroll.value + viewport -> end + pad - viewport
                    else -> return@LaunchedEffect
                }
            scroll.animateScrollTo(target.coerceIn(0, scroll.maxValue))
        }
        SingleChoiceSegmentedButtonRow(
            Modifier.testTag(TestTags.VIEW_ROW)
                .edgeFades(scroll, FADE_WIDTH)
                .horizontalScroll(scroll)
                .padding(PaddingValues(horizontal = edgePadding)),
            // The row overlaps segments by this much; negative, it leaves a gap between pills instead.
            space = -PILL_GAP,
        ) {
            labels.forEachIndexed { index, label ->
                val source = rememberFocusRingSource()
                SegmentedButton(
                    selected = index == selected,
                    onClick = { onSelect(index) },
                    shape = CircleShape,
                    interactionSource = source,
                    modifier =
                        Modifier.handCursor().focusRing(source, CircleShape).onPlaced { placed ->
                            val x = placed.positionInParent().x.toInt()
                            bounds[index] = x to x + placed.size.width
                        },
                ) {
                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private val PILL_GAP = 8.dp
private val FADE_WIDTH = 24.dp
