package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.ClubPrefs
import io.github.solcott.activitytracker.appview.db.ClubPrefsHidden
import io.github.solcott.activitytracker.appview.db.ClubPrefsListed
import io.github.solcott.activitytracker.appview.db.ClubPrefsStatsHidden
import io.github.solcott.activitytracker.appview.db.isDidFor
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.RKEY
import org.jetbrains.exposed.v1.core.Column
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
    replaceClubList(ClubPrefsHidden.did, ClubPrefsHidden.clubDid, author, record.hiddenClubs)
    replaceClubList(ClubPrefsStatsHidden.did, ClubPrefsStatsHidden.clubDid, author, record.statsHiddenClubs)
    replaceClubList(ClubPrefsListed.did, ClubPrefsListed.clubDid, author, record.listedClubs)
}

/** [author]'s list of [clubs] in the table of [did] and [clubDid], replacing the one stored: only DIDs, at most the max. */
private fun JdbcTransaction.replaceClubList(did: Column<String>, clubDid: Column<String>, author: Did, clubs: List<Did>?) {
    val table = did.table
    table.deleteWhere { did eq author.value }
    table.batchInsert(clubDids(clubs).take(ClubPrefsRecord.MAX_HIDDEN_CLUBS)) { club ->
        this[did] = author.value
        this[clubDid] = club
    }
}

/** Untrusted: only DIDs that fit the column, once each. */
private fun clubDids(clubs: List<Did>?): List<String> =
    clubs.orEmpty().map { it.value }.filter { it.isDidFor(ClubPrefsHidden.clubDid) }.distinct()

/** [author]'s club choices gone: every club's feed and stats show them again, and no club lists them to non-members. */
internal fun JdbcTransaction.deleteClubPrefs(author: Did) {
    ClubPrefs.deleteWhere { did eq author.value }
    ClubPrefsHidden.deleteWhere { did eq author.value }
    ClubPrefsStatsHidden.deleteWhere { did eq author.value }
    ClubPrefsListed.deleteWhere { did eq author.value }
}
