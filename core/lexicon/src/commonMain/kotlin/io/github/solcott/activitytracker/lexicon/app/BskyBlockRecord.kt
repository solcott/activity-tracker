package io.github.solcott.activitytracker.lexicon.app

import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `app.bsky.graph.block`, as the AppView reads it from an athlete's repo. Clients never write it. */
@Serializable
data class BskyBlockRecord(
    val subject: Did,
    val createdAt: Instant,
    @SerialName($$"$type") val type: String = Nsid.BSKY_GRAPH_BLOCK,
)
