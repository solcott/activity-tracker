package io.github.solcott.activitytracker.data.profile

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.activity.readOwnRepoRecord
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.ownBlobUrl
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtprotoNsid
import io.github.solcott.activitytracker.lexicon.app.BskyProfileRecord
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef

/**
 * Reads the signed-in athlete's own Bluesky profile from their repo (profile/onboarding), to start their app profile from it. Read-only: no
 * client writes an `app.bsky.*` record.
 */
@SingleIn(SessionScope::class)
@Inject
class BlueskyProfileReader(private val clients: SessionClients) {
    /** Their `app.bsky.actor.profile`, or null when they have none. Throws when the PDS can't be read. */
    suspend fun ownProfile(): BskyProfileRecord? =
        clients.readOwnRepoRecord(AtprotoNsid.BSKY_ACTOR_PROFILE, BskyProfileRecord.RKEY)?.let {
            AtJson.decodeFromJsonElement(BskyProfileRecord.serializer(), it.value)
        }

    /** What onboarding starts the app profile from: the Bluesky profile's fields, and its avatar's URL to show. Null without one. */
    suspend fun prefill(): BlueskyPrefill? =
        ownProfile()?.let { record ->
            BlueskyPrefill(
                displayName = record.displayName.orEmpty(),
                description = record.description.orEmpty(),
                avatar = record.avatar,
                avatarUrl = record.avatar?.let { ownBlobUrl(clients.pdsUrl, clients.did, it.ref.link) },
            )
        }
}

/** The athlete's Bluesky profile as onboarding starts from it: blank text for a field it leaves empty. */
data class BlueskyPrefill(val displayName: String, val description: String, val avatar: BlobRef?, val avatarUrl: String?)
