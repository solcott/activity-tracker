package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.ClubPrefs
import io.github.solcott.activitytracker.appview.db.ClubPrefsHidden
import io.github.solcott.activitytracker.appview.db.ClubPrefsListed
import io.github.solcott.activitytracker.appview.db.ClubPrefsStatsHidden
import io.github.solcott.activitytracker.appview.db.GroupPrefs
import io.github.solcott.activitytracker.appview.db.InboxSeen
import io.github.solcott.activitytracker.appview.db.LeaderboardBrackets
import io.github.solcott.activitytracker.appview.db.SegmentPrefs
import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.GroupPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.LeaderboardBracketsRecord
import io.github.solcott.activitytracker.lexicon.app.RKEY
import io.github.solcott.activitytracker.lexicon.app.SeenRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentPrefsRecord
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select

/**
 * A singleton record in an athlete's `self` space (rkey [rkey]): one of their choices, indexed from `self` only into a table of one row per
 * athlete in [did], with any [childRows] beside it. Everything that wires one up (the indexer's dispatch, [SPACE_RKEYS]' listing, the
 * collections `self` is synced for, and what goes with an account) reads it from [SELF_PREFS], so a new one is one entry there.
 */
internal class SelfPref(
    val collection: String,
    val rkey: String,
    val did: Column<String>,
    /** Tables of the athlete's rows besides [did]'s, by their own account column. */
    val childRows: List<AccountRows> = emptyList(),
    /** Indexes a put; it refuses (`require`) a record at another rkey, which the indexer drops. */
    val upsert: JdbcTransaction.(json: JsonObject, author: Did, uri: AtUri, jobs: SegmentJobs, now: Long) -> Unit,
    /** The record gone: what no record means. */
    val delete: JdbcTransaction.(author: Did) -> Unit,
) {
    /** The tables [Indexer.ACCOUNT_ROWS] deletes with the account. */
    val accountRows: List<AccountRows>
        get() = listOf(AccountRows(did.table, did)) + childRows
}

/**
 * The segment matching setting, the grouping choice, the leaderboard brackets, the club choices (feeds and stats) and how far the Inbox is
 * read.
 */
internal val SELF_PREFS: List<SelfPref> =
    listOf(
        SelfPref(
            Nsid.ACTOR_SEGMENT_PREFS,
            SegmentPrefsRecord.RKEY,
            SegmentPrefs.did,
            upsert = { json, author, uri, jobs, now ->
                val record = AtJson.decodeFromJsonElement(SegmentPrefsRecord.serializer(), json)
                val wasMatching =
                    SegmentPrefs.select(SegmentPrefs.matching)
                        .where { SegmentPrefs.did eq author.value }
                        .firstOrNull()
                        ?.get(SegmentPrefs.matching) == true
                upsertSegmentPrefs(record, author, uri)
                // Tracks and picks stored while matching was off are matched once it's turned on; a rewrite leaving it on queues nothing.
                if (record.matching && !wasMatching) {
                    trackUrisOf(author).forEach { jobs.enqueueTrack(it, now) }
                    enqueueSitePicksOf(author, jobs, now)
                }
            },
            delete = { deleteSegmentPrefs(it) },
        ),
        SelfPref(
            Nsid.ACTOR_GROUP_PREFS,
            GroupPrefsRecord.RKEY,
            GroupPrefs.did,
            upsert = { json, author, uri, jobs, now ->
                upsertGroupPrefs(AtJson.decodeFromJsonElement(GroupPrefsRecord.serializer(), json), author, uri, jobs, now)
            },
            delete = { deleteGroupPrefs(it) },
        ),
        SelfPref(
            Nsid.ACTOR_LEADERBOARD_BRACKETS,
            LeaderboardBracketsRecord.RKEY,
            LeaderboardBrackets.did,
            upsert = { json, author, uri, _, _ ->
                upsertLeaderboardBrackets(AtJson.decodeFromJsonElement(LeaderboardBracketsRecord.serializer(), json), author, uri)
            },
            delete = { author -> LeaderboardBrackets.deleteWhere { did eq author.value } },
        ),
        SelfPref(
            Nsid.ACTOR_CLUB_PREFS,
            ClubPrefsRecord.RKEY,
            ClubPrefs.did,
            childRows =
                listOf(
                    AccountRows(ClubPrefsHidden, ClubPrefsHidden.did),
                    AccountRows(ClubPrefsStatsHidden, ClubPrefsStatsHidden.did),
                    AccountRows(ClubPrefsListed, ClubPrefsListed.did),
                ),
            upsert = { json, author, uri, _, _ ->
                upsertClubPrefs(AtJson.decodeFromJsonElement(ClubPrefsRecord.serializer(), json), author, uri)
            },
            delete = { deleteClubPrefs(it) },
        ),
        SelfPref(
            Nsid.NOTIFICATION_SEEN,
            SeenRecord.RKEY,
            InboxSeen.did,
            upsert = { json, author, uri, _, _ ->
                upsertInboxSeen(AtJson.decodeFromJsonElement(SeenRecord.serializer(), json), author, uri)
            },
            delete = { author -> InboxSeen.deleteWhere { did eq author.value } },
        ),
    )

private val BY_COLLECTION = SELF_PREFS.associateBy { it.collection }

/** The [SelfPref] for [collection]; null for any other collection. */
internal fun selfPrefOf(collection: String): SelfPref? = BY_COLLECTION[collection]
