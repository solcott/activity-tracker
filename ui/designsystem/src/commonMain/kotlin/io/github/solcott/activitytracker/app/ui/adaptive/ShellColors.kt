package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import io.github.solcott.activitytracker.app.ui.theme.LocalDarkTheme
import io.github.solcott.activitytracker.data.layout.ShellPalette

/**
 * The app shells' colours (ui/app-shell) on Android and desktop, from [ShellPalette], which the web chrome and the iOS catalog share: dusk
 * for navigation and the Your week card, violet for the selected destination and Add, and the week's bars.
 */
@Immutable
data class ShellColors(
    val dusk: Color,
    val duskAttached: Color,
    val hairline: Color,
    val selected: Color,
    val onDusk: Color,
    val onDuskMuted: Color,
    val barPast: Color,
    val barToday: Color,
    val barEmpty: Color,
    val barFuture: Color,
) {
    companion object {
        fun of(palette: ShellPalette): ShellColors =
            ShellColors(
                dusk = Color(palette.dusk),
                duskAttached = Color(palette.duskAttached),
                hairline = Color(palette.hairline),
                selected = Color(palette.selected),
                onDusk = Color(palette.onDusk),
                onDuskMuted = Color(palette.onDuskMuted),
                barPast = Color(palette.barPast),
                barToday = Color(palette.barToday),
                barEmpty = Color(palette.barEmpty),
                barFuture = Color(palette.barFuture),
            )

        val Light: ShellColors = of(ShellPalette.Light)
        val Dark: ShellColors = of(ShellPalette.Dark)
    }
}

/** The shell's colours for the theme's light or dark mode ([LocalDarkTheme]). */
@Composable @ReadOnlyComposable fun shellColors(): ShellColors = if (LocalDarkTheme.current) ShellColors.Dark else ShellColors.Light
