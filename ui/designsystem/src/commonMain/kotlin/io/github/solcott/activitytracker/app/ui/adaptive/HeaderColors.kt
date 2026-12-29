package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import io.github.solcott.activitytracker.app.ui.theme.BrandDark
import io.github.solcott.activitytracker.app.ui.theme.LocalDarkTheme
import io.github.solcott.activitytracker.app.ui.theme.WebChromeLight

/** Whether a page opens on a violet header (feed/activity-page-layout), and where it is beside the page's [AppTopBar]. */
enum class PageHeader {
    /** The page has none: its bar is the page's own. */
    None,

    /** The header is under the bar, which takes its violet. */
    UnderBar,

    /** The header has scrolled away, and the bar is the page's own again. */
    Gone,
}

/** The violet a page's header is drawn on: the app's dusk, or in the web shell the site's sky, which its bar and heading already are. */
@Composable
@ReadOnlyComposable
fun headerGround(): Color = if (LocalWebChrome.current != null) webChromeColors().sky else shellColors().dusk

/**
 * Draws [content] for a violet header while [active]: white text, light violet marks and the header's violet as the surface, the same in
 * light and dark, so what draws on a page draws here unchanged. The caller paints the ground (`colorScheme.surface` inside). A map in the
 * header belongs to its basemap instead: draw it in [PageColors.Provide]. [active] only changes colours, so content keeps its state.
 */
@Composable
fun HeaderColors(active: Boolean = true, content: @Composable () -> Unit) {
    val ground = headerGround()
    val violet = remember(ground) { headerScheme(ground) }
    val ink = if (active) violet.onSurface else LocalContentColor.current
    val page = pageColors()
    PageColors(if (active) violet else page.scheme, page.dark || active).Provide(ink, content)
}

/** The page's own colours, read outside a header ([pageColors]) for what keeps them inside it. */
@Immutable
class PageColors internal constructor(internal val scheme: ColorScheme, internal val dark: Boolean) {
    @Composable
    fun Provide(contentColor: Color = scheme.onSurface, content: @Composable () -> Unit) {
        // MaterialTheme puts its own ripple back, which would drop the keyboard focus ring.
        val indication = LocalIndication.current
        MaterialTheme(colorScheme = scheme) {
            CompositionLocalProvider(
                LocalIndication provides indication,
                LocalDarkTheme provides dark,
                LocalContentColor provides contentColor,
                content = content,
            )
        }
    }
}

@Composable @ReadOnlyComposable fun pageColors(): PageColors = PageColors(MaterialTheme.colorScheme, LocalDarkTheme.current)

/**
 * The roles on a header's [ground]: the dark scheme with white text and steps of the ground's own violet. The light sky is brighter than
 * dusk, so marks take a paler step there to keep reading as text.
 */
internal fun headerScheme(ground: Color): ColorScheme {
    fun lift(alpha: Float) = Color.White.copy(alpha = alpha).compositeOver(ground)
    val bright = ground == WebChromeLight.sky
    val muted = lift(if (bright) MUTED_ON_BRIGHT else MUTED)
    return BrandDark.copy(
        primary = if (bright) BrandDark.onPrimaryContainer else BrandDark.primary,
        onPrimary = ground,
        secondary = muted,
        onSecondary = ground,
        secondaryContainer = lift(BADGE),
        onSecondaryContainer = Color.White,
        tertiary = if (bright) BrandDark.onTertiaryContainer else BrandDark.tertiary,
        onTertiary = ground,
        error = if (bright) BrandDark.onErrorContainer else BrandDark.error,
        background = ground,
        onBackground = Color.White,
        surface = ground,
        onSurface = Color.White,
        surfaceVariant = lift(HIGH),
        onSurfaceVariant = muted,
        outline = lift(OUTLINE),
        outlineVariant = lift(HAIRLINE),
        surfaceDim = ground,
        surfaceBright = lift(HIGHEST),
        surfaceContainerLowest = ground,
        surfaceContainerLow = lift(LOW),
        surfaceContainer = lift(MIDDLE),
        surfaceContainerHigh = lift(HIGH),
        surfaceContainerHighest = lift(HIGHEST),
    )
}

private const val MUTED = 0.8f
private const val MUTED_ON_BRIGHT = 0.88f
private const val BADGE = 0.16f
private const val OUTLINE = 0.6f
private const val HAIRLINE = 0.24f
private const val LOW = 0.04f
private const val MIDDLE = 0.06f
private const val HIGH = 0.08f
private const val HIGHEST = 0.12f
