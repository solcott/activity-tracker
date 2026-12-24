package io.github.solcott.activitytracker.app.explore

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.MapInsets
import io.github.solcott.activitytracker.app.sideListFits
import io.github.solcott.activitytracker.app.sidePaneFits
import io.github.solcott.activitytracker.app.ui.MapBrowseHover
import io.github.solcott.activitytracker.app.ui.MapSheetDetent
import io.github.solcott.activitytracker.app.ui.SearchField
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.string

/** Where the places go: in a sheet, at the side of a window too short for one, or in a wide window's panel with the search. */
internal enum class ExploreLayout {
    Sheet,
    Side,
    Panel;

    companion object {
        fun of(width: Dp, height: Dp): ExploreLayout {
            val (w, h) = width.value.toDouble() to height.value.toDouble()
            return when {
                sidePaneFits(w, h) -> Panel
                sideListFits(w, h) -> Side
                else -> Sheet
            }
        }
    }
}

/** How much of the map what floats over it hides, as each part is measured. */
@Stable
internal class MapCover {
    var height by mutableStateOf(0.dp)

    /** The search and chips along the map's top, their inset from the window's edge included. */
    var top by mutableStateOf(0.dp)

    /** The list at the side, its margins and its inset from the window's edge included. */
    var side by mutableStateOf(0.dp)

    /** The resting sheet. */
    var sheet by mutableStateOf(0.dp)

    /** The chosen place's card. */
    var card by mutableStateOf(0.dp)

    /** Whether what [layout] floats over the map has been measured, the card too when [cardShown]: until then its middle isn't known. */
    fun measured(layout: ExploreLayout, cardShown: Boolean): Boolean =
        when (layout) {
            ExploreLayout.Panel -> !cardShown || card > 0.dp
            ExploreLayout.Side -> top > 0.dp && side > 0.dp
            ExploreLayout.Sheet -> height > 0.dp && top > 0.dp && sheet > 0.dp && (!cardShown || card > 0.dp)
        }

    /** What [layout] hides of the map while it lists places, its sheet resting at [detent]. */
    fun area(layout: ExploreLayout, detent: MapSheetDetent, safe: WindowInsets, density: Density, direction: LayoutDirection): MapInsets {
        val rtl = direction == LayoutDirection.Rtl
        return when (layout) {
            ExploreLayout.Panel -> besidePanel(rtl)
            ExploreLayout.Side -> {
                val far = with(density) { (if (rtl) safe.getLeft(density, direction) else safe.getRight(density, direction)).toDp() }
                val (left, right) = if (rtl) far to side else side to far
                MapInsets(top = top.value.toDouble(), left = left.value.toDouble(), right = right.value.toDouble())
            }
            ExploreLayout.Sheet -> aboveSheet(detent)
        }
    }

    /** Between the search and the sheet, a full sheet counting as a halfway one: the map's area is the one it last showed. */
    private fun aboveSheet(detent: MapSheetDetent): MapInsets =
        MapInsets(top = top.value.toDouble(), bottom = (if (detent == MapSheetDetent.Full) height / 2 else sheet).value.toDouble())

    /** Beside the panel. */
    private fun besidePanel(rtl: Boolean): MapInsets {
        val side = (PANEL_WIDTH + PANEL_MARGIN).value.toDouble()
        return if (rtl) MapInsets(right = side) else MapInsets(left = side)
    }

    /**
     * [area] with the card at its bottom in place of a sheet; at the side it hides no more than the list did. The list's own area stays as
     * it was, so choosing a place loads nothing.
     */
    fun withCard(area: MapInsets, layout: ExploreLayout): MapInsets =
        if (layout == ExploreLayout.Side) area else area.copy(bottom = card.value.toDouble())
}

/** The search and the kind chips over the map's top, clear of [insets], its height told to [cover]. */
@Composable
internal fun FloatingSearch(state: ExploreState, cover: MapCover, insets: WindowInsets, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    Column(
        modifier
            .fillMaxWidth()
            .onSizeChanged { cover.top = with(density) { it.height.toDp() } }
            .windowInsetsPadding(insets)
            .padding(top = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SearchField(
            state.browse.query,
            ExploreTexts.searchLabel.string(),
            Modifier.padding(horizontal = 16.dp).widthIn(max = SEARCH_MAX_WIDTH).fillMaxWidth(),
            floating = true,
        )
        ExploreChips(state, floating = true, sidePadding = 16.dp)
    }
}

/**
 * A phone's on its side: the places [listWidth] wide down the leading edge, or the chosen one's [card] in their place, and the search and
 * chips over the map beside them, which keeps the window's whole height.
 */
@Composable
internal fun BoxScope.ExploreSide(
    state: ExploreState,
    hover: MapBrowseHover,
    listState: LazyListState,
    cover: MapCover,
    listWidth: Dp,
    cardShown: Boolean,
    card: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    FloatingSearch(
        state,
        cover,
        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End),
        Modifier.align(Alignment.TopEnd).padding(start = cover.side),
    )
    Box(
        Modifier.align(Alignment.CenterStart)
            .fillMaxHeight()
            .onSizeChanged { cover.side = with(density) { it.width.toDp() } }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))
            .padding(start = SIDE_MARGIN, top = SIDE_MARGIN, bottom = SIDE_MARGIN)
            .width(listWidth)
            .testTag(TestTags.EXPLORE_SIDE),
    ) {
        AnimatedVisibility(!cardShown, enter = fadeIn(), exit = fadeOut()) {
            FloatingSurface(Modifier.fillMaxSize()) {
                Column(Modifier.padding(top = 8.dp)) {
                    ExploreHeading(state)
                    ExploreList(state, hover, listState, Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
        AnimatedVisibility(cardShown, Modifier.align(Alignment.BottomStart), enter = fadeIn(), exit = fadeOut()) {
            // Large text can make it taller than the window.
            FloatingSurface(Modifier.fillMaxWidth()) { Box(Modifier.verticalScroll(rememberScrollState())) { card() } }
        }
    }
}

/** A rounded surface floating over the map: the panel, the list at the side and the cards. */
@Composable
internal fun FloatingSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = PANEL_SHADOW,
        content = content,
    )
}

/** The side list's margin from the edges of a short window. */
private val SIDE_MARGIN: Dp = 12.dp

/** The widest the search grows along a Medium window's top. */
private val SEARCH_MAX_WIDTH: Dp = 560.dp

/** How far everything floating over the map is lifted off it. */
private val PANEL_SHADOW: Dp = 3.dp
