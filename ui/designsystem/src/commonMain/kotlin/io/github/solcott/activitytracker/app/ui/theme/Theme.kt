package io.github.solcott.activitytracker.app.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.FocusRing
import io.github.solcott.activitytracker.app.ui.adaptive.FocusVisibility
import io.github.solcott.activitytracker.app.ui.adaptive.LocalFocusVisibility
import io.github.solcott.activitytracker.app.ui.adaptive.tracksFocusVisibility

/**
 * The brand (violet, amber accents) in each platform's idiom. Android: Material 3. Desktop and web: Inter, a denser scale, tighter corners
 * and smaller touch targets. [darkTheme] follows the system unless a preview or test sets it, and is provided as [LocalDarkTheme].
 */
@Composable
fun AppTheme(modifier: Modifier = Modifier, darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val platform = LocalUiPlatform.current
    MaterialTheme(
        colorScheme = if (darkTheme) BrandDark else BrandLight,
        typography = platformTypography(),
        shapes = if (platform.hasPointer) PointerShapes else Shapes(),
    ) {
        CompositionLocalProvider(
            LocalMinimumInteractiveComponentSize provides if (platform.hasPointer) 40.dp else 48.dp,
            LocalDarkTheme provides darkTheme,
            // Every default-indication control shows keyboard focus as a ring, not only the ripple's faint focus layer.
            LocalIndication provides FocusRing.indication(),
        ) {
            // Paints the themed background and sets content colors for screens without a Scaffold.
            // Rings show for keyboard focus only, as a browser's :focus-visible, on every platform: a hardware keyboard's Tab on a
            // tablet or desktop shows where focus is, and a tap or click hides it again.
            val focus = remember { FocusVisibility() }
            Surface(modifier.fillMaxSize().tracksFocusVisibility(focus)) {
                CompositionLocalProvider(LocalFocusVisibility provides focus, content = content)
            }
        }
    }
}

/**
 * Whether [AppTheme] draws its dark scheme: what a themed resource outside the colour scheme follows (a map's tiles), so a forced dark
 * theme or preview gets them dark too, never the system's setting.
 */
val LocalDarkTheme = staticCompositionLocalOf { false }

/** The tighter corners of web and desktop UI. */
private val PointerShapes =
    Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(6.dp),
        medium = RoundedCornerShape(8.dp),
        large = RoundedCornerShape(12.dp),
        extraLarge = RoundedCornerShape(16.dp),
    )
