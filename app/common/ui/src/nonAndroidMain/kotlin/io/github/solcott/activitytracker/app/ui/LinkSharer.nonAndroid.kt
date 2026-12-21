package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString

// Desktop and web: Copy link, onto the clipboard. (iOS draws no Compose UI; its pages use SwiftUI's ShareLink.)
@Composable
actual fun rememberLinkSharer(): LinkSharer {
    @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
    return remember(clipboard) { LinkSharer(copies = true) { clipboard.setText(AnnotatedString(it)) } }
}
