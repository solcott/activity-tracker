package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.theme.LocalDarkTheme
import io.github.solcott.activitytracker.app.ui.theme.WebChromeColors
import io.github.solcott.activitytracker.app.ui.theme.WebChromeDark
import io.github.solcott.activitytracker.app.ui.theme.WebChromeLight
import io.github.solcott.activitytracker.data.layout.SkyRanges
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The web shell's header (ui/web-shell), which a page's [AppTopBar] draws into while the shell provides it ([LocalWebChrome]): the bar the
 * shell pins at the top shows the shown [page]'s title once its heading has scrolled away under it.
 */
@Stable
class WebChrome(
    /** What the site's footer says under its ranges: the shell's links. Every page's list or column ends with it ([WebChromeFooter]). */
    val footer: @Composable () -> Unit = {},
) : ShellPageHolder {
    /** The page whose heading is in the sky now, or null for a page with no [AppTopBar]. */
    override var page: ShellPage? by mutableStateOf(null)

    /** The full-screen flow open over the page, which draws its own plain bar: only its title is the shell's, for the browser tab. */
    internal var flow: ShellPage? by mutableStateOf(null)

    /** What the browser tab is named after ([WebDocumentTitle]): the flow in front, else the page; null while neither has a title. */
    val tabTitle: String?
        get() = (flow ?: page)?.title?.takeIf { it.isNotBlank() }

    /**
     * What the shown page adds after its title in the header once its heading has scrolled away ([WebHeaderExtra]): the feed's filters as
     * one button (ui/web-shell). Null for none.
     */
    var headerExtra: HeaderExtra? by mutableStateOf(null)
        internal set
}

/**
 * The web shell, while it frames the screens as a website: a screen's [AppTopBar] then draws its heading in the violet sky under the
 * shell's bar, and scrolls away with the page ([rememberAppTopBarScrollBehavior]). Null on Android and desktop, in full-screen flows and in
 * a pane beside another (Settings' list and page).
 */
val LocalWebChrome = staticCompositionLocalOf<WebChrome?> { null }

/** The web shell's colours in the current scheme. */
@Composable @ReadOnlyComposable fun webChromeColors(): WebChromeColors = if (LocalDarkTheme.current) WebChromeDark else WebChromeLight

/** The width the web shell's bar, headings and footer share: the content's 1040dp plus their side margins. */
val WebChromeMaxWidth = 1104.dp

/** A web shell row's side margin: 32dp, or 16dp in a window under 600dp. */
fun webChromeMargin(compact: Boolean): Dp = if (compact) 16.dp else 32.dp

/**
 * A page's heading in the web shell's sky: the title (a picker with [titleMenu]) and [subtitle] on the left, [actions] on the right, then
 * the two ranges. It draws no back button: a website's Back is the browser's, which runs the page's own (ui/web-history). With a [barState]
 * it scrolls away with the page, unsquashed: its height shrinks by what the page has scrolled and its content moves up by the same, so the
 * shell's bar takes over the title.
 */
@Composable
internal fun SkyTopBar(
    chrome: WebChrome,
    title: String,
    subtitle: String?,
    barState: TopAppBarState?,
    titleMenu: ImmutableList<AppMenuItem>?,
    titleIcon: (@Composable () -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    titleShown: Boolean = true,
    skyWeek: SkyWeek? = null,
    header: PageHeader = PageHeader.None,
    ground: Color? = null,
) {
    val page = remember(chrome) { ShellPage() }
    // A page whose own headline names it (it hides its title until that has gone) never has its title in the heading, only in the shell's
    // bar,
    // as on desktop. Added once the headline had gone, it made the heading taller, which moved the headline and took the title away again,
    // every frame. A blank title settles nothing: the web's strings load a moment after the page's first frame.
    var namesItself by remember { mutableStateOf(false) }
    if (!titleShown) namesItself = true
    val ownHeadline = namesItself || title.isBlank()
    page.title = title
    page.titleMenu = titleMenu
    page.barState = barState
    // A header holding the title is taller than the heading, so the bar takes the title when the header's own has gone.
    page.headlineGone = if (header != PageHeader.None && ownHeadline) titleShown else null
    RegisterShellPage(chrome, page)
    // A header on a colour of its own starts right under the shell's bar, with no violet between them (ui/web-shell).
    if (ground != null) return
    val colors = webChromeColors()
    ScrollAwayHeading(barState, modifier) {
        // A page named by its own sign (a place page's, over its map) leaves the heading only its actions.
        if (ownHeadline && subtitle == null && header == PageHeader.None) {
            SkyActions(colors, actions)
        } else {
            SkyContent(colors, title.takeUnless { ownHeadline }, subtitle, titleMenu, titleIcon, actions, skyWeek, header)
        }
    }
}

/**
 * The shown page's title in the shell's bar, once its heading has scrolled most of the way under it: it fades in over the last stretch, and
 * keeps the heading's [ShellPage.titleMenu]. Nothing while the heading is in view, or for a page with no heading.
 */
@Composable
fun WebChromeTitle(chrome: WebChrome, modifier: Modifier = Modifier) {
    val page = chrome.page
    val shown by remember(page) { computedStateOf { page?.titleInBar == true } }
    if (page == null || !shown) return
    val colors = webChromeColors()
    Row(
        modifier.graphicsLayer { alpha = page.titleAlpha },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.padding(end = 16.dp).width(1.dp).height(24.dp).background(colors.onSky.copy(alpha = 0.28f)))
        CompositionLocalProvider(LocalContentColor provides colors.onSky) {
            Box(Modifier.weight(1f, fill = false)) {
                TopBarTitle(page.title, MaterialTheme.typography.titleMedium.copy(color = colors.onSky), page.titleMenu)
            }
            chrome.headerExtra?.let { extra ->
                Box(Modifier.padding(start = 16.dp)) { extra.content() }
            }
        }
    }
}

