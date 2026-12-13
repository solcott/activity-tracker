package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import io.github.solcott.activitytracker.app.login.LocalLoginShellActions
import io.github.solcott.activitytracker.app.login.LoginShellActions
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.ProvideFocusVisibility
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlinx.coroutines.launch

/**
 * Signed out: on the web, sign-in framed as the site's front page ([WebSignedOutShell]); elsewhere, [content] as it is (ui/web-shell).
 * [toFront] is set while a shared page shows in place of the front page (feed/signed-out-pages).
 */
@Composable
fun SignedOutFrame(toFront: ((createAccount: Boolean) -> Unit)? = null, content: @Composable () -> Unit) {
    if (LocalUiPlatform.current == UiPlatform.Web) WebSignedOutShell(toFront = toFront, content = content) else content()
}

/**
 * The web signed out (ui/web-shell): sign-in ([content], the login screen) framed as the site's front page, under the header's signed-out
 * form ([WebHeaderMode.SignedOut]) and ending with the footer's brand and About. The header reaches sign-in through [LoginShellActions]:
 * Sign in focuses the handle field, Create an account opens sign-in's own, and the mark scrolls back to the top. Over a shared page
 * (feed/signed-out-pages), [content] is that page and [toFront] set: the header's actions open the front page over it instead.
 */
@Composable
fun WebSignedOutShell(
    modifier: Modifier = Modifier,
    toFront: ((createAccount: Boolean) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val actions = remember { LoginShellActions() }
    val scope = rememberCoroutineScope()
    val chrome = remember { WebChrome(footer = { WebFooter(links = null, privacyUrl = webPrivacyUrl(), sourceUrl = webSourceUrl()) }) }
    val mode =
        remember(actions, toFront) {
            if (toFront != null) {
                WebHeaderMode.SignedOut(home = { toFront(false) }, signIn = { toFront(false) }, createAccount = { toFront(true) })
            } else {
                WebHeaderMode.SignedOut(
                    home = { scope.launch { actions.toTop() } },
                    signIn = { scope.launch { actions.signIn() } },
                    createAccount = actions::createAccount,
                    signingIn = { actions.signingIn },
                )
            }
        }
    // Rings show for keyboard focus only, as a browser's :focus-visible.
    ProvideFocusVisibility(modifier.fillMaxSize()) {
        WithWindowWidth(Modifier.fillMaxSize()) { width ->
            Column(Modifier.fillMaxSize()) {
                // Over the page, so its shadow falls on the content passing under it.
                WebHeader(mode, chrome, compact = width == WindowWidth.Compact, Modifier.zIndex(1f))
                CompositionLocalProvider(LocalWebChrome provides chrome, LocalLoginShellActions provides actions) {
                    Column(
                        Modifier.weight(1f)
                            .consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
                    ) {
                        content()
                    }
                }
            }
        }
    }
}
