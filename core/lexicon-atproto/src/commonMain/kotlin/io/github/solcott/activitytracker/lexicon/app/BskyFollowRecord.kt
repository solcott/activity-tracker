package io.github.solcott.activitytracker.lexicon.app

import io.github.solcott.activitytracker.lexicon.AtprotoNsid
import io.github.solcott.activitytracker.lexicon.Did
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * `app.bsky.graph.follow`, as a client lists the signed-in athlete's own to suggest the accounts they follow on Bluesky who use the app
 * (graph/bluesky-suggestions). Read only, kept in memory for the session; clients never write it.
 */
@Serializable
data class BskyFollowRecord(
    val subject: Did,
    val createdAt: Instant,
    @SerialName($$"$type") val type: String = AtprotoNsid.BSKY_GRAPH_FOLLOW,
)
