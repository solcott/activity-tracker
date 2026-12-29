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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.ui.adaptive.ContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.LocalContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebFlowChrome
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.revealHeadingOnScrollUp
import io.github.solcott.activitytracker.app.ui.adaptive.webChromeMargin

/**
 * How a shell that lays its navigation over the pages, on the web and desktop, frames each of them ([FramedPage]): a page beside that
 * navigation is [Framed], and a full-screen flow ([TopLevelDestination.showsNavigation]) gets the bare window ([Flow]).
 *
 * Each page is framed by its own screen, not by the one on top of the stack, since both are on screen while one gives way to the other:
 * framed by the top one, the page under a form lost its navigation, margins and place the moment the form began to open.
 */
@Stable
internal interface PageFrame {
    /** What the navigation takes from the window's width beside a framed page. */
    val besideWidth: Dp
        get() = 0.dp

    /** What it takes from the window's height above one. */
    val aboveHeight: Dp
        get() = 0.dp

    /** A page the shell's navigation shows round. */
    @Composable fun Framed(content: @Composable () -> Unit)

    /** A full-screen flow's page. */
    @Composable fun Flow(content: @Composable () -> Unit)
}

/** The web shell's frame round one page (ui/web-shell): room for the header pinned over it, and [chrome] for its heading and footer. */
@Stable
internal class WebPageFrame(private val chrome: WebChrome, private val shellAdd: ShellAdd) : PageFrame {
    @Composable
    override fun Framed(content: @Composable () -> Unit) {
        // The header offers Add, so the pages don't (ui/app-shell); a wide page's column stands under its heading (ui/web-shell).
        CompositionLocalProvider(
            LocalWebChrome provides chrome,
            LocalShellAdd provides shellAdd,
            LocalContentAlignment provides ContentAlignment.Start(webChromeMargin(compact = false)),
        ) {
            Box(
                Modifier.fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                    .padding(top = WEB_BAR_HEIGHT)
                    .revealHeadingOnScrollUp(chrome)
                    .consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            ) {
                content()
            }
        }
    }

    /** A full-screen flow's page: the bare window, its title naming the browser tab. */
    @Composable
    override fun Flow(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalWebFlowChrome provides chrome, content = content)
    }
}

/** The shell's [PageFrame]; null where it lays its navigation out beside the pages rather than over them, as on Android. */
internal val LocalPageFrame = staticCompositionLocalOf<PageFrame?> { null }

/** [content], [screen]'s page, in the shell's frame for it ([LocalPageFrame]) if the shell has one. */
@Composable
@Suppress("ContentSlotReused") // A page's screen and its shell never change, so it never moves from one branch to the other.
internal fun FramedPage(screen: Screen, content: @Composable () -> Unit) {
    val frame = LocalPageFrame.current
    when {
        frame == null -> content()
        TopLevelDestination.showsNavigation(screen) -> frame.Framed(content)
        else -> frame.Flow(content)
    }
}
