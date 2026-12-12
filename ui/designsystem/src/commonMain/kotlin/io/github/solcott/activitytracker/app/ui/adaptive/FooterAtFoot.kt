package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Whether the web shell's site footer ends the page drawn here. A full-window map (map browse, an enlarged map, a `MapSheetLayout` page)
 * provides false, so nothing it lays out ends with the footer (ui/web-shell).
 */
val LocalShowsFooter = staticCompositionLocalOf { true }

/** Whether a page drawn here ends with the site footer: in the web shell, unless a full-window map has opted out ([LocalShowsFooter]). */
@Composable @ReadOnlyComposable fun showsWebFooter(): Boolean = LocalWebChrome.current != null && LocalShowsFooter.current

/**
 * A scrolling page that ends with the web shell's site footer at the window's foot (ui/web-shell): [content] padded by [contentPadding] (a
 * `Scaffold`'s, inside the scroll so it scrolls under the bars), then the space left, then the footer across the window. A page taller than
 * the window ends with the footer after its content; a shorter one leaves the page's background between them. [centered] puts the content
 * in the middle of the space above the footer instead of at its top (a loading spinner). Outside the web shell it's a plain scrolling
 * column with no footer.
 */
@Composable
fun FooterAtFoot(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    state: ScrollState = rememberScrollState(),
    centered: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val footer = showsWebFooter()
    val direction = LocalLayoutDirection.current
    BoxWithConstraints(modifier) {
        Column(
            Modifier.verticalScroll(state)
                // At least the window's height, so the spacer below can push the footer to its foot.
                .heightIn(min = if (constraints.hasBoundedHeight) maxHeight else 0.dp)
                .padding(top = contentPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding()),
        ) {
            if (centered) Spacer(Modifier.weight(1f))
            Column(
                Modifier.fillMaxWidth()
                    .padding(start = contentPadding.calculateStartPadding(direction), end = contentPadding.calculateEndPadding(direction)),
                content = content,
            )
            Spacer(Modifier.weight(1f))
            if (footer) WebChromeFooter()
        }
    }
}
