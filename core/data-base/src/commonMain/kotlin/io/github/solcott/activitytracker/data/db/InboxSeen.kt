package io.github.solcott.activitytracker.data.db

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert

/**
 * How far the signed-in athlete ([account]) has read their Inbox on this device ([seenAt], epoch millis), as the AppView dated the newest
 * item shown (graph/inbox-updates). [recordedAt] is the time their `notification.seen` record is known to hold, null while it's known to
 * hold none, so a session that may write the record knows whether this device is ahead of it.
 */
@Entity(tableName = "inbox_seen")
data class InboxSeenEntity(@PrimaryKey val account: String, val seenAt: Long, val recordedAt: Long? = null) {
    /** Whether this device has read further than the record says. */
    val isAhead: Boolean
        get() = recordedAt == null || recordedAt < seenAt
}

@Dao
interface InboxSeenDao {
    @Query("SELECT * FROM inbox_seen WHERE account = :account") suspend fun get(account: String): InboxSeenEntity?

    @Upsert suspend fun put(entity: InboxSeenEntity)

    /** Moves [account]'s time to [at], which it never moves back from. */
    @Transaction
    suspend fun advance(account: String, at: Long) {
        val held = get(account)
        if (held == null) put(InboxSeenEntity(account, at)) else if (held.seenAt < at) put(held.copy(seenAt = at))
    }

    /** The record holds [at] now. */
    @Query("UPDATE inbox_seen SET recordedAt = :at WHERE account = :account") suspend fun recorded(account: String, at: Long)

    @Query("DELETE FROM inbox_seen WHERE account = :account") suspend fun clear(account: String)
}
