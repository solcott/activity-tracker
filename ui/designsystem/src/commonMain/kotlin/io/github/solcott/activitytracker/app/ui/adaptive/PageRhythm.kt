package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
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

    /** A group's heading: 20/26 semibold on every platform. */
    val heading: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold)
}
