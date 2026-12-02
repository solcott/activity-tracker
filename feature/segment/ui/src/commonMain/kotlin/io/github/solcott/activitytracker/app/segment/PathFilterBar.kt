package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.SearchField
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.toImmutableList

/**
 * The Trail page's search and filters (segments/path-filters): the search field, then one row of chips scrolled sideways: the sport chips,
 * the difficulty, direction and length menus, and the sort menu. Each shows only when the state offers it.
 */
@Composable
internal fun PathFilterBar(state: PathState, modifier: Modifier = Modifier) {
    val sports = state.sportOptions
    if (!state.searchable && sports.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.searchable) {
            SearchField(state.query, PathTexts.search.string(), Modifier.fillMaxWidth().testTag(TestTags.PATH_SEARCH))
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (sport in sports) {
                AppFilterChip(
                    selected = state.isChosen(sport),
                    onClick = { state.eventSink(state.sportEvent(sport)) },
                    label = { Text(sport.label.string()) },
                )
            }
            if (state.searchable) {
                if (sports.isNotEmpty()) VerticalDivider(Modifier.height(24.dp))
                val levels = state.levels
                if (levels.isNotEmpty()) {
                    AppMenuChip(
                        state.difficultyLabel.string(),
                        contentDescription = PathTexts.filterDescription(PathTexts.difficulty, state.difficultyLabel).string(),
                        selected = state.filter.levels.isNotEmpty(),
                        items =
                            levels
                                .map { option ->
                                    AppMenuItem(PathTexts.level(option).string(), checked = state.isChosen(option)) {
                                        state.eventSink(state.levelEvent(option))
                                    }
                                }
                                .toImmutableList(),
                    )
                }
                val ways = state.ways
                if (ways.isNotEmpty()) {
                    AppMenuChip(
                        state.directionLabel.string(),
                        contentDescription = PathTexts.filterDescription(PathTexts.direction, state.directionLabel).string(),
                        selected = state.filter.ways.isNotEmpty(),
                        items =
                            ways
                                .map { way ->
                                    AppMenuItem(PathTexts.way(way).string(), checked = state.isChosen(way)) {
                                        state.eventSink(state.wayEvent(way))
                                    }
                                }
                                .toImmutableList(),
                    )
                }
                val lengths = state.lengths
                if (lengths.isNotEmpty()) {
                    AppMenuChip(
                        state.lengthLabel.string(),
                        contentDescription = PathTexts.filterDescription(PathTexts.length, state.lengthLabel).string(),
                        selected = state.filter.lengths.isNotEmpty(),
                        items =
                            lengths
                                .map { option ->
                                    AppMenuItem(state.lengthText(option).string(), checked = state.isChosen(option)) {
                                        state.eventSink(state.lengthEvent(option))
                                    }
                                }
                                .toImmutableList(),
                    )
                }
                AppMenuChip(
                    PathTexts.sort(state.sortChoice).string(),
                    contentDescription = state.sortLabel.string(),
                    selected = false,
                    icon = AppIcon.Sort,
                    items =
                        state.sorts
                            .map { option ->
                                AppMenuItem(PathTexts.sort(option).string(), checked = state.isChosen(option)) {
                                    state.eventSink(state.sortEvent(option))
                                }
                            }
                            .toImmutableList(),
                )
            }
        }
    }
}
