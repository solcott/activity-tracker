package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.ClubPrefs
import io.github.solcott.activitytracker.appview.db.ClubPrefsHidden
import io.github.solcott.activitytracker.appview.db.ClubPrefsListed
import io.github.solcott.activitytracker.appview.db.ClubPrefsStatsHidden
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubPrefsRecord
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.upsert

// Indexing for club feeds, stats and member lists (clubs/club-feed, clubs/club-stats, clubs/club-membership): the clubs whose feeds and
// stats an athlete keeps out of, and those whose non-members may see them.

/**
 * [author]'s club feed and stats choices, from their `self` space: their hidden clubs replace the ones stored. Untrusted: only DIDs, at
 * most the max.
 */
internal fun JdbcTransaction.upsertClubPrefs(record: ClubPrefsRecord, author: Did, uri: AtUri) {
    require(uri.rkey == ClubPrefsRecord.RKEY) { "club prefs under another rkey" }
    ClubPrefs.upsert {
        it[did] = author.value
        it[updatedAt] = record.updatedAt.toEpochMilliseconds()
        it[statsHidden] = record.statsHidden == true
    }
    ClubPrefsHidden.deleteWhere { did eq author.value }
    val hidden = clubDids(record.hiddenClubs)
    ClubPrefsHidden.batchInsert(hidden.take(ClubPrefsRecord.MAX_HIDDEN_CLUBS)) { club ->
        this[ClubPrefsHidden.did] = author.value
        this[ClubPrefsHidden.clubDid] = club
    }
    ClubPrefsStatsHidden.deleteWhere { did eq author.value }
    val statsHidden = clubDids(record.statsHiddenClubs)
    ClubPrefsStatsHidden.batchInsert(statsHidden.take(ClubPrefsRecord.MAX_HIDDEN_CLUBS)) { club ->
        this[ClubPrefsStatsHidden.did] = author.value
        this[ClubPrefsStatsHidden.clubDid] = club
    }
    ClubPrefsListed.deleteWhere { did eq author.value }
    val listed = clubDids(record.listedClubs)
    ClubPrefsListed.batchInsert(listed.take(ClubPrefsRecord.MAX_HIDDEN_CLUBS)) { club ->
        this[ClubPrefsListed.did] = author.value
        this[ClubPrefsListed.clubDid] = club
    }
}

/** Untrusted: only DIDs that fit the column, once each. */
private fun clubDids(clubs: List<Did>?): List<String> =
    clubs.orEmpty().map { it.value }.filter { it.startsWith("did:") && it.length <= MAX_DID_LENGTH }.distinct()

/** [author]'s club choices gone: every club's feed and stats show them again, and no club lists them to non-members. */
internal fun JdbcTransaction.deleteClubPrefs(author: Did) {
    ClubPrefs.deleteWhere { did eq author.value }
    ClubPrefsHidden.deleteWhere { did eq author.value }
    ClubPrefsStatsHidden.deleteWhere { did eq author.value }
    ClubPrefsListed.deleteWhere { did eq author.value }
}

private const val MAX_DID_LENGTH = 255
