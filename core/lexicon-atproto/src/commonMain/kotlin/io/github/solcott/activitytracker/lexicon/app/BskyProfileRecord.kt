package io.github.solcott.activitytracker.lexicon.app

import io.github.solcott.activitytracker.lexicon.AtprotoNsid
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * `app.bsky.actor.profile`, as a client reads the signed-in athlete's own to start their profile from it (profile/onboarding). Only the
 * fields onboarding shows are read; clients never write it.
 */
@Serializable
data class BskyProfileRecord(
    val displayName: String? = null,
    val description: String? = null,
    val avatar: BlobRef? = null,
    @SerialName($$"$type") val type: String = AtprotoNsid.BSKY_ACTOR_PROFILE,
) {
    companion object {
        /** The one profile record's rkey (`literal:self`). */
        const val RKEY = "self"
    }
}
