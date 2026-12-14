package io.github.solcott.activitytracker.data.clubs

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.dataresult.Outcome
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * The athlete's clubs with their unread discussion counts, for a sidebar that lists them (iPad's, desktop's panel). Nothing is read until
 * [run] is called, which a shell does only while it shows a sidebar: a count costs one request per club.
 *
 * "Last opened" is kept on this device only (privacy keeps it from the AppView), so the counts are the client's: each club's first page of
 * threads, against [ClubDiscussionRepository.lastOpened]. Opening a club's Discussions ([ClubDiscussionRepository.markOpened]) counts its
 * threads again.
 */
@SingleIn(SessionScope::class)
@Inject
class SidebarClubs(private val repository: ClubRepository, private val discussions: ClubDiscussionRepository) {
    /** The clubs, in My clubs' order; empty until first read, and kept as they were while a read is under way or fails. */
    val clubs: StateFlow<List<SidebarClub>>
        field = MutableStateFlow(emptyList())

    /**
     * Reads the clubs and their counts, at most [PARALLEL_READS] clubs' threads at once, then counts a club's threads again each time its
     * Discussions are opened. Runs until cancelled; a shell calls it again to read afresh (the app back in the foreground).
     */
    suspend fun run(): Unit = coroutineScope {
        val mine = runSuspendCatching { repository.myClubs() }.getOrNull() ?: return@coroutineScope
        val kept = clubs.value.associateBy { it.did }
        // A club already listed keeps its count until its threads are read again.
        clubs.value = mine.map { SidebarClub(it.did.value, it.displayName, it.avatar, kept[it.did.value]?.unread) }
        val reads = Semaphore(PARALLEL_READS)
        val threads = mine.map { club -> async { club.did to reads.withPermit { firstPage(club.did) } } }.awaitAll().toMap()
        // Each club's count follows when its Discussions were last opened: counted now, and again after each open. Counting reads the
        // device's database only, never the AppView.
        threads.forEach { (club, page) ->
            if (page == null) count(club, null) else launch { discussions.lastOpened(club).collect { count(club, page) } }
        }
    }

    /** [club]'s first page of threads, or null when it couldn't be read. */
    private suspend fun firstPage(club: Did): List<ClubThreadView>? = (discussions.threadsPage(club, null) as? Outcome.Data)?.data?.items

    private suspend fun count(club: Did, page: List<ClubThreadView>?) {
        val unread = page?.let { runSuspendCatching { discussions.unreadCount(club, it) }.getOrNull() }
        clubs.update { list -> list.map { if (it.did == club.value) it.copy(unread = unread) else it } }
    }

    private companion object {
        const val PARALLEL_READS = 4
    }
}
