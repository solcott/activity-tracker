package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Whether focus is shown, as a browser's `:focus-visible` decides it: after a key press, yes; after a pointer press, no, so a clicked link
 * or button doesn't keep its ring. [ProvideFocusVisibility] keeps it for a shell; [collectIsFocusVisibleAsState] reads it.
 */
@Stable
class FocusVisibility {
    /** Whether the last press was a key's. Until anything is pressed it is, so the first Tab shows where focus lands. */
    var fromKeyboard by mutableStateOf(true)
        internal set
}

/** The shell's [FocusVisibility]; null where nothing tracks it, which shows focus whatever moved it. */
val LocalFocusVisibility = staticCompositionLocalOf<FocusVisibility?> { null }

/**
 * Follows key and pointer presses anywhere in [content] (its pointer presses seen before any child takes them), for its controls' rings.
 */
@Composable
fun ProvideFocusVisibility(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val visibility = remember { FocusVisibility() }
    Box(modifier.tracksFocusVisibility(visibility)) {
        CompositionLocalProvider(LocalFocusVisibility provides visibility) { content() }
    }
}

/**
 * Follows key and pointer presses anywhere inside this element for [visibility] (its pointer presses seen before any child takes them),
 * with no layout of its own, so a theme can put it on the surface it already draws; [visibility] is then provided as
 * [LocalFocusVisibility].
 */
fun Modifier.tracksFocusVisibility(visibility: FocusVisibility): Modifier =
    pointerInput(visibility) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type == PointerEventType.Press) visibility.fromKeyboard = false
                }
            }
        }
        .onPreviewKeyEvent {
            if (it.type == KeyEventType.KeyDown) visibility.fromKeyboard = true
            false
        }

/**
 * Whether this source's control has focus that should show (`:focus-visible`): focused, and moved there by the keyboard rather than a
 * pointer ([LocalFocusVisibility]). A control draws its focus ring, or a focus-only look, from this rather than from plain focus.
 */
@Composable
fun InteractionSource.collectIsFocusVisibleAsState(): State<Boolean> {
    val focused = collectIsFocusedAsState()
    val visibility = LocalFocusVisibility.current
    return remember(focused, visibility) { derivedStateOf { focused.value && (visibility?.fromKeyboard ?: true) } }
}

/**
 * This source's interactions but focus, for the indication of a control that shows keyboard focus with a ring of its own: a ripple's focus
 * layer would otherwise tint it after a click, when it has focus but shows none (`Modifier.indication(source.withoutFocus(), ripple)`
 * before a `clickable(source, indication = null)`).
 */
@Composable
fun InteractionSource.withoutFocus(): InteractionSource {
    val shown = remember { MutableInteractionSource() }
    LaunchedEffect(this, shown) { interactions.collect { if (it !is FocusInteraction) shown.emit(it) } }
    return shown
}
