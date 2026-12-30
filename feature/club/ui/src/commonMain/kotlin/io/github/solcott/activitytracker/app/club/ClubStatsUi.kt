package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.BoardChipRow
import io.github.solcott.activitytracker.app.ui.BoardChoiceChip
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.NotListedRow
import io.github.solcott.activitytracker.app.ui.RankRow
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppRowGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.underTabs
import io.github.solcott.activitytracker.app.ui.pagedCard
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.lexicon.app.ClubLeaderEntry

// The club page's Stats (clubs/club-stats, design D9): the sport, period and ranking chips, the totals, and the leaderboard.

/** The club's totals and leaderboard; until the totals first load, a spinner or why they failed. */
internal fun LazyListScope.stats(state: ClubState) {
    val retry = { state.eventSink(ClubEvent.RetryStats) }
    item(key = "stats-head") {
        ContentStateLayout(state.stats, UiError.Kind.LoadClubStats, retry, spinnerTop(state.stats)) { content ->
            Column {
                RefreshStatus(
                    state.stats,
                    UiError.Kind.LoadClubStats,
                    retry,
                    Modifier.padding(start = 16.dp, top = PageRhythm.UnderTabs, end = 16.dp),
                )
                when {
                    content == null -> Unit
                    !content.everCounted -> EmptyListText(ClubStatsTexts.never.string(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> StatsHead(state, content)
                }
            }
        }
    }
    if (state.statsContent?.everCounted == true) board(state)
}

@Composable
private fun StatsHead(state: ClubState, content: ClubStatsContent) {
    val units = LocalUnitSystem.current
    val now = LocalClock.current.now()
    val zone = LocalTimeZone.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BoardChipRow(
            Modifier.padding(top = (underTabs(MaterialTheme.typography.labelLarge, atLeast = CHIP) - CHIP_ROW_TOP).coerceAtLeast(0.dp)),
        ) {
            state.statsChoices.forEachIndexed { index, choice ->
                BoardChoiceChip(
                    choice,
                    onSelect = { value ->
                        state.eventSink(
                            when (index) {
                                0 -> ClubEvent.SelectStatsSport(value)
                                1 -> ClubEvent.SelectStatsPeriod(value)
                                else -> ClubEvent.SelectRankBy(value)
                            },
                        )
                    },
                )
            }
        }
        AppGroup(
            title = ClubStatsTexts.span(state.statsPeriod, now, zone).string(),
            top = PageRhythm.HeadingGap,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ClubStatsTexts.figures(content.total, content.sport, units).forEach { figure ->
                    AppStat(figure.value.string(), figure.label.string(), Modifier.weight(1f))
                }
            }
            Text(
                ClubStatsTexts.summary(content.total).string(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The leaderboard under its heading as rank rows split by hairlines (design D5), the viewer's own place after them or why they aren't
 * listed, and what counts.
 */
private fun LazyListScope.board(state: ClubState) {
    val retry = { state.eventSink(ClubEvent.RetryBoard) }
    item(key = "board-heading") { AppGroupHeader(ClubStatsTexts.leaderboard.string()) }
    pagedCard(
        state.board,
        UiError.Kind.LoadClubLeaderboard,
        retry,
        key = "board",
        empty = { EmptyListText(ClubStatsTexts.empty(state.statsPeriod).string(), color = MaterialTheme.colorScheme.onSurfaceVariant) },
    ) { entries ->
        AppRowGroup(entries, top = 0.dp) { _, entry -> BoardRow(state, entry) }
    }
    state.pinnedOwnEntry?.let { own ->
        item(key = "board-own") { AppGroupRow(first = false) { BoardRow(state, own) } }
    }
    if (state.notListed) {
        item(key = "board-not-listed") {
            NotListedRow(
                ClubStatsTexts.notListed.string(),
                onListMe = { state.eventSink(ClubEvent.SetListedHere(true)) }.takeIf { state.canListHere },
                Modifier.padding(start = 16.dp, top = 8.dp),
            )
        }
    }
    item(key = "board-footer") { AppSectionFooter(ClubStatsTexts.footer(state.isMember).string(), Modifier.padding(vertical = 12.dp)) }
}

@Composable
private fun BoardRow(state: ClubState, entry: ClubLeaderEntry, modifier: Modifier = Modifier) {
    val units = LocalUnitSystem.current
    val sport = state.statsSport ?: return
    RankRow(
        rank = ClubStatsTexts.rank(entry).string(),
        accented = ClubStatsTexts.isPodium(entry),
        athlete = entry.actor,
        detail = ClubStatsTexts.entryDetail(entry, sport, state.rankBy, units).string(),
        value = ClubStatsTexts.entryValue(entry, state.rankBy, units).string(),
        onClick = { state.eventSink(ClubEvent.OpenMember(entry.actor.did.value)) },
        modifier = modifier,
        own = state.isOwn(entry),
        placement = HighlightPlacement.Row,
    )
}

// A chip as it is drawn, and the space BoardChipRow keeps over it.
private val CHIP = 32.dp
private val CHIP_ROW_TOP = 8.dp
