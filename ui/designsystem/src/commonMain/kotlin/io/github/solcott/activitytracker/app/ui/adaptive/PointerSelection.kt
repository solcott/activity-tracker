package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform

/**
 * Lets text someone wrote (an activity's description, a comment) be selected and copied with a pointer, as a web page's or a desktop app's
 * text is, on desktop and web. On a phone it draws [content] as it is: a long press there belongs to the row's own menu, and a tap that
 * starts a selection would get in the way of scrolling. Keep it off text inside something clickable, where a press opens the thing.
 */
@Composable
fun PointerSelectable(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (LocalUiPlatform.current.hasPointer) SelectionContainer(modifier, content) else content()
}
