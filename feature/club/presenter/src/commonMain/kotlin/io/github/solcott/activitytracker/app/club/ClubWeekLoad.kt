package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.data.clubs.ClubEventRepository
import io.github.solcott.activitytracker.data.clubs.ClubStatsRepository
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubEventsWhen
import io.github.solcott.activitytracker.lexicon.app.ClubStatsPeriod
import io.github.solcott.activitytracker.lexicon.app.cancelled
import io.github.solcott.dataresult.Outcome
import io.github.solcott.dataresult.dataOrNull
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

/**
 * This week at the club (design D3) for a [club] the viewer is a member of, read beside the feed: the first upcoming and past pages of its
 * events while [eventsOn] (the next uncancelled event, and this week's), and this week's totals for its default sport. Each part is read on
 * its own, so a failure hides only that part; null for a non-member, who reads nothing.
 */
@Composable
@Suppress("LongParameterList") // The club, whether it has events, the reload, and what it reads through.
internal fun rememberClubWeek(
    club: Did?,
    eventsOn: Boolean?,
    reloadKey: Int,
    events: ClubEventRepository,
    stats: ClubStatsRepository,
    clock: Clock,
): ClubWeek? {
    var week by rememberRetained(club) { mutableStateOf<ClubWeek?>(null) }
    // The viewer's day, moved on at midnight so a page left open past it shows the new day, and the new week from Monday. A clock that
    // doesn't move (tests, previews) ends it, rather than waking for a midnight that never comes.
    val zone = TimeZone.currentSystemDefault()
    val today by
        produceState(clock.todayIn(zone), clock, zone) {
            while (true) {
                val before = clock.now()
                val next = value.plus(DatePeriod(days = 1)).atStartOfDayIn(zone)
                delay((next - before).coerceAtLeast(Duration.ZERO) + MIDNIGHT_SLACK)
                if (clock.now() == before) break
                value = clock.todayIn(zone)
            }
        }
    LaunchedEffect(club, eventsOn, reloadKey, today) {
        val did = club ?: return@LaunchedEffect
        coroutineScope {
            val totals = async {
                stats.clubStats(did, null, ClubStatsPeriod.THIS_WEEK, today).first { it !is Outcome.Loading }.dataOrNull()
            }
            val upcoming = async {
                if (eventsOn == true) events.eventsPage(did, ClubEventsWhen.UPCOMING, null).dataOrNull()?.items else null
            }
            val past = async { if (eventsOn == true) events.eventsPage(did, ClubEventsWhen.PAST, null).dataOrNull()?.items else null }
            val soon: List<ClubEventView>? = upcoming.await()
            val before: List<ClubEventView>? = past.await()
            val counted = totals.await()
            week =
                ClubWeek(
                    today = today,
                    next = soon?.firstOrNull { !it.cancelled },
                    events = ClubWeek.eventsThisWeek(soon.orEmpty() + before.orEmpty(), today).toImmutableList(),
                    eventsKnown = soon != null && before != null,
                    sport = counted?.sport,
                    total = counted?.total,
                )
        }
    }
    return week.takeIf { club != null }
}

/** How long after midnight the day moves on, so a clock a little behind the timer still reads the new day. */
private val MIDNIGHT_SLACK = 1.seconds
