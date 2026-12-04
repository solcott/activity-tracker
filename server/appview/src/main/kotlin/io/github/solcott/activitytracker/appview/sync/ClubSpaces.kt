package io.github.solcott.activitytracker.appview.sync

import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.SpaceSync
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.ClubSpaceTypes
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.clubRkeys
import io.github.solcott.activitytracker.appview.index.clubThreadRkeys
import io.github.solcott.activitytracker.appview.index.confirmationRev
import io.github.solcott.activitytracker.appview.index.deleteClubRecord
import io.github.solcott.activitytracker.appview.index.deleteClubThreads
import io.github.solcott.activitytracker.appview.index.discussionWriterRev
import io.github.solcott.activitytracker.appview.index.dropClubSpace
import io.github.solcott.activitytracker.appview.index.setConfirmation
import io.github.solcott.activitytracker.appview.index.setDiscussionWriterRev
import io.github.solcott.activitytracker.appview.index.updateClubAccess
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.appview.index.upsertClubThread
import io.github.solcott.activitytracker.appview.index.writerRkeys
import io.github.solcott.activitytracker.atproto.space.SpaceMember
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.atproto.Space
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUpdate
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlin.time.Clock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.slf4j.LoggerFactory

/**
 * Clubs' meta, members and club spaces (clubs/club-records), read with the AppView's `app` role. The club writes everything but its
 * members' confirmations, so its own repo syncs as an athlete's does ([SpaceSyncer]); after each sync of its members space, [synced] reads
 * the space's writer set from the club's host (`listWriters`, from the stored cursor) and, for each member whose repo moved, their
 * `org.atgrp.confirmation` with a verified MAC. A missing one leaves them unconfirmed. Its discussion space's members write threads,
 * comments and likes into their own copies, so after each sync of it [synced] reads each writer repo that moved (clubs/club-discussions).
 */
