package io.github.solcott.activitytracker.app.ui.adaptive

import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.view.WindowCompat
import io.github.solcott.activitytracker.app.ui.theme.LocalDarkTheme
import java.util.WeakHashMap

/** How many skies each window shows: two overlap while one page gives way to another, and the icons go back only after the last. */
private val skies = WeakHashMap<Window, Int>()

@Composable
internal actual fun LightStatusBarIcons() {
    val window = LocalActivity.current?.window ?: return
    val dark = LocalDarkTheme.current
    DisposableEffect(window, dark) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        skies[window] = (skies[window] ?: 0) + 1
        controller.isAppearanceLightStatusBars = false
        onDispose {
            val left = (skies[window] ?: 1) - 1
            skies[window] = left
            if (left == 0) controller.isAppearanceLightStatusBars = !dark
        }
    }
}
