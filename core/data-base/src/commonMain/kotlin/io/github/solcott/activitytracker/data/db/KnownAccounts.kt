package io.github.solcott.activitytracker.data.db

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * An account that signed in on this device (auth/handle-typeahead), offered first under sign-in's handle field: its handle, and its name
 * and avatar once its own profile was read. Kept on this device only, never sent anywhere; [lastSignedInAt] in epoch millis. At most
 * [KnownAccountDao.MAX].
 */
@Entity(tableName = "known_account", indices = [Index("lastSignedInAt")])
data class KnownAccountEntity(
    @PrimaryKey val did: String,
    val handle: String,
    val displayName: String? = null,
    val avatarUrl: String? = null,
    val lastSignedInAt: Long,
)

@Dao
interface KnownAccountDao {
    /** Every remembered account, most recently signed in first. */
    @Query("SELECT * FROM known_account ORDER BY lastSignedInAt DESC, did") fun observe(): Flow<List<KnownAccountEntity>>

    @Query("SELECT * FROM known_account WHERE did = :did") suspend fun get(did: String): KnownAccountEntity?

    @Upsert suspend fun put(entity: KnownAccountEntity)

    /** Drops every account past the newest [keep]. */
    @Query("DELETE FROM known_account WHERE did NOT IN (SELECT did FROM known_account ORDER BY lastSignedInAt DESC, did LIMIT :keep)")
    suspend fun trim(keep: Int)

    /** Records a sign-in as [entity], keeping at most [MAX]. */
    @Transaction
    suspend fun signedIn(entity: KnownAccountEntity) {
        put(entity)
        trim(MAX)
    }

    /** Updates [did]'s name and avatar as its own profile shows them, leaving an account not remembered alone. */
    @Query("UPDATE known_account SET handle = :handle, displayName = :displayName, avatarUrl = :avatarUrl WHERE did = :did")
    suspend fun refresh(did: String, handle: String, displayName: String?, avatarUrl: String?)

    @Query("DELETE FROM known_account WHERE did = :did") suspend fun delete(did: String)

    companion object {
        /** How many accounts a device remembers. */
        const val MAX: Int = 10
    }
}
