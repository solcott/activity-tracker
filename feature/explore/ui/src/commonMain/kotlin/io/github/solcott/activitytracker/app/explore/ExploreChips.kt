package io.github.solcott.activitytracker.app.explore

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.browse.MapBrowseEvent
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.browse.NameScope
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import kotlinx.collections.immutable.toImmutableList

/**
 * The kinds of place, one chosen, led by where a name is searched while one is (places/explore). They scroll sideways under a finger, after
 * a menu of them all; with a pointer, which has no easy way to scroll, they wrap instead. [floating] over the map they stand on its
 * controls' surface.
 */
@Composable
internal fun ExploreChips(state: ExploreState, floating: Boolean, sidePadding: Dp, modifier: Modifier = Modifier) {
    val menu = LocalUiPlatform.current.isMobile
    val chips: @Composable () -> Unit = {
        if (state.browse.offersScope) ScopeChip(state, floating)
        // Under a finger the later kinds start off the screen: the menu names every one.
        if (menu) KindMenu(state, floating)
        state.kindChips.forEach { chip ->
            AppFilterChip(
                selected = state.isChosen(chip),
                onClick = { state.eventSink(chip.event) },
                label = { Text(chip.label.string()) },
                floating = floating,
            )
        }
    }
    if (menu) {
        Row(
            modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup().padding(horizontal = sidePadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            chips()
        }
    } else {
        FlowRow(
            modifier.fillMaxWidth().selectableGroup().padding(horizontal = sidePadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            chips()
        }
    }
}

/** Every kind of place in one menu, the chosen one marked, at the start of the row that scrolls. */
@Composable
private fun KindMenu(state: ExploreState, floating: Boolean) {
    AppMenuChip(
        ExploreTexts.kindMenu.string(),
        // The chosen kind's own chip is filled.
        selected = false,
        items =
            state.kindChips
                .map { chip -> AppMenuItem(chip.label.string(), checked = state.isChosen(chip)) { state.eventSink(chip.event) } }
                .toImmutableList(),
        floating = floating,
    )
}

/** Where a name is searched, This area or Everywhere, as a chip that opens the two. */
@Composable
private fun ScopeChip(state: ExploreState, floating: Boolean) {
    val browse = state.browse
    AppMenuChip(
        MapBrowseTexts.scope(browse.scope).string(),
        // A choice either way, never a filter that is off.
        selected = false,
        items =
            NameScope.entries
                .map { scope ->
                    AppMenuItem(MapBrowseTexts.scope(scope).string(), checked = scope == browse.scope) {
                        browse.eventSink(MapBrowseEvent.ScopeChanged(scope))
                    }
                }
                .toImmutableList(),
        floating = floating,
    )
}

/** A filter that opens a menu, saying its value and filled while it narrows the list. */
@Composable
internal fun FilterMenu(state: ExploreState, menu: ExploreMenu) {
    AppMenuChip(
        menu.label.string(),
        selected = menu.narrows,
        contentDescription = menu.spoken.string(),
        items =
            menu.choices
                .map { chip -> AppMenuItem(chip.label.string(), checked = state.isChosen(chip)) { state.eventSink(chip.event) } }
                .toImmutableList(),
    )
}
