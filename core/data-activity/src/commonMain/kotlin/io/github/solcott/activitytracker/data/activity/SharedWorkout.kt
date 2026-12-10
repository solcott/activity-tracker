package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.ListRecords
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord
import io.github.solcott.activitytracker.lexicon.formy.FormyRecords
import kotlinx.serialization.json.JsonObject

/**
 * Another app's shared workout in the athlete's repo, not brought in yet (feed/formy-adoption): its record as listed, at [uri] and [cid].
 */
class SharedWorkout(val uri: AtUri, val cid: Cid, val record: FormyActivityRecord) {
    val rkey: String
        get() = checkNotNull(uri.rkey)
}

/**
 * The athlete's shared workouts from other apps that aren't in this app yet, newest first: their `space.for-my.activity` records another
 * app wrote ([isOurFormy] drops ours), less those whose rkey already holds an activity of theirs, in the repo or any tier space, read once
 * each. A failed listing or read throws, so Bring in all never offers what it couldn't check.
 */
internal suspend fun SessionClients.notBroughtIn(): List<SharedWorkout> {
    val taken = activityRkeys()
    val found = mutableListOf<SharedWorkout>()
    var cursor: String? = null
    do {
        val page = sharedPage(cursor)
        found += page.records.mapNotNull { foreignWorkout(it) }.filter { it.rkey !in taken }
        cursor = page.cursor.takeUnless { page.records.isEmpty() }
    } while (cursor != null)
    return found
}

/**
 * Whether the newest page of the athlete's for-my records holds another app's workout not brought in yet, for offering Bring in all without
 * reading every record; each candidate's rkey is checked in every place until one is free.
 */
internal suspend fun SessionClients.hasAnySharedToBringIn(): Boolean {
    val tiers = tierPlaces()
    return sharedPage(cursor = null)
        .records
        .mapNotNull { foreignWorkout(it) }
        .any { workout ->
            (listOf(null) + tiers).none { place -> activityIn(workout.rkey, place) != null }
        }
}

private suspend fun SessionClients.sharedPage(cursor: String?): ListRecords.Output =
    pds.query(ListRecords.method, ListRecords.Params(did.value, Nsid.FORMY_ACTIVITY, SHARED_PAGE, cursor))

private fun SessionClients.foreignWorkout(listed: ListRecords.Record): SharedWorkout? {
    val record = formyRecordOf(listed.value)?.takeUnless(this::isOurFormy)?.let(FormyRecords::sanitize) ?: return null
    return listed.uri.rkey?.let { SharedWorkout(listed.uri, listed.cid, record) }
}

/** The rkeys of the athlete's own activities, in the repo and every tier space this session can read. */
private suspend fun SessionClients.activityRkeys(): Set<String> =
    (listOf(null) + tierPlaces()).flatMapTo(mutableSetOf()) { listOwn(Nsid.FEED_ACTIVITY, it).keys }

private fun SessionClients.tierPlaces() = if (canUseSpaces) (Visibility.all - Visibility.PUBLIC).mapNotNull(::placeOf) else emptyList()

/** The athlete's activity at [rkey] in [place], or null; a tier space not made yet holds none. */
private suspend fun SessionClients.activityIn(rkey: String, place: SpaceUri?): JsonObject? =
    try {
        readOwn(Nsid.FEED_ACTIVITY, rkey, place)
    } catch (e: XrpcException) {
        if (e.error != SpaceErrors.SPACE_NOT_FOUND) throw e
        null
    }

private const val SHARED_PAGE = 100
