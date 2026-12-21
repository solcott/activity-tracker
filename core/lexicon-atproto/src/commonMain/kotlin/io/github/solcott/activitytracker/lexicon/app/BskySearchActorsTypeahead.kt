package io.github.solcott.activitytracker.lexicon.app

import io.github.solcott.activitytracker.lexicon.AtprotoNsid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import kotlinx.serialization.Serializable

/**
 * `app.bsky.actor.searchActorsTypeahead`: Bluesky's public, unauthenticated prefix search, which sign-in calls on Bluesky's public AppView
 * only after the person chose to search all Bluesky accounts (auth/handle-typeahead). Only what a suggestion shows is read.
 */
object BskySearchActorsTypeahead {
    const val NSID = AtprotoNsid.BSKY_SEARCH_ACTORS_TYPEAHEAD

    @Serializable
    data class Params(
        /** The prefix typed so far: optional in Bluesky's lexicon only for its deprecated `term`, and always sent here. */
        val q: String? = null,
        val limit: Int? = null,
    )

    @Serializable data class Output(val actors: List<BskyActorSuggestion>)

    val method = XrpcQuery(NSID, Params.serializer(), Output.serializer())
}

/** The fields sign-in reads of Bluesky's `app.bsky.actor.defs#profileViewBasic`, which isn't vendored. */
@Serializable
data class BskyActorSuggestion(
    val did: Did,
    val handle: Handle,
    val displayName: String? = null,
    val avatar: String? = null,
)
