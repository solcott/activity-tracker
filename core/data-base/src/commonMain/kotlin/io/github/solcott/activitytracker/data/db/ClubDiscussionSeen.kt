package io.github.solcott.activitytracker.data.db

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * When the signed-in athlete ([account]) last opened [club]'s Discussions on this device ([lastOpened], epoch millis), for the unread count
 * (clubs/club-discussions "Unread threads are marked on this device"). Kept on this device only and never sent anywhere.
 */
@Entity(tableName = "club_discussion_seen", primaryKeys = ["account", "club"])
data class ClubDiscussionSeenEntity(val account: String, val club: String, val lastOpened: Long)

@Dao
interface ClubDiscussionSeenDao {
    /** When [account] last opened [club]'s Discussions, or null when they never have on this device. */
    @Query("SELECT lastOpened FROM club_discussion_seen WHERE account = :account AND club = :club")
    fun observe(account: String, club: String): Flow<Long?>

    @Query("SELECT lastOpened FROM club_discussion_seen WHERE account = :account AND club = :club")
    suspend fun get(account: String, club: String): Long?

    @Upsert suspend fun put(entity: ClubDiscussionSeenEntity)

    /** Every one of [account]'s rows: signing out. */
    @Query("DELETE FROM club_discussion_seen WHERE account = :account") suspend fun clear(account: String)
}
