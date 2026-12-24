package io.github.solcott.activitytracker.app.mentions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import kotlinx.browser.document
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent

@Composable
internal actual fun KeepArrowsFromBrowser(open: Boolean) {
    DisposableEffect(open) {
        val onKeyDown: (Event) -> Unit = { event ->
            // While an input method composes, the arrows choose among its candidates.
            if (event is KeyboardEvent && event.key in LIST_KEYS && !event.isComposing) event.preventDefault()
        }
        if (open) document.addEventListener("keydown", onKeyDown, true)
        onDispose { document.removeEventListener("keydown", onKeyDown, true) }
    }
}

private val LIST_KEYS = setOf("ArrowUp", "ArrowDown")
