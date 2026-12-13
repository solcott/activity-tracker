package io.github.solcott.activitytracker.app.login

import androidx.compose.animation.core.animate
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * What the web's signed-out header asks of sign-in, which it can't reach itself (ui/web-shell): the shell provides one
 * ([LocalLoginShellActions]) and [LoginUi] fills it while it's composed. Sign in moves focus to the handle field and brings it into view;
 * Create an account opens sign-in's own Create an account; the mark scrolls the page back to its top.
 */
@Stable
class LoginShellActions {
    /** The front page's scroll, which [LoginUi] scrolls under the sky. */
    val scroll = ScrollState(0)

    internal val field = FocusRequester()
    internal val fieldInView = BringIntoViewRequester()

    /** Sign-in's Create an account, while [LoginUi] is composed. */
    internal var onCreateAccount: (() -> Unit)? by mutableStateOf(null)

    /** The page's heading in the sky, which a programmatic scroll doesn't bring back by itself. */
    internal var barState: TopAppBarState? by mutableStateOf(null)

    /** Whether sign-in is finishing after the account's server sent the athlete back: the header then offers neither action. */
    var signingIn by mutableStateOf(false)
        internal set

    /** Whether the handle field is laid out, so it can take focus. */
    internal var fieldShown by mutableStateOf(false)

    /** The header's Sign in: the handle field takes focus, and the page scrolls it into view. */
    suspend fun signIn() {
        if (!fieldShown) return
        field.requestFocus()
        fieldInView.bringIntoView()
    }

    /** The header's Create an account. */
    fun createAccount() {
        onCreateAccount?.invoke()
    }

    /** The mark: back to the page's top, the sky's heading and ranges with it. */
    suspend fun toTop() = coroutineScope {
        barState?.let { bar -> launch { animate(bar.heightOffset, 0f) { value, _ -> bar.heightOffset = value } } }
        scroll.animateScrollTo(0)
    }
}

/** The signed-out web shell's [LoginShellActions]; null everywhere else. */
val LocalLoginShellActions = staticCompositionLocalOf<LoginShellActions?> { null }
