package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.ClubEventCardBody
import io.github.solcott.activitytracker.app.ui.ClubIdentityRow
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.WeekStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.string

// The member's top of the club page (design D2, D3): the identity row and the This week card.

/** A member's club as one identity row with the Member menu at its end (design D2), with what every header has around it. */
internal fun LazyListScope.memberIdentity(state: ClubState, retry: () -> Unit, leave: () -> Unit) =
    identityItems(state, retry, leave, showsAction = false) {
        val basic = state.view?.basic ?: return@identityItems
        ClubIdentityRow(
            basic,
            line = ClubPageTexts.compactLine(state)?.string(),
            spoken = ClubPageTexts.identitySpoken(state)?.string(),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            domain = state.stewardBadge?.let { state.domain },
            steward = state.stewardBadge?.string(),
        ) {
            MemberMenu(state, !state.acting, leave)
        }
    }

/** The This week card, when it shows: on every view but About, and in a [wide] window's side pane on every view. */
internal fun LazyListScope.week(state: ClubState, wide: Boolean) {
    if (!state.showsWeek(wide)) return
    item(key = "week") { WeekCard(state) }
}

/**
 * This week at the club (design D3): under its heading, one card holding the next ride as the Events view's card body (opening the event),
 * then the week strip with its ringed event days and the week line of this week's totals, each only when it has something to show.
 */
@Composable
private fun WeekCard(state: ClubState) {
    val week = state.week ?: return
    val line = ClubPageTexts.weekLine(week.total, week.sport, LocalUnitSystem.current)?.string()
    ClubSection(ClubPageTexts.weekHeading.string()) {
        AppCard(Modifier.fillMaxWidth()) {
            Column {
                week.next?.let { next ->
                    ClubEventCardBody(
                        next,
                        Modifier.fillMaxWidth().highlight().clickable {
                            state.eventSink(ClubEvent.OpenEvent(next.uri.value))
                        },
                    )
                }
                if (week.next != null && (week.showsStrip || line != null)) AppStripDivider(Modifier.padding(horizontal = 16.dp))
                if (week.showsStrip || line != null) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (week.showsStrip) {
                            WeekStrip(
                                state.weekDays,
                                spoken = ClubPageTexts.weekSpoken(week).string(),
                                onDay = { day -> state.weekDayEvent(day.date)?.let(state.eventSink) },
                            )
                        }
                        line?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
