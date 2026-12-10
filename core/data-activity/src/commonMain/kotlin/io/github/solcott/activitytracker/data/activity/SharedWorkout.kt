package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.ListRecords
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord
import io.github.solcott.activitytracker.lexicon.formy.FormyRecords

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
 * Whether any of the athlete's for-my records is another app's workout not brought in yet, for offering Bring in all. Pages on past our own
 * records (with sharing on, the newest pages may hold only ours) for at most [MAX_SHARED_PAGES]; the first page with another app's
 * candidates on it lists the athlete's activity rkeys once, and each candidate after that is checked against them.
 */
internal suspend fun SessionClients.hasAnySharedToBringIn(): Boolean {
    var taken: Set<String>? = null
    var cursor: String? = null
    var pages = 0
    do {
        val page = sharedPage(cursor)
        val candidates = page.records.mapNotNull { foreignWorkout(it) }
        if (candidates.isNotEmpty()) {
            val rkeys = taken ?: activityRkeys().also { taken = it }
            if (candidates.any { it.rkey !in rkeys }) return true
        }
        cursor = page.cursor.takeUnless { page.records.isEmpty() }
        pages++
    } while (cursor != null && pages < MAX_SHARED_PAGES)
    return false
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

private const val SHARED_PAGE = 100

/** How many pages [hasAnySharedToBringIn] reads before giving up: 2,000 records. */
private const val MAX_SHARED_PAGES = 20
