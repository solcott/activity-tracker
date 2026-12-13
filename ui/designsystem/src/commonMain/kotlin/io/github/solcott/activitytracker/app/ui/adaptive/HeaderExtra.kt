package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/** Something a page draws in the web header after its title ([WebHeaderExtra]). */
@Stable class HeaderExtra internal constructor(val content: @Composable () -> Unit)

/**
 * Puts [content] in the web shell's header after the page's title while this composition shows, once the page's heading has scrolled away
 * ([WebChromeTitle]). Nothing outside the web shell.
 */
@Composable
fun WebHeaderExtra(content: @Composable () -> Unit) {
    val chrome = LocalWebChrome.current ?: return
    val latest by rememberUpdatedState(content)
    val extra = remember { HeaderExtra { latest() } }
    DisposableEffect(chrome, extra) {
        chrome.headerExtra = extra
        onDispose { if (chrome.headerExtra === extra) chrome.headerExtra = null }
    }
}
