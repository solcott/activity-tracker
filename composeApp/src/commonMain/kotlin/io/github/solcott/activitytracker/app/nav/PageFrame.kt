package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.ui.adaptive.ContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.LocalContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.revealHeadingOnScrollUp
import io.github.solcott.activitytracker.app.ui.adaptive.webChromeMargin

/**
 * The web shell's frame round one page (ui/web-shell): room for the header pinned over it, and [chrome] for its heading and footer. A
 * full-screen flow ([TopLevelDestination.showsNavigation]) gets the bare window instead.
 *
 * Each page is framed by its own screen, not by the one on top of the stack, since both are on screen while one gives way to the other:
 * framed by the top one, the page under a form lost its header, margins and sky the moment the form began to open.
 */
@Stable
internal class PageFrame(private val chrome: WebChrome, private val shellAdd: ShellAdd) {
    @Composable
    fun Framed(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
        // The header offers Add, so the pages don't (ui/app-shell); a wide page's column stands under its heading (ui/web-shell).
        CompositionLocalProvider(
            LocalWebChrome provides chrome,
            LocalShellAdd provides shellAdd,
            LocalContentAlignment provides ContentAlignment.Start(webChromeMargin(compact = false)),
        ) {
            Box(
                modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                    .padding(top = WEB_BAR_HEIGHT)
                    .revealHeadingOnScrollUp(chrome)
                    .consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            ) {
                content()
            }
        }
    }
}

/** The web shell's [PageFrame]; null where the shell lays its navigation out beside the pages rather than over them. */
internal val LocalPageFrame = staticCompositionLocalOf<PageFrame?> { null }

/** [content], [screen]'s page, in the shell's frame for it ([LocalPageFrame]) if the shell has one. */
@Composable
@Suppress("ContentSlotReused") // A page's screen and its shell never change, so it never moves from one branch to the other.
internal fun FramedPage(screen: Screen, content: @Composable () -> Unit) {
    val frame = LocalPageFrame.current
    if (frame == null || !TopLevelDestination.showsNavigation(screen)) content() else frame.Framed(content = content)
}
