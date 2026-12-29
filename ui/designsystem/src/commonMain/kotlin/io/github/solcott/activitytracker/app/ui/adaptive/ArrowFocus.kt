package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/**
 * The choice the arrow key in [event] moves focus to from [index] of [count], round the ends, or null for any other key. Focus alone moves
 * (ui/accessibility), so passing over a choice never makes it. Up and Down count where the choices are [stacked].
 */
internal fun arrowTo(event: KeyEvent, index: Int, count: Int, rtl: Boolean, stacked: Boolean = false): Int? {
    val step =
        when (event.key) {
            Key.DirectionRight -> if (rtl) -1 else 1
            Key.DirectionLeft -> if (rtl) 1 else -1
            Key.DirectionDown -> if (stacked) 1 else null
            Key.DirectionUp -> if (stacked) -1 else null
            else -> null
        }
    if (step == null || event.type != KeyEventType.KeyDown || count < 2) return null
    return (index + step).mod(count)
}