/**
 * The site's footer, which closes a page's list or column in the web shell: the ranges again, seen from the other side, rising from a dusk
 * band holding [WebChrome.footer]. It spans the window even inside a padded column: [startPadding] and [endPadding] are how far the column
 * is inset on each side (apart once the column stands under the heading). Nothing outside the web shell.
 */
@Composable
fun WebChromeFooter(modifier: Modifier = Modifier, startPadding: Dp = 0.dp, endPadding: Dp = startPadding) {
    val chrome = LocalWebChrome.current ?: return
    if (!LocalShowsFooter.current) return
    val colors = webChromeColors()
    Column(
        // The tag inside the widening, so a test reads the band as drawn, across the window.
        modifier
            .layout { measurable, constraints ->
                val start = startPadding.roundToPx()
                val width = constraints.maxWidth + start + endPadding.roundToPx()
                val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                layout(constraints.maxWidth, placeable.height) { placeable.placeRelative(-start, 0) }
            }
            .testTag(TestTags.WEB_FOOTER),
    ) {
        RidgeRanges(
            colors,
            Modifier.fillMaxWidth().height(96.dp),
            far = FarRange.mirrored(),
            near = NearRange.mirrored(),
            sky = MaterialTheme.colorScheme.background,
            ground = colors.dusk,
            groundColor = colors.dusk,
        )
        Box(Modifier.fillMaxWidth().background(colors.dusk), contentAlignment = Alignment.TopCenter) {
            BoxWithConstraints(Modifier.widthIn(max = WebChromeMaxWidth).fillMaxWidth()) {
                val compact = maxWidth < WindowWidth.MEDIUM_MIN
                CompositionLocalProvider(LocalContentColor provides colors.onDuskMuted) {
                    Box(Modifier.padding(horizontal = webChromeMargin(compact)).padding(top = 20.dp, bottom = 40.dp)) {
                        chrome.footer()
                    }
                }
            }
        }
    }
}

/** A range seen from the other side, so the footer's peaks don't repeat the header's. */
private fun ImmutableList<Offset>.mirrored(): ImmutableList<Offset> = reversed().map { Offset(RANGE_SPAN - it.x, it.y) }.toImmutableList()

/**
 * The sky's foot: a far range behind a near one, their peaks eased, closing on a strip of the page's own colour. Drawn from [far] and
 * [near], each a run of points across [RANGE_SPAN]dp, `x` in dp and `y` as a fraction of the height (0 the top).
 */
@Composable
fun RidgeRanges(
    colors: WebChromeColors,
    modifier: Modifier = Modifier,
    far: ImmutableList<Offset> = FarRange,
    near: ImmutableList<Offset> = NearRange,
    ground: Color = MaterialTheme.colorScheme.background,
    sky: Color = colors.sky,
    groundHeight: Dp = 6.dp,
    groundColor: Color? = null,
) {
    Spacer(
        modifier.drawWithCache {
            val farPath = range(far, size)
            val nearPath = range(near, size)
            val strip = groundHeight.toPx()
            onDrawBehind {
                drawRect(sky)
                drawPath(farPath, colors.farRange)
                drawPath(nearPath, groundColor ?: colors.nearRange)
                drawRect(ground, topLeft = Offset(0f, size.height - strip))
            }
        },
    )
}

/**
 * One range: straight slopes between the points, each peak and valley rounded over [EASE] of the slopes either side, filled to the foot.
 */
private fun Density.range(points: List<Offset>, size: Size): Path =
    rangePath(projected(points, size.width, size.height), size.width, size.height)

/**
 * A run of [points] ([RANGE_SPAN]dp wide, `y` a fraction of [height]) in pixels across [width]: at a fixed scale, centred and repeated
 * across a window wider than one run, so a narrow window shows fewer peaks, not sharper ones.
 */
internal fun Density.projected(points: List<Offset>, width: Float, height: Float): List<Offset> {
    val span = RANGE_SPAN.dp.toPx()
    val runs = kotlin.math.ceil(width / span).toInt().coerceAtLeast(1)
    val left = (width - span * runs) / 2
    return (0 until runs).flatMap { run ->
        points.drop(if (run == 0) 0 else 1).map { Offset(left + (run * RANGE_SPAN + it.x).dp.toPx(), it.y * height) }
    }
}

/** The sky's heading in a wide window: 40px, tracked in a little, as the approved web sketch sets it. */
private fun ranges(xy: List<Float>): ImmutableList<Offset> = xy.chunked(2) { (x, y) -> Offset(x, y) }.toImmutableList()

/** How wide one run of a range is, in dp: a window wider repeats it, a narrower one shows part of it, so the slopes keep their angle. */
private const val RANGE_SPAN = SkyRanges.SPAN

/** The far range: broad, darker, behind. */
val FarRange: ImmutableList<Offset> = ranges(SkyRanges.FAR)

/** The near range: sharper, lighter, meeting the page. */
val NearRange: ImmutableList<Offset> = ranges(SkyRanges.NEAR)
