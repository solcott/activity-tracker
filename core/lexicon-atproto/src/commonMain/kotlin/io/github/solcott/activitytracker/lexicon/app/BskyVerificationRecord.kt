package io.github.solcott.activitytracker.lexicon.app

import io.github.solcott.activitytracker.lexicon.AtprotoNsid
import io.github.solcott.activitytracker.lexicon.Did
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * `app.bsky.graph.verification`, as the AppView reads it from a trusted outside verifier's repo: the [subject] verified with the [handle]
 * and [displayName] it had then. Clients never write it.
 */
@Serializable
data class BskyVerificationRecord(
    val subject: Did,
    val handle: String,
    val displayName: String,
    val createdAt: Instant,
    @SerialName($$"$type") val type: String = AtprotoNsid.BSKY_GRAPH_VERIFICATION,
)
