package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The open page's spacing and heading (DESIGN.md "Card pages"): with no box around a group, the space above it, its heading and the
 * hairlines between its rows are what hold it together, so every page takes them from here.
 */
object PageRhythm {
    /** Where the page's text starts and ends. */
    val Gutter: Dp = 16.dp

    /** Above a heading that names a group. */
    val SectionGap: Dp = 40.dp

    /** Between a heading and its group. */
    val HeadingGap: Dp = 10.dp

    /** Between a group with no heading and what comes before it. */
    val GroupGap: Dp = 24.dp

    /** Between a page's tabs and the first thing its view shows, as it is seen ([underTabs]). */
    val UnderTabs: Dp = 16.dp

    /** A group's heading: 20/26 semibold on every platform. */
    val heading: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold)
}

/**
 * The space over a view's first thing so that it is seen [PageRhythm.UnderTabs] under the tabs: less for one drawn [seen] tall, which its
 * touch target already holds some of the way down.
 */
@Composable
@ReadOnlyComposable
fun underTabs(seen: Dp): Dp = PageRhythm.UnderTabs - ((LocalMinimumInteractiveComponentSize.current - seen) / 2).coerceAtLeast(0.dp)

/**
 * [underTabs] for one line of [text] with a touch target, with [padding] over and under it in all and drawn at least [atLeast] tall: it
 * grows with the reader's text size, so what is taken off for its target shrinks.
 */
@Composable
@ReadOnlyComposable
fun underTabs(text: TextStyle, padding: Dp = 0.dp, atLeast: Dp = 0.dp): Dp =
    underTabs(with(LocalDensity.current) { text.lineHeight.toDp() + padding }.coerceAtLeast(atLeast))
