package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.atproto.space.SpaceRead
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import io.github.solcott.activitytracker.lexicon.keepingUnknown
import kotlinx.serialization.KSerializer

// The athlete's one-record settings in their `self` space (activity and gear defaults, privacy zones, segment, grouping and leaderboard
// choices), which only they and the AppView read. Each repository decides what a missing, refused or unreadable record means.

/**
 * The athlete's [collection]/[rkey] in their `self` space, decoded with [serializer]: found with null when it doesn't decode, since any
 * client can write it. Throws when the PDS can't be reached.
 */
suspend fun <T> SessionClients.readSelfRecord(collection: String, rkey: String, serializer: KSerializer<T>): SpaceRead<T?> =
    when (val read = spaces.getRecord(selfSpace, did, collection, rkey)) {
        is SpaceRead.Found -> SpaceRead.Found(AtJson.decodeOrNull(serializer, read.value.value))
        SpaceRead.NotFound -> SpaceRead.NotFound
        SpaceRead.NoAccess -> SpaceRead.NoAccess
    }

/**
 * Writes [record] as the athlete's [collection]/[rkey] in their `self` space, creating the space if need be. The fields the stored record
 * holds that this version doesn't know stay (data/outbox); a failed read of it loses only those, never the save.
 */
suspend fun <T> SessionClients.writeSelfRecord(collection: String, rkey: String, serializer: KSerializer<T>, record: T) {
    val space = tiers.ensure(AthleteSpace.SELF)
    val stored = runSuspendCatching { (spaces.getRecord(space, did, collection, rkey) as? SpaceRead.Found)?.value?.value }.getOrNull()
    spaces.putRecord(space, collection, rkey, AtJson.encodeToJsonElement(serializer, AtJson.keepingUnknown(serializer, record, stored)))
}

/**
 * A one-record setting as the session reads it now ([readSelfRecord]): [found] of the record (null when it doesn't decode), or [notFound]
 * with none; null when it can't be read now: a refusal or a failure. Callers check first that the session may read it at all. The settings
 * that read their record once per session ask again after such a null.
 */
suspend fun <T, V : Any> SessionClients.readSelfSetting(
    collection: String,
    rkey: String,
    serializer: KSerializer<T>,
    notFound: V,
    found: (T?) -> V,
): V? = settingOf(notFound, found) { readSelfRecord(collection, rkey, serializer) }

/**
 * What [read] gives as a one-record setting ([readSelfSetting]): [found] of the record, [notFound] with none, and null when it can't be
 * read now (refused, or [read] fails).
 */
internal suspend fun <T, V : Any> settingOf(notFound: V, found: (T?) -> V, read: suspend () -> SpaceRead<T?>): V? =
    when (val result = runSuspendCatching { read() }.getOrNull()) {
        is SpaceRead.Found -> found(result.value)
        SpaceRead.NotFound -> notFound
        SpaceRead.NoAccess,
        null -> null
    }
