@file:Suppress("MatchingDeclarationName") // What suggests a pool; the swim is only what it reads.

package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** A pool swim of the athlete's: its pool, and the [venue] they picked for it. */
data class PoolSwim(val centimeters: Int, val venue: String?)

/** The athlete's own pool swims this device holds, latest first (record/manual-entry); never throws. */
suspend fun FeedRepository.recentPoolSwims(): ImmutableList<PoolSwim> =
    localOwnActivitiesInRange(Instant.DISTANT_PAST, Instant.DISTANT_FUTURE)
        .sortedByDescending { it.record.startedAt }
        .filter { PoolField.isPoolSwim(ActivityType(it.record.sport, it.record.subSport)) }
        .mapNotNull { own -> own.record.poolLength?.takeIf { it > 0 }?.let { PoolSwim(it, own.record.venue?.site?.value) } }
        .toImmutableList()

/**
 * The pool a swim at [venue] starts from: the one of the latest of [swims] there, else the venue's own, else the one of the latest swim
 * anywhere. The swims there come first because a center with two pools is listed by its longest.
 */
internal fun poolSuggestion(swims: List<PoolSwim>, venue: VenueOption?): PoolSuggestion? {
    val there = venue?.let { at -> swims.firstOrNull { it.venue == at.uri } }
    val listed = venue?.poolLength
    return when {
        there != null -> PoolSuggestion(there.centimeters, PoolSource.LastSwimThere, venue.name)
        listed != null -> PoolSuggestion(listed, PoolSource.Venue, venue.name)
        else -> swims.firstOrNull()?.let { PoolSuggestion(it.centimeters, PoolSource.LastSwim) }
    }
}

/** Starts [entry]'s Pool strip from where the athlete swims, by the [venue] picked and their own swims in [feed], while it's offered. */
@Composable
@NonRestartableComposable
fun SuggestPool(entry: EntryEditor, type: ActivityType, venue: VenueOption?, feed: FeedRepository) {
    val offered = entry.offersPool(type)
    val swims by
        produceState<ImmutableList<PoolSwim>?>(null, offered) { value = if (offered) feed.recentPoolSwims() else persistentListOf() }
    SuggestPool(entry, venue, swims)
}

/** [SuggestPool] from [swims], latest first; null while they are read, which suggests nothing yet. */
@Composable
internal fun SuggestPool(entry: EntryEditor, venue: VenueOption?, swims: ImmutableList<PoolSwim>?) {
    val suggestion = remember(swims, venue) { swims?.let { poolSuggestion(it, venue) } }
    SideEffect(suggestion, entry.poolFollowed) { entry.suggestPool(suggestion) }
}
