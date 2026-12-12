package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A screen's frame: [topBar] (an [AppTopBar]) over [content], with an optional [bottomBar] pinned under it (an action bar, like a form's
 * Save on Android, desktop and web). [content] gets the padding that clears the bars. Give it to a list or scrolling column as its content
 * padding, inside the scroll, so content starts clear of the bars but scrolls under them. Without a bottom bar the padding also leaves the
 * room the shell asks under the content for its floating Add ([LocalShellFabInset]); with one, the shell's Add steps aside. A page that
 * passes a [bottomBar] has one for this purpose even while it draws nothing there (a Save bar before any change), so both are decided in
 * its first frame rather than once the bar is measured.
 */
@Composable
fun AppScaffold(
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    floatingActionButton: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = NoBottomBar,
    content: @Composable (PaddingValues) -> Unit,
) {
    // A bottom bar of the page's own holds the window's foot: the shell's floating Add steps aside for it (ui/app-shell), and the page
    // needs no room left for Add under its content.
    val hasBottomBar = bottomBar !== NoBottomBar
    val shellAdd = LocalShellAdd.current
    if (hasBottomBar && shellAdd != null) {
        DisposableEffect(shellAdd) {
            shellAdd.cover()
            onDispose { shellAdd.uncover() }
        }
    }
    val fabInset = if (hasBottomBar) 0.dp else LocalShellFabInset.current
    Scaffold(
        modifier = modifier,
        topBar = topBar,
        bottomBar = bottomBar,
        floatingActionButton = floatingActionButton,
    ) { padding ->
        Box(Modifier.fillMaxSize()) { content(if (fabInset > 0.dp) padding.plusBottom(fabInset) else padding) }
    }
}

/** [AppScaffold]'s bottom bar when a page passes none. */
private val NoBottomBar: @Composable () -> Unit = {}

/** [this] with [extra] more at the bottom. */
@Composable
@ReadOnlyComposable
private fun PaddingValues.plusBottom(extra: Dp): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = calculateStartPadding(direction),
        top = calculateTopPadding(),
        end = calculateEndPadding(direction),
        bottom = calculateBottomPadding() + extra,
    )
}
