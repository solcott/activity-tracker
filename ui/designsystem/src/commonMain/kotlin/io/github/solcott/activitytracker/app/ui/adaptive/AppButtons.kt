package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/*
 * Buttons in three emphases: Material 3's filled, outlined and text buttons.
 */

/** The screen's main action: Save, Sign in, Follow. */
@Composable
@NonRestartableComposable
fun AppButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val source = rememberFocusRingSource()
    Button(onClick, modifier.focusRing(source, ButtonDefaults.shape), enabled = enabled, interactionSource = source, content = content)
}

/** A secondary action beside or instead of an [AppButton]: Edit profile, Following, Pick a file. [container] fills it over a photo. */
@Composable
@NonRestartableComposable
fun AppSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    container: Color = Color.Unspecified,
    content: @Composable RowScope.() -> Unit,
) {
    val source = rememberFocusRingSource()
    OutlinedButton(
        onClick,
        modifier.focusRing(source, ButtonDefaults.outlinedShape),
        enabled = enabled,
        interactionSource = source,
        colors = ButtonDefaults.outlinedButtonColors(containerColor = container),
        content = content,
    )
}

/**
 * An action that deletes or cuts someone off (Block, Leave, Discard; DESIGN.md "Destructive"): an outlined pill with its label and outline
 * in the error colour, never filled, so it never takes the region's one filled action.
 */
@Composable
fun AppDestructiveButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val error = MaterialTheme.colorScheme.error
    val source = rememberFocusRingSource()
    OutlinedButton(
        onClick,
        modifier.focusRing(source, ButtonDefaults.outlinedShape),
        enabled = enabled,
        interactionSource = source,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = error),
        border = BorderStroke(1.dp, if (enabled) error else error.copy(alpha = DISABLED_OUTLINE_ALPHA)),
        content = content,
    )
}

/** A low-emphasis action in running content: Retry, Cancel, Show likes. */
@Composable
@NonRestartableComposable
fun AppTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val source = rememberFocusRingSource()
    TextButton(
        onClick,
        modifier.focusRing(source, ButtonDefaults.textShape),
        enabled = enabled,
        interactionSource = source,
        content = content,
    )
}

/** A text button that starts a line of the page: its label, not its padding, lines up with the page's text. */
fun Modifier.flushStart(): Modifier = offset(x = -AppHighlight.Horizontal)

/** A text button that ends a line of the page: its label, not its padding, ends where the page's text does. */
fun Modifier.flushEnd(): Modifier = offset(x = AppHighlight.Horizontal)

/** An icon-only action; [container] fills its circle over a photo. */
@Composable
fun AppIconButton(
    icon: AppIcon,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    filled: Boolean = false,
    tint: Color = Color.Unspecified,
    container: Color = Color.Unspecified,
) {
    val source = rememberFocusRingSource()
    val colors = IconButtonDefaults.iconButtonColors(containerColor = container)
    IconButton(onClick, modifier.focusRing(source, CircleShape), enabled = enabled, colors = colors, interactionSource = source) {
        PlatformIcon(icon, contentDescription, filled = filled, tint = if (tint.isSpecified) tint else LocalContentColor.current)
    }
}

/**
 * An icon-only action that repeats while held, such as a nudge: [onStep] runs on the press with 0, and while it stays pressed again after a
 * pause and then quickly, each time with how many steps came before. A click without a press (a screen reader's, a keyboard's) is one step.
 */
@Composable
fun AppRepeatIconButton(
    icon: AppIcon,
    contentDescription: String?,
    onStep: (repeat: Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val step by rememberUpdatedState(onStep)
    // Whether this press already stepped, so the click that ends it doesn't step again.
    val held = remember { mutableStateOf(false) }
    LaunchedEffect(pressed, enabled) {
        if (!pressed || !enabled) {
            held.value = false
            return@LaunchedEffect
        }
        held.value = true
        step(0)
        delay(REPEAT_AFTER_MS)
        var repeat = 1
        while (true) {
            step(repeat++)
            delay(REPEAT_EVERY_MS)
        }
    }
    IconButton(
        onClick = { if (!held.value) step(0) },
        modifier.focusRing(source, CircleShape),
        enabled = enabled,
        interactionSource = source,
    ) {
        PlatformIcon(icon, contentDescription, tint = LocalContentColor.current)
    }
}

private const val REPEAT_AFTER_MS = 350L
private const val REPEAT_EVERY_MS = 90L

/** A disabled destructive button's outline, as Material dims an outlined button's. */
private const val DISABLED_OUTLINE_ALPHA = 0.12f