@Suppress("TooManyFunctions") // Each space type's reads after a sync: members' confirmations and discussion writers' copies.
class ClubSpaces(
    private val db: Database,
    private val member: SpaceMember,
    /** Comments and likes in discussion spaces go to the shared tables through it. */
    private val indexer: Indexer,
    private val clock: Clock = Clock.System,
) : SpaceIndex {
    private val log = LoggerFactory.getLogger(ClubSpaces::class.java)

    override fun collections(space: SpaceUri) = ClubSpaceTypes.collections(space)

    override fun rkeys(tx: JdbcTransaction, space: SpaceUri, collection: String) = tx.clubRkeys(space, collection)

    override suspend fun write(space: SpaceUri, collection: String, rkey: String, cid: String, record: JsonObject) {
        if (collection !in collections(space)) return
        try {
            db.tx {
                // As the Indexer does: nothing is indexed once the space stops being synced.
                if (SpaceSync.selectAll().where { SpaceSync.space eq space.value }.forUpdate().empty()) return@tx
                upsertClubRecord(space, collection, rkey, record, clock.now().toEpochMilliseconds())
            }
        } catch (e: SerializationException) {
            log.debug("Skipping undecodable {} {}/{}: {}", space, collection, rkey, e.message)
        } catch (e: IllegalArgumentException) {
            log.debug("Skipping invalid {} {}/{}: {}", space, collection, rkey, e.message)
        }
    }

    override suspend fun delete(space: SpaceUri, collection: String, rkey: String) {
        if (collection !in collections(space)) return
        db.tx { deleteClubRecord(space, collection, rkey, clock.now().toEpochMilliseconds()) }
    }

    override suspend fun drop(space: SpaceUri) = db.tx {
        val now = clock.now().toEpochMilliseconds()
        dropClubSpace(space, now)
        updateClubAccess(space.authority, space, synced = false, now = now)
    }

    override suspend fun synced(space: SpaceUri) {
        if (space.type == Nsid.ATGRP_MEMBERS) syncWriters(space)
        if (ClubSpaceTypes.isDiscussion(space)) syncDiscussionWriters(space)
        db.tx { updateClubAccess(space.authority, space, synced = true, now = clock.now().toEpochMilliseconds()) }
    }

    /**
     * Reads the writer set's changes since the stored cursor, a page at a time, recording each page's confirmations and then its cursor.
     */
    private suspend fun syncWriters(space: SpaceUri) {
        val club = space.authority
        var cursor = db.tx { Clubs.select(Clubs.writersCursor).where { Clubs.did eq club.value }.singleOrNull()?.get(Clubs.writersCursor) }
        do {
            val page =
                member.call(space, club) { it.query(Space.ListWriters.method, Space.ListWriters.Params(space, WRITERS_PAGE, cursor)) }
            for (change in page.repos) {
                when (change) {
                    is SpaceUpdate.RepoWrite -> if (change.repo != club) readConfirmation(space, change.repo, change.repoRev)
                    is SpaceUpdate.RepoRemoved ->
                        db.tx { setConfirmation(club, change.repo, null, present = false, now = clock.now().toEpochMilliseconds()) }
                    else -> Unit
                }
            }
            val next = page.cursor?.takeIf { page.repos.isNotEmpty() }
            if (next != null) db.tx { Clubs.update({ Clubs.did eq club.value }) { it[writersCursor] = next } }
            cursor = next
        } while (next != null)
    }

    /**
     * A discussion space's writer set since the stored cursor (clubs/club-discussions): each writer repo that moved is read again in full
     * ([readWriter]); one removed from the set keeps what was last read of it ([forgetWriter]). The club's own copy (its pins) syncs as the
     * authority's.
     */
    private suspend fun syncDiscussionWriters(space: SpaceUri) {
        val club = space.authority
        var cursor = db.tx {
            Clubs.select(Clubs.discussionWritersCursor).where { Clubs.did eq club.value }.singleOrNull()?.get(Clubs.discussionWritersCursor)
        }
        do {
            val page =
                member.call(space, club) { it.query(Space.ListWriters.method, Space.ListWriters.Params(space, WRITERS_PAGE, cursor)) }
            for (change in page.repos) {
                when (change) {
                    is SpaceUpdate.RepoWrite ->
                        if (change.repo != club && db.tx { discussionWriterRev(club, change.repo) } != change.repoRev) {
                            readWriter(space, change.repo, change.repoRev)
                        }
                    is SpaceUpdate.RepoRemoved -> if (change.repo != club) forgetWriter(space, change.repo)
                    else -> Unit
                }
            }
            val next = page.cursor?.takeIf { page.repos.isNotEmpty() }
            if (next != null) db.tx { Clubs.update({ Clubs.did eq club.value }) { it[discussionWritersCursor] = next } }
            cursor = next
        } while (next != null)
    }

    /**
     * Every record of [writer]'s copy of [space] as it stands, tied to the copy's verified head commit by its set hash as a backfill is
     * ([SpaceSyncer]): only once the listing folds to the head's `data` are its threads, comments and likes indexed, those it no longer
     * lists dropped, and [rev] recorded. A head that moves mid-listing is read again, up to [WRITER_ATTEMPTS] times; then the sync fails
     * and backs off, dropping nothing.
     */
    private suspend fun readWriter(space: SpaceUri, writer: Did, rev: String) {
        repeat(WRITER_ATTEMPTS) { _ ->
            val head = writerHead(space, writer)
            val hash = LtHash()
            val listed = mutableListOf<Space.ListRecords.Record>()
            var cursor: String? = null
            do {
                val page =
                    member.call(space, writer) { pds ->
                        try {
                            pds.query(
                                Space.ListRecords.method,
                                Space.ListRecords.Params(space, writer, limit = RECORDS_PAGE, cursor = cursor),
                            )
                        } catch (e: XrpcException) {
                            if (e.error != SpaceSyncer.REPO_NOT_FOUND) throw e
                            Space.ListRecords.Output(emptyList())
                        }
                    }
                page.records.forEach { hash.add(LtHash.element(it.collection, it.rkey, it.cid.value)) }
                listed += page.records
                cursor = page.cursor?.takeIf { page.records.isNotEmpty() }
            } while (cursor != null)
            if (hash.digest().contentEquals(head?.data?.decode() ?: LtHash().digest())) {
                applyWriter(space, writer, listed.filter { it.collection in ClubSpaceTypes.WRITER_COLLECTIONS })
                db.tx { setDiscussionWriterRev(space.authority, writer, rev) }
                return
            }
            log.info("{}'s copy of {} moved while it was read; reading it again", writer, space)
        }
        throw SetHashMismatchException("$writer's records in $space don't match its commit")
    }

    /** Indexes [records], [writer]'s threads, comments and likes in [space], and drops those of theirs indexed there it no longer holds. */
    private suspend fun applyWriter(space: SpaceUri, writer: Did, records: List<Space.ListRecords.Record>) {
        val now = clock.now().toEpochMilliseconds()
        for (record in records) {
            val value = record.value ?: continue
            if (record.collection == Nsid.CLUB_THREAD) {
                writeThread(space, writer, record.rkey, record.cid.value, value, now)
            } else {
                indexer.discussionWrite(space, writer, record.collection, record.rkey, record.cid.value, value)
            }
        }
        val kept = records.groupBy({ it.collection }) { it.rkey }.mapValues { it.value.toSet() }
        val threads = db.tx { clubThreadRkeys(space, writer) } - kept[Nsid.CLUB_THREAD].orEmpty()
        if (threads.isNotEmpty()) db.tx { deleteClubThreads(threads.map { AtUri.of(writer, Nsid.CLUB_THREAD, it).value }) }
        for (collection in listOf(Nsid.FEED_COMMENT, Nsid.FEED_LIKE)) {
            (db.tx { writerRkeys(space, writer, collection) } - kept[collection].orEmpty()).forEach {
                indexer.discussionDelete(space, writer, collection, it)
            }
        }
    }

    @Suppress("LongParameterList") // The record with where it came from.
    private suspend fun writeThread(space: SpaceUri, writer: Did, rkey: String, cid: String, record: JsonObject, now: Long) {
        try {
            db.tx {
                if (SpaceSync.selectAll().where { SpaceSync.space eq space.value }.forUpdate().empty()) return@tx
                upsertClubThread(space, writer, rkey, cid, record, now)
            }
        } catch (e: SerializationException) {
            log.debug("Skipping undecodable thread {} of {} in {}: {}", rkey, writer, space, e.message)
        } catch (e: IllegalArgumentException) {
            log.debug("Skipping invalid thread {} of {} in {}: {}", rkey, writer, space, e.message)
        }
    }

    /**
     * [writer] left [space]'s writer set (they left the club, or lost a writing role): the host stops syncing their copy, but what was
     * indexed from it stays as last read, so their threads and comments outlive their membership (clubs/club-discussions). Only their
     * revision is forgotten, so a return to the set reads their copy again in full, which replaces what was kept.
     */
    private suspend fun forgetWriter(space: SpaceUri, writer: Did) {
        db.tx { setDiscussionWriterRev(space.authority, writer, null) }
    }

    /** The head commit of [writer]'s copy of [space], with a verified MAC, or null if they never wrote there. */
    private suspend fun writerHead(space: SpaceUri, writer: Did): Space.ListRepoOps.Commit? =
        try {
            member.listRepoOps(space, writer, Space.ListRepoOps.Params(space, writer, limit = 1, excludeValues = true)).commit
        } catch (e: XrpcException) {
            if (e.error != SpaceSyncer.REPO_NOT_FOUND) throw e
            null
        }

    /** [repo]'s confirmation in [space] as of [rev], read only if the repo moved since it was last read. */
    private suspend fun readConfirmation(space: SpaceUri, repo: Did, rev: String) {
        val club = space.authority
        if (db.tx { confirmationRev(club, repo) } == rev) return
        val present =
            try {
                member.getRecord(space, repo, Nsid.ATGRP_CONFIRMATION, ClubSpaceTypes.SKEY)
                true
            } catch (e: XrpcException) {
                if (e.error != SpaceErrors.RECORD_NOT_FOUND && e.error != SpaceSyncer.REPO_NOT_FOUND) throw e
                false
            }
        db.tx { setConfirmation(club, repo, rev, present, clock.now().toEpochMilliseconds()) }
    }

    private companion object {
        const val WRITERS_PAGE = 500
        const val RECORDS_PAGE = 100
        const val WRITER_ATTEMPTS = 3
    }
}
