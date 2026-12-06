package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.BoardChipRow
import io.github.solcott.activitytracker.app.ui.BoardChoiceChip
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.RankRow
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.lexicon.app.ClubLeaderEntry

// The club page's Stats (clubs/club-stats, design D9): the sport, period and ranking chips, the totals card, and the leaderboard.

/** The club's totals and leaderboard; until the totals first load, a spinner or why they failed. */
internal fun LazyListScope.stats(state: ClubState) {
    val retry = { state.eventSink(ClubEvent.RetryStats) }
    item(key = "stats-head") {
        ContentStateLayout(state.stats, UiError.Kind.LoadClubStats, retry) { content ->
            Column {
                RefreshStatus(state.stats, UiError.Kind.LoadClubStats, retry, Modifier.padding(horizontal = 16.dp))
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
        BoardChipRow {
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
        AppCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    ClubStatsTexts.span(state.statsPeriod, now, zone).string(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
}

/**
 * The leaderboard under its heading as one card of rank rows split by hairlines (design D5), the viewer's own place pinned in a card of its
 * own under it or why they aren't listed, and what counts.
 */
private fun LazyListScope.board(state: ClubState) {
    val retry = { state.eventSink(ClubEvent.RetryBoard) }
    item(key = "board-heading") { AppSectionHeader(ClubStatsTexts.leaderboard.string(), Modifier.padding(top = 16.dp)) }
    pagedRefreshStatus(state.board, UiError.Kind.LoadClubLeaderboard, retry)
    if (state.board.items.isNotEmpty()) {
        item(key = "board", contentType = "board") {
            AppStripCard(state.board.items, Modifier.padding(horizontal = 16.dp)) { _, entry -> BoardRow(state, entry) }
        }
    }
    pagedFooter(state.board, UiError.Kind.LoadClubLeaderboard, retry) {
        EmptyListText(ClubStatsTexts.empty(state.statsPeriod).string(), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    state.pinnedOwnEntry?.let { own ->
        item(key = "board-own") { AppStripCard(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp)) { BoardRow(state, own) } }
    }
    if (state.notListed) item(key = "board-not-listed") { NotListed(state) }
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
        placement = HighlightPlacement.Fill,
    )
}

@Composable
private fun NotListed(state: ClubState) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            ClubStatsTexts.notListed.string(),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.canListHere) {
            AppTextButton(onClick = { state.eventSink(ClubEvent.SetListedHere(true)) }) { Text(ClubStatsTexts.listMe.string()) }
        }
    }
}
