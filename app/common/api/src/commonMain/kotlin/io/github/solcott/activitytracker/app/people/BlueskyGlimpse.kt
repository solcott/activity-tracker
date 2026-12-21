package io.github.solcott.activitytracker.app.people

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * A few of the people the athlete follows on Bluesky who use this app (graph/bluesky-suggestions), as the empty feed and Search show them:
 * each a person row with its follow button, then See all and Dismiss. Shows nothing until they've loaded, after a failure, when there's no
 * one, and once dismissed on this device. Filled, with its sink, by the shared Bluesky glimpse producer.
 */
@Immutable
data class BlueskyGlimpse(
    val accounts: ImmutableList<ProfileViewBasic> = persistentListOf(),
    /** Each row's follow action. */
    val follows: RowFollows = RowFollows(),
    val eventSink: (BlueskyGlimpseEvent) -> Unit = {},
) {
    /** Whether the section shows: while it holds anyone. */
    val shows: Boolean
        get() = accounts.isNotEmpty()

    companion object {
        /** How many the empty feed shows. */
        const val IN_FEED = 3

        /** How many Search shows before typing. */
        const val IN_SEARCH = 5
    }
}

sealed interface BlueskyGlimpseEvent {
    /** A row: the athlete's profile. */
    data class Open(val did: Did) : BlueskyGlimpseEvent

    /** See all: the full list of suggestions. */
    data object SeeAll : BlueskyGlimpseEvent

    /** Hides the suggestions on the feed and in Search on this device. */
    data object Dismiss : BlueskyGlimpseEvent
}
