package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.atproto.space.SpaceRead
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import kotlinx.serialization.KSerializer

// The athlete's one-record settings in their `self` space (activity and gear defaults, privacy zones, segment, grouping and leaderboard
// choices), which only they and the AppView read. Each repository decides what a missing, refused or unreadable record means.

/**
 * The athlete's [collection]/[rkey] in their `self` space, decoded with [serializer]: found with null when it doesn't decode, since any
 * client can write it. Throws when the PDS can't be reached.
 */
internal suspend fun <T> SessionClients.readSelfRecord(collection: String, rkey: String, serializer: KSerializer<T>): SpaceRead<T?> =
    when (val read = spaces.getRecord(tiers.uri(AthleteSpace.SELF), did, collection, rkey)) {
        is SpaceRead.Found -> SpaceRead.Found(AtJson.decodeOrNull(serializer, read.value.value))
        SpaceRead.NotFound -> SpaceRead.NotFound
        SpaceRead.NoAccess -> SpaceRead.NoAccess
    }

/** Writes [record] as the athlete's [collection]/[rkey] in their `self` space, creating the space if need be. */
internal suspend fun <T> SessionClients.writeSelfRecord(collection: String, rkey: String, serializer: KSerializer<T>, record: T) {
    spaces.putRecord(tiers.ensure(AthleteSpace.SELF), collection, rkey, AtJson.encodeToJsonElement(serializer, record))
}

/**
 * A one-record setting as the session reads it now ([readSelfRecord]): [found] of the record (null when it doesn't decode), or [notFound]
 * with none; null when it can't be read now: a session that [canUse] says may not, a refusal or a failure. The settings that read their
 * record once per session ask again after such a null.
 */
internal suspend fun <T, V : Any> SessionClients.readSelfSetting(
    canUse: Boolean,
    collection: String,
    rkey: String,
    serializer: KSerializer<T>,
    notFound: V,
    found: (T?) -> V,
): V? {
    if (!canUse) return null
    return when (val read = runSuspendCatching { readSelfRecord(collection, rkey, serializer) }.getOrNull()) {
        is SpaceRead.Found -> found(read.value)
        SpaceRead.NotFound -> notFound
        SpaceRead.NoAccess,
        null -> null
    }
}
