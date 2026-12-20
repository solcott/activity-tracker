package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * An on/off switch. Pass a null [onCheckedChange] when an enclosing row is `toggleable`, so the whole row is the target and screen readers
 * announce it once.
 */
@Composable
fun AppSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    // Focusable only when it takes its own clicks; inside a toggleable row the row has the ring.
    val source = rememberFocusRingSource()
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.focusRing(source, CircleShape),
        enabled = enabled,
        interactionSource = source,
    )
}
