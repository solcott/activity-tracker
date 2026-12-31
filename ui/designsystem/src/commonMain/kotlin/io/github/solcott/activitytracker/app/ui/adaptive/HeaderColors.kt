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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import io.github.solcott.activitytracker.app.ui.theme.BrandDark
import io.github.solcott.activitytracker.app.ui.theme.BrandLight
import io.github.solcott.activitytracker.app.ui.theme.LocalDarkTheme
import io.github.solcott.activitytracker.app.ui.theme.WebChromeLight

/**
 * Whether a page opens on a coloured header (feed/activity-page-layout, clubs/club-page), and where it is beside the page's [AppTopBar].
 */
enum class PageHeader {
    /** The page has none: its bar is the page's own. */
    None,

    /** The header is under the bar, which takes its colour. */
    UnderBar,

    /** The header's photo is under the bar, which is clear over it: its buttons stand on [OverPhoto]. */
    UnderPhoto,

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
 *
 * A header on a [ground] of its own (a club's, clubs/club-page) is drawn in that instead, with white marks and buttons, since violet and
 * amber read as neither the brand nor the ground there. What it opens over the page, a menu or a sheet, keeps the page's colours.
 */
@Composable
fun HeaderColors(active: Boolean = true, ground: Color? = null, content: @Composable () -> Unit) {
    val drawnOn = ground ?: headerGround()
    val scheme = remember(drawnOn, ground == null) { headerScheme(drawnOn, neutral = ground != null) }
    val ink = if (active) scheme.onSurface else LocalContentColor.current
    val page = pageColors()
    val over = if (active && ground != null) LocalColorsOver.current ?: page else LocalColorsOver.current
    PageColors(if (active) scheme else page.scheme, page.dark || active).Provide(ink) {
        CompositionLocalProvider(LocalColorsOver provides over, content = content)
    }
}

/**
 * Draws [content] on the app's dusk as a header's is drawn, on every platform, the web included (whose headers are its sky): the winner's
 * band (DESIGN.md "Winner's band"). White text and dusk as the surface, the same in light and dark, with the keyboard focus ring in the
 * dusk's own light violet. The caller paints the ground (`colorScheme.surface` inside).
 */
@Composable
fun DuskColors(content: @Composable () -> Unit) {
    val dusk = shellColors().dusk
    val scheme = remember(dusk) { headerScheme(dusk) }
    PageColors(scheme, dark = true).Provide {
        CompositionLocalProvider(LocalIndication provides FocusRing.indication(), content = content)
    }
}

/** The page's colours inside a header on a ground of its own ([HeaderColors]), for what opens over the page; null elsewhere. */
private val LocalColorsOver = staticCompositionLocalOf<PageColors?> { null }

/** Draws a menu or sheet in the page's colours when it is opened from a header on a ground of its own. */
@Composable
internal fun ColorsOverPage(content: @Composable () -> Unit) {
    val page = LocalColorsOver.current
    if (page == null) content() else page.Provide { CompositionLocalProvider(LocalColorsOver provides null, content = content) }
}

/**
 * The podium's gold on dusk (DESIGN.md "Winner's band"): the winner's figure, crown and "You" tag, and every medallion's fill. Blaze
 * Amber's dark step, the same in light and dark, since it is the only one that reads on dusk.
 */
val PodiumGold: Color = Color(0xFFF5B83D)

/** A medallion's number and the "You" tag's words on [PodiumGold]. */
val OnPodiumGold: Color = Color(0xFF271900)

/** The header's black-violet, for what darkens a photo. */
private val BlackViolet = Color(red = 0.09f, green = 0.06f, blue = 0.16f)

/** Behind a button over a photo ([PageHeader.UnderPhoto]): black-violet, dark enough for its white label over a white picture. */
val OverPhoto: Color = BlackViolet.copy(alpha = 0.66f)

/**
 * Behind a profile portrait's words, from their top down, easing to nothing above them (DESIGN.md "Profile portrait"): over a white photo
 * the name stays above 9:1 and the muted handle above 5:1.
 */
val PortraitShade: Color = BlackViolet.copy(alpha = 0.8f)

/** A badge's chip on a portrait: white enough to show over any photo's shade, with white on it (above 4.5:1). */
val PortraitBadge: Color = Color.White.copy(alpha = 0.16f)

/** The initial standing on dusk where a portrait has no photo: a lifted dusk, decoration only. */
val PortraitLetter: Color = Color(0xFF4A3A78)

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

/** The light theme's colours, for what is drawn in its light tone on every header (a club's avatar). */
val LightPageColors: PageColors = PageColors(BrandLight, dark = false)

/**
 * The roles on a header's [ground]: the dark scheme with white text and steps of the ground's own violet. The light sky is brighter than
 * dusk, so marks take a paler step there to keep reading as text. A [neutral] scheme's marks and buttons are white.
 */
internal fun headerScheme(ground: Color, neutral: Boolean = false): ColorScheme {
    fun lift(alpha: Float) = Color.White.copy(alpha = alpha).compositeOver(ground)
    val bright = ground == WebChromeLight.sky
    val muted = lift(if (bright) MUTED_ON_BRIGHT else MUTED)
    val violet =
        BrandDark.copy(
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
    if (!neutral) return violet
    return violet.copy(
        primary = Color.White,
        primaryContainer = lift(BADGE),
        onPrimaryContainer = Color.White,
        tertiary = Color.White,
        tertiaryContainer = lift(BADGE),
        onTertiaryContainer = Color.White,
        error = BrandDark.onErrorContainer,
        onError = ground,
        surfaceTint = Color.White,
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
