package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.ClubPrefs
import io.github.solcott.activitytracker.appview.db.ClubPrefsHidden
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubPrefsRecord
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.upsert

// Indexing for club feeds (clubs/club-feed): the clubs whose feeds an athlete keeps their activities out of.

/** [author]'s club feed choices, from their `self` space: their hidden clubs replace the ones stored. Untrusted: only DIDs, at most the max. */
internal fun JdbcTransaction.upsertClubPrefs(record: ClubPrefsRecord, author: Did, uri: AtUri) {
    require(uri.rkey == ClubPrefsRecord.RKEY) { "club prefs under another rkey" }
    ClubPrefs.upsert {
        it[did] = author.value
        it[updatedAt] = record.updatedAt.toEpochMilliseconds()
    }
    ClubPrefsHidden.deleteWhere { did eq author.value }
    val hidden =
        record.hiddenClubs.orEmpty().map { it.value }.filter { it.startsWith("did:") && it.length <= MAX_DID_LENGTH }.distinct()
    ClubPrefsHidden.batchInsert(hidden.take(ClubPrefsRecord.MAX_HIDDEN_CLUBS)) { club ->
        this[ClubPrefsHidden.did] = author.value
        this[ClubPrefsHidden.clubDid] = club
    }
}

/** [author]'s club feed choices gone: every club's feed shows their activities again. */
internal fun JdbcTransaction.deleteClubPrefs(author: Did) {
    ClubPrefs.deleteWhere { did eq author.value }
    ClubPrefsHidden.deleteWhere { did eq author.value }
}

private const val MAX_DID_LENGTH = 255
