package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * A plain tooltip naming [content] when the pointer rests on it (or a long press holds it): desktop's toolbar buttons with their shortcut
 * ("Back (⌘[)"), and the collapsed panel's icons with their names. Below [content], or at its end with [beside].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTooltip(text: String, modifier: Modifier = Modifier, beside: Boolean = false, content: @Composable () -> Unit) {
    TooltipBox(
        positionProvider =
            TooltipDefaults.rememberTooltipPositionProvider(if (beside) TooltipAnchorPosition.End else TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(text) } },
        state = rememberTooltipState(),
        modifier = modifier,
        content = content,
    )
}
