package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/**
 * What [account] did in clubs that only this device keeps (clubs/club-invites, clubs/club-membership): the clubs they asked to join, for
 * the Clubs tab's Pending rows, and how they answered invites, which they can't delete from their inbox with the participation scope, so
 * accepted ones are left out of every list and declined ones are listed apart. Each is kept oldest first and capped at its newest entries.
 */
internal class ClubMarks(private val db: AppDatabase, private val account: Did) {
    /** The DIDs of clubs asked to join, oldest first. */
    suspend fun requests(): List<String> = read(requestsKey)

    suspend fun setRequested(club: Did, requested: Boolean) {
        val now = requests() - club.value
        saveRequests(if (requested) now + club.value else now)
    }

    suspend fun saveRequests(clubs: Collection<String>) = write(requestsKey, clubs, MAX_REQUESTS)

    /** Accepted invites' URIs, left out of every list. */
    suspend fun acceptedInvites(): Set<String> = read(acceptedKey).toSet()

    suspend fun acceptInvite(uri: String) = write(acceptedKey, acceptedInvites() + uri, MAX_ANSWERS)

    /** Declined invites' URIs, listed apart. */
    suspend fun declinedInvites(): Set<String> = read(declinedKey).toSet()

    suspend fun declineInvite(uri: String) = write(declinedKey, declinedInvites() + uri, MAX_ANSWERS)

    private val requestsKey
        get() = "club_requests.${account.value}"

    private val acceptedKey
        get() = "club_invites_hidden.${account.value}"

    private val declinedKey
        get() = "club_invites_declined.${account.value}"

    private suspend fun read(key: String): List<String> = db.keyValue().get(key)?.let { AtJson.decodeOrNull(STRINGS, it) }.orEmpty()

    private suspend fun write(key: String, values: Collection<String>, max: Int) {
        db.keyValue().put(KeyValueEntity(key, AtJson.encodeToString(STRINGS, values.toList().takeLast(max))))
    }

    private companion object {
        const val MAX_REQUESTS = 200
        const val MAX_ANSWERS = 500
        val STRINGS = ListSerializer(String.serializer())
    }
}
