package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList

/**
 * A single choice among a few [labels]: Material's segmented buttons. [selected] is an index into [labels], or -1 for none.
 *
 * The choices share the width equally while every label, with room for the selected choice's check, fits its share. When one doesn't
 * ("Trails & roads" beside short ones), each takes width in proportion to what its label needs, so none is cut off. The check's room is
 * counted for every choice, so the widths stay put as the selection moves.
 */
@Composable
fun AppSegmentedControl(
    labels: ImmutableList<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    BoxWithConstraints(modifier) {
        val measurer = rememberTextMeasurer()
        val style = MaterialTheme.typography.labelLarge
        val density = LocalDensity.current
        val chrome = with(density) { (SegmentedButtonDefaults.IconSize + CHROME).toPx() }
        val needed = remember(labels, style, density) { labels.map { measurer.measure(it, style, maxLines = 1).size.width + chrome } }
        val share = constraints.maxWidth.toFloat() / labels.size.coerceAtLeast(1)
        val equal = !constraints.hasBoundedWidth || needed.all { it <= share }
        SingleChoiceSegmentedButtonRow(if (constraints.hasBoundedWidth) Modifier.fillMaxWidth() else Modifier) {
            labels.forEachIndexed { index, label ->
                val shape = SegmentedButtonDefaults.itemShape(index, labels.size)
                val source = rememberFocusRingSource()
                SegmentedButton(
                    selected = index == selected,
                    onClick = { onSelect(index) },
                    shape = shape,
                    modifier = Modifier.weight(if (equal) 1f else needed[index]).focusRing(source, shape),
                    enabled = enabled,
                    interactionSource = source,
                ) {
                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** A segment's room besides its label and check: its horizontal padding, the gap after the check, and its borders. */
private val CHROME = 12.dp + 12.dp + 8.dp + 2.dp
