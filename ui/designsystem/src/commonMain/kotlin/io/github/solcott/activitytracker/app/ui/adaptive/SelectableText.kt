package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.ui.Modifier

/**
 * Lets text be selected and copied (ui/text-selection): what someone wrote, where it's read in full, and the title or name that heads a
 * page. A mouse drags over it on desktop and web, and a long press starts it on a phone. Keep it off text inside something that opens when
 * pressed, and off buttons, labels and figures.
 */
@Composable
@NonRestartableComposable
fun SelectableText(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    SelectionContainer(modifier, content)
}
