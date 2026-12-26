package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList

/**
 * What an Android tab's first page puts in its sky (ui/phone-sky), given to its [AppTopBar]: the athlete's [week] as the ranges (the
 * default ranges without one), a [head] over them (the feed's figures) and a [mark] on their foot (the profile's photo).
 */
@Immutable
class TabSky(
    val week: SkyWeek? = null,
    val head: (@Composable () -> Unit)? = null,
    val mark: (@Composable () -> Unit)? = null,
)

/**
 * Whether this page opens in the sky as an Android tab (ui/phone-sky): the first page of a tab, whose [AppTopBar] is then [TabSkyTopBar].
 * Pages deeper in a tab keep Material's plain bar, so the sky says the athlete is at the top.
 */
@Composable
@ReadOnlyComposable
fun showsTabSky(): Boolean =
    LocalUiPlatform.current == UiPlatform.Android &&
        LocalIsNavRoot.current &&
        LocalPaneHeader.current == PaneHeader.None &&
        LocalWebChrome.current == null

/**
 * An Android tab's heading (ui/phone-sky): the title and [actions] in white on the brand violet, running under the status bar, then the
 * [tabSky]'s head and its two ranges. As the page scrolls, everything under the title slides away beneath it and the violet bar stays, over
 * the page as the dusk bar is under it. A window too short for both (a phone on its side) starts with only the bar, and a pull down brings
 * the rest.
 *
 * A [TabSky.mark] straddles the ranges' foot and the page, its middle on the edge; the title then waits until the mark has gone, since the
 * page names itself under it.
 */
@Suppress("LongParameterList") // AppTopBar's own, handed on.
@Composable
internal fun TabSkyTopBar(
    title: String,
    subtitle: String?,
    titleMenu: ImmutableList<AppMenuItem>?,
    barState: TopAppBarState?,
    tabSky: TabSky,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
) {
    LightStatusBarIcons()
    val colors = webChromeColors()
    val page = MaterialTheme.colorScheme.background
    val short = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < WindowWidth.EXPANDED_MIN_HEIGHT
    var placed by rememberSaveable { mutableStateOf(false) }
    val drag = rememberDraggableState { delta -> barState?.let { it.heightOffset += delta } }
    Layout(
        content = {
            CompositionLocalProvider(LocalContentColor provides colors.onSky) {
                Box(Modifier.graphicsLayer { alpha = 1f - ((barState?.collapsedFraction ?: 0f) * FADE).coerceIn(0f, 1f) }) {
                    Scene(tabSky)
                }
                Box { tabSky.mark?.invoke() }
                BarRow(
                    title,
                    subtitle,
                    titleMenu,
                    titleAlpha = { if (tabSky.mark == null) 1f else barState?.collapsedFraction ?: 0f },
                    actions,
                )
            }
        },
        modifier =
            modifier
                .clipToBounds()
                .background(page)
                .draggable(drag, Orientation.Vertical, enabled = barState != null)
                .testTag(TestTags.TAB_SKY),
    ) { measurables, constraints ->
        val loose = constraints.copy(minHeight = 0, maxHeight = Int.MAX_VALUE)
        val (scene, photo, bar) = measurables.map { it.measure(loose) }
        val full = bar.height + scene.height + photo.height / 2
        val limit = (bar.height - full).toFloat()
        barState?.let {
            if (it.heightOffsetLimit != limit) it.heightOffsetLimit = limit
            if (!placed) {
                placed = true
                if (short) it.heightOffset = limit
            }
        }
        val offset = (barState?.heightOffset ?: 0f).coerceAtLeast(limit).roundToInt()
        layout(bar.width, full + offset) {
            scene.place(0, bar.height + offset)
            photo.place(0, bar.height + scene.height - photo.height / 2 + offset)
            bar.place(0, 0)
        }
    }
}

/** The violet row that stays: the title at a tab's size and the page's actions, clear of the status bar and the display cutout. */
@Composable
private fun BarRow(
    title: String,
    subtitle: String?,
    titleMenu: ImmutableList<AppMenuItem>?,
    titleAlpha: () -> Float,
    actions: @Composable RowScope.() -> Unit,
) {
    val colors = webChromeColors()
    Row(
        Modifier.fillMaxWidth()
            .background(colors.sky)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .heightIn(min = BAR_HEIGHT)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).graphicsLayer { alpha = titleAlpha() }.semantics { heading() }) {
            TopBarTitle(
                title,
                MaterialTheme.typography.headlineSmall.copy(color = colors.onSky, fontWeight = FontWeight.SemiBold),
                titleMenu,
            )
            subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSkyMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        actions()
    }
}

/** What slides away: the [tabSky]'s head, then the ranges down to the page. */
@Composable
private fun Scene(tabSky: TabSky) {
    val colors = webChromeColors()
    val memory = rememberSkyMemory()
    var grown by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth().background(colors.sky)) {
        val compact = maxWidth < WindowWidth.MEDIUM_MIN
        Column {
            tabSky.head?.let { Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) { it() } }
            // A page with a head keeps the week's height whatever its ranges, so nothing under it moves when the week loads.
            val height = if (tabSky.head != null) WEEK_RANGES else REST_RANGES
            if (tabSky.week != null) {
                WeekRanges(tabSky.week, colors, compact, grown, { grown = true }, Modifier.fillMaxWidth().height(height), memory)
            } else {
                RidgeRanges(colors, Modifier.fillMaxWidth().height(height), groundHeight = 0.dp)
            }
        }
    }
}

/**
 * The sky behind something of its own on Android (sign-in's headline): [content] in white on the violet over the default ranges, [ranges]
 * tall.
 */
@Composable
fun SkyBackdrop(modifier: Modifier = Modifier, ranges: Dp = BACKDROP_RANGES, content: @Composable () -> Unit) {
    LightStatusBarIcons()
    val colors = webChromeColors()
    Column(modifier.fillMaxWidth().background(colors.sky)) {
        CompositionLocalProvider(LocalContentColor provides colors.onSky) { content() }
        RidgeRanges(colors, Modifier.fillMaxWidth().height(ranges), groundHeight = 0.dp)
    }
}

/** White status bar icons while this shows, since the sky runs under them; the theme's own once nothing asks. Android only. */
@Composable internal expect fun LightStatusBarIcons()

private val BAR_HEIGHT = 64.dp
private val WEEK_RANGES = 148.dp
private val REST_RANGES = 88.dp
private val BACKDROP_RANGES = 120.dp

/** The scene has faded out by the time it is this much of the way (inverted) under the bar. */
private const val FADE = 1.25f
