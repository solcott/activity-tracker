package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

/** Whether motion is reduced, when a preview or test fixes it; `null` follows the device ([platformReducesMotion]). */
val LocalReducedMotion = staticCompositionLocalOf<Boolean?> { null }

/** Whether the viewer asked for less motion: [LocalReducedMotion] when set, else the device's setting. */
@Composable @ReadOnlyComposable fun reducesMotion(): Boolean = LocalReducedMotion.current ?: platformReducesMotion()

/** The device's reduce-motion setting where it has one: the browser's `prefers-reduced-motion`, Android's animator scale at 0. */
@Composable @ReadOnlyComposable expect fun platformReducesMotion(): Boolean

/**
 * Brings item [index] (at [offset]) to the list's top: gliding there, or at once when [reduced] (the viewer asked for less motion,
 * [reducesMotion], read in composition by the caller), since a long glide through a page is what Reduce Motion is for.
 */
suspend fun LazyListState.bringToTop(index: Int, offset: Int = 0, reduced: Boolean) {
    if (reduced) scrollToItem(index, offset) else animateScrollToItem(index, offset)
}
