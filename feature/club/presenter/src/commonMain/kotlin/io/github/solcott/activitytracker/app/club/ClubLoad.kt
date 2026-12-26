package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.dataresult.Outcome
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow

/** One read of the club: the page's reload, and whether the viewer had just [joined] from it. */
internal data class ClubLoad(val reload: Int, val joined: Boolean)

/**
 * [club], and once more when the AppView counts the viewer as its member, if the club admitted them but it doesn't yet: they [joined] from
 * this page moments ago, or the club approved their request and this confirms it (clubs/club-membership). The AppView answers either before
 * it has read their confirmation, and until it has, it refuses what only members may read. [settled] is called when there is nothing more
 * to wait for: they're counted, they aren't joining, the confirmation failed, or the last try still didn't count them.
 */
internal fun ClubRepository.clubOnceCounted(club: String, joined: Boolean, settled: () -> Unit): Flow<Outcome<ClubView>> = flow {
    var served: ClubView? = null
    clubOutcome(club).collect { outcome ->
        if (outcome is Outcome.Data) served = outcome.data
        emit(outcome)
    }
    if (served?.let { isJoining(it, joined) } == true) counted(club)?.let { emit(it) }
    settled()
}

/**
 * Whether the club admitted the viewer and holds their confirmation, but [served], the AppView's answer, doesn't count them yet. One who
 * [joined] from this page has confirmed it already; an approved request is confirmed here, but never a club they left in this session: the
 * AppView may say it waits for them until it has read that they left.
 */
private suspend fun ClubRepository.isJoining(served: ClubView, joined: Boolean): Boolean {
    val viewer = served.basic.viewer
    return when {
        viewer?.member == true -> false
        joined -> true
        viewer?.unconfirmed == true && membershipsHere.value[served.basic.did] != false ->
            runSuspendCatching { confirm(served.basic.did) }.isSuccess
        else -> false
    }
}

/** The club once it counts the viewer as a member; null when it still doesn't at the last try. */
private suspend fun ClubRepository.counted(club: String): Outcome.Data<ClubView>? {
    repeat(MAX_MEMBER_WAITS) {
        delay(MEMBER_WAIT_MILLIS)
        val again = clubOutcome(club).filterIsInstance<Outcome.Data<ClubView>>().firstOrNull()
        if (again?.data?.basic?.viewer?.member == true) return again
    }
    return null
}

/** Stays loading until it's cancelled: a members' read while the AppView doesn't count the viewer yet. */
internal fun <T> heldLoad(): Flow<Outcome<T>> = flow {
    emit(Outcome.Loading)
    awaitCancellation()
}

/** How often, and how long apart, the club is asked for again before what the viewer may read is left to load, or fail, as it is. */
internal const val MAX_MEMBER_WAITS = 10
internal const val MEMBER_WAIT_MILLIS = 1_000L
