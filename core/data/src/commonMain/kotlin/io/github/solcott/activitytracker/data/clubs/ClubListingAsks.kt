package io.github.solcott.activitytracker.data.clubs

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.lexicon.Did

/**
 * Which clubs this device already asked an athlete about listing them to non-members (clubs/club-membership, asked once on joining a club
 * that shows its members). Kept in `key_value` per account and club, never in a record, so answering Not now leaves no trace.
 */
@SingleIn(AppScope::class)
@Inject
class ClubListingAsks(private val db: AppDatabase) {
    /** Whether [athlete] was already asked about [club]. */
    suspend fun asked(athlete: Did, club: Did): Boolean = db.keyValue().get(key(athlete, club)) != null

    /** Remembers that [athlete] was asked about [club], whatever they answered. */
    suspend fun markAsked(athlete: Did, club: Did) = db.keyValue().put(KeyValueEntity(key(athlete, club), ASKED))

    private fun key(athlete: Did, club: Did) = "club.listing.asked:${athlete.value}:${club.value}"

    private companion object {
        const val ASKED = "1"
    }
}
