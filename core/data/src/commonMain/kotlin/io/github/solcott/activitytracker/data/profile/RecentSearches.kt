package io.github.solcott.activitytracker.data.profile

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.RecentSearchEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.transform

/**
 * The signed-in athlete's recent athlete searches (graph/recent-searches): accounts they opened from Search, newest first, kept in Room on
 * this device only and never written to the PDS, the AppView or a space. At most 20 per account; opening one again moves it to the top. An
 * account the athlete blocks is left out and dropped from the table. Signing out deletes the account's rows ([AuthRepository.signOut]).
 */
@SingleIn(SessionScope::class)
@Inject
class RecentSearches(
    db: AppDatabase,
    private val clients: SessionClients,
    feed: FeedRepository,
    private val clock: Clock,
) {
    private val dao = db.recentSearches()
    private val account: String
        get() = clients.did.value

    /** The recent searches, newest first, as person rows without a latest activity, sports or relationship (none of which is kept). */
    val recent: Flow<List<ProfileViewBasic>> =
        combine(dao.observe(account), feed.localBlocks.entries) { rows, _ -> rows }
            .transform { rows ->
                val blocked = rows.filter { feed.localBlocks.blocked(Did(it.did)) == true }
                emit(rows.filterNot { it in blocked }.map { it.toView() })
                if (blocked.isNotEmpty()) dao.deleteAll(account, blocked.map { it.did })
            }

    /** Records [opened] as the newest search. The athlete's own account isn't recorded. */
    suspend fun record(opened: ProfileViewBasic) {
        if (opened.did == clients.did) return
        dao.record(
            RecentSearchEntity(
                account = account,
                did = opened.did.value,
                handle = opened.handle.value,
                displayName = opened.displayName,
                avatar = opened.avatar,
                searchedAt = clock.now().toEpochMilliseconds(),
            ),
        )
    }

    suspend fun remove(did: Did) = dao.delete(account, did.value)

    suspend fun clear() = dao.clear(account)

    private fun RecentSearchEntity.toView() =
        ProfileViewBasic(did = Did(did), handle = Handle(handle), displayName = displayName, avatar = avatar)

    companion object {
        /** Deletes [did]'s recent searches, as signing out does. */
        suspend fun signedOut(db: AppDatabase, did: Did) = db.recentSearches().clear(did.value)
    }
}
