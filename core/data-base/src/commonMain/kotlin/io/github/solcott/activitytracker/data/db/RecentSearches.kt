package io.github.solcott.activitytracker.data.db

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * An account the signed-in athlete ([account]) opened from Search (graph/recent-searches), kept on this device only: who they are, as
 * Search showed them, and when ([searchedAt], epoch millis). At most [RecentSearchDao.MAX] per account.
 */
@Entity(tableName = "recent_searches", primaryKeys = ["account", "did"], indices = [Index("account", "searchedAt")])
data class RecentSearchEntity(
    val account: String,
    val did: String,
    val handle: String,
    val displayName: String? = null,
    val avatar: String? = null,
    val searchedAt: Long,
)

@Dao
interface RecentSearchDao {
    /** [account]'s recent searches, newest first. */
    @Query("SELECT * FROM recent_searches WHERE account = :account ORDER BY searchedAt DESC, did")
    fun observe(account: String): Flow<List<RecentSearchEntity>>

    @Upsert suspend fun put(entity: RecentSearchEntity)

    /** Drops [account]'s searches past the newest [keep]. */
    @Query(
        "DELETE FROM recent_searches WHERE account = :account AND did NOT IN " +
            "(SELECT did FROM recent_searches WHERE account = :account ORDER BY searchedAt DESC, did LIMIT :keep)",
    )
    suspend fun trim(account: String, keep: Int)

    /** Records [entity] as its account's newest search, keeping at most [MAX]. */
    @Transaction
    suspend fun record(entity: RecentSearchEntity) {
        put(entity)
        trim(entity.account, MAX)
    }

    @Query("DELETE FROM recent_searches WHERE account = :account AND did = :did") suspend fun delete(account: String, did: String)

    @Query("DELETE FROM recent_searches WHERE account = :account AND did IN (:dids)")
    suspend fun deleteAll(account: String, dids: List<String>)

    /** Every one of [account]'s recent searches: Clear, and signing out. */
    @Query("DELETE FROM recent_searches WHERE account = :account") suspend fun clear(account: String)

    companion object {
        /** How many recent searches an account keeps. */
        const val MAX: Int = 20
    }
}
