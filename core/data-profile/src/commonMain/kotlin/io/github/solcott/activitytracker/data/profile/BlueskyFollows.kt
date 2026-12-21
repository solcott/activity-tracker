package io.github.solcott.activitytracker.data.profile

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtprotoNsid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.BskyFollowRecord
import io.github.solcott.activitytracker.lexicon.app.GetBlueskyMatches
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.atproto.ListRecords
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.pageOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement

/**
 * People the signed-in athlete follows on Bluesky who use this app (graph/bluesky-suggestions). Lists their own `app.bsky.graph.follow`
 * records from their PDS, newest first and at most [MAX_FOLLOWS], read lazily as pages are asked for and kept in memory for the session
 * alone, and asks the AppView which of them use the app, [BATCH] at a time. The AppView's answers aren't kept, so a follow or block made
 * since shows on the next load.
 */
@SingleIn(SessionScope::class)
@Inject
class BlueskyFollows(private val clients: SessionClients) {
    private val lock = Mutex()
    private val dids = mutableListOf<Did>()
    private val seen = mutableSetOf<Did>()
    private var listCursor: String? = null
    private var listed = false
    private var records = 0

    /**
     * A page of suggestions for a paged list: the cursor is how far into the follows the last page asked. Asks batch after batch until one
     * answers with someone or the follows run out, so a page is never empty while more remain.
     */
    suspend fun suggestionsPage(cursor: String?): Outcome<Page<ProfileViewBasic, Unit>> = outcomeOf {
        var offset = cursor?.toIntOrNull() ?: 0
        var batch = batchFrom(offset)
        var profiles = emptyList<ProfileViewBasic>()
        while (batch.isNotEmpty() && profiles.isEmpty()) {
            offset += batch.size
            profiles = clients.appView.query(GetBlueskyMatches.method, GetBlueskyMatches.Params(actors = batch)).profiles
            batch = batchFrom(offset)
        }
        pageOf(profiles, offset.toString().takeIf { batch.isNotEmpty() })
    }

    /** Up to [BATCH] follows from [offset], reading more of the athlete's follow records when needed. */
    private suspend fun batchFrom(offset: Int): List<Did> = lock.withLock {
        while (dids.size < offset + BATCH && !listed) readMore()
        dids.drop(offset).take(BATCH)
    }

    private fun subjectOf(value: JsonElement): Did? =
        try {
            AtJson.decodeFromJsonElement(BskyFollowRecord.serializer(), value).subject
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private suspend fun readMore() {
        val page =
            clients.pds.query(
                ListRecords.method,
                ListRecords.Params(clients.did.value, AtprotoNsid.BSKY_GRAPH_FOLLOW, limit = PAGE, cursor = listCursor),
            )
        for (record in page.records) {
            val subject = subjectOf(record.value)
            if (subject != null && subject != clients.did && seen.add(subject)) dids += subject
        }
        records += page.records.size
        listCursor = page.cursor
        listed = page.cursor == null || page.records.isEmpty() || records >= MAX_FOLLOWS
    }

    companion object {
        /** The most follow records read: 20 pages of [PAGE]. */
        const val MAX_FOLLOWS = 2_000

        /** How many follows each AppView call asks about. */
        const val BATCH = GetBlueskyMatches.MAX_ACTORS

        private const val PAGE = 100
    }
}
