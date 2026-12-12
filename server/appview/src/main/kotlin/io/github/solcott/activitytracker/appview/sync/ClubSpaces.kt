package io.github.solcott.activitytracker.appview.sync

import io.github.solcott.activitytracker.appview.db.ClubDiscussionWriters
import io.github.solcott.activitytracker.appview.db.ClubEventWriters
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.ClubSpaceTypes
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.clubRkeys
import io.github.solcott.activitytracker.appview.index.clubRsvpRkeys
import io.github.solcott.activitytracker.appview.index.clubThreadRkeys
import io.github.solcott.activitytracker.appview.index.confirmationRev
import io.github.solcott.activitytracker.appview.index.deleteClubEvent
import io.github.solcott.activitytracker.appview.index.deleteClubEventDetails
import io.github.solcott.activitytracker.appview.index.deleteClubRecord
import io.github.solcott.activitytracker.appview.index.deleteClubRsvp
import io.github.solcott.activitytracker.appview.index.deleteClubRsvpDetails
import io.github.solcott.activitytracker.appview.index.deleteClubThreads
import io.github.solcott.activitytracker.appview.index.dropClubSpace
import io.github.solcott.activitytracker.appview.index.hasMemberRow
import io.github.solcott.activitytracker.appview.index.indexOrSkip
import io.github.solcott.activitytracker.appview.index.lockSyncedSpace
import io.github.solcott.activitytracker.appview.index.setConfirmation
import io.github.solcott.activitytracker.appview.index.setWriterRev
import io.github.solcott.activitytracker.appview.index.updateClubAccess
import io.github.solcott.activitytracker.appview.index.upsertClubEvent
import io.github.solcott.activitytracker.appview.index.upsertClubEventDetails
import io.github.solcott.activitytracker.appview.index.upsertClubGoal
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.appview.index.upsertClubRsvp
import io.github.solcott.activitytracker.appview.index.upsertClubRsvpDetails
import io.github.solcott.activitytracker.appview.index.upsertClubThread
import io.github.solcott.activitytracker.appview.index.writerRev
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
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update
import org.slf4j.LoggerFactory

/**
 * Clubs' meta, members and club spaces (clubs/club-records), read with the AppView's `app` role. The club writes everything but its
 * members' confirmations, so its own repo syncs as an athlete's does ([SpaceSyncer]); after each sync of its members space, [synced] reads
 * the space's writer set from the club's host (`listWriters`, from the stored cursor) and, for each member whose repo moved, their
 * `org.atgrp.confirmation` with a verified MAC. A missing one leaves them unconfirmed. Its discussion space's members write threads,
 * comments and likes into their own copies, so after each sync of it [synced] reads each writer repo that moved (clubs/club-discussions).
 * Its events space is read the same way: the club's own copy holds its events, and members' copies their RSVPs (clubs/club-events).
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
        indexOrSkip(log, { "$space $collection/$rkey" }) {
            db.tx {
                val now = clock.now().toEpochMilliseconds()
                // As the Indexer does: nothing is indexed once the space stops being synced.
                if (!lockSyncedSpace(space)) return@tx
                when (collection) {
                    Nsid.CALENDAR_EVENT -> upsertClubEvent(space.authority, rkey, cid, record, jobs, now)
                    Nsid.CLUB_EVENT_DETAILS -> upsertClubEventDetails(space.authority, rkey, record, jobs, now)
                    Nsid.CLUB_GOAL -> upsertClubGoal(space.authority, rkey, cid, record, now)
                    else -> upsertClubRecord(space, collection, rkey, record, now)
                }
            }
        }
    }

    override suspend fun delete(space: SpaceUri, collection: String, rkey: String) {
        if (collection !in collections(space)) return
        db.tx {
            val now = clock.now().toEpochMilliseconds()
            when (collection) {
                Nsid.CALENDAR_EVENT -> deleteClubEvent(space.authority, rkey)
                Nsid.CLUB_EVENT_DETAILS -> deleteClubEventDetails(space.authority, rkey, jobs, now)
                else -> deleteClubRecord(space, collection, rkey, now)
            }
        }
    }

    /** The segment matcher's queue: event changes queue their links to be found again. */
    private val jobs
        get() = indexer.segmentJobs

    override suspend fun drop(space: SpaceUri) = db.tx {
        val now = clock.now().toEpochMilliseconds()
        dropClubSpace(space, now)
        updateClubAccess(space.authority, space, synced = false, now = now)
    }

    override suspend fun synced(space: SpaceUri) {
        if (space.type == Nsid.ATGRP_MEMBERS) syncWriters(space)
        if (ClubSpaceTypes.isDiscussion(space)) syncDiscussionWriters(space)
        if (ClubSpaceTypes.isEvents(space)) syncEventWriters(space)
        db.tx { updateClubAccess(space.authority, space, synced = true, now = clock.now().toEpochMilliseconds()) }
    }

    /**
     * Reads the writer set's changes since the stored cursor, a page at a time, recording each page's confirmations and then its cursor.
     */
    private suspend fun syncWriters(space: SpaceUri) {
        val club = space.authority
        eachWriterChange(space, Clubs.writersCursor) { change ->
            when (change) {
                is SpaceUpdate.RepoWrite -> if (change.repo != club) readConfirmation(space, change.repo, change.repoRev)
                is SpaceUpdate.RepoRemoved ->
                    db.tx { setConfirmation(club, change.repo, null, present = false, now = clock.now().toEpochMilliseconds()) }
                else -> Unit
            }
        }
    }

    /**
     * A discussion space's writer set since the stored cursor (clubs/club-discussions): each writer repo that moved is read again in full
     * ([readWriter]); one removed from the set keeps what was last read of it ([forgetWriter]). The club's own copy (its pins) syncs as the
     * authority's.
     */
    private suspend fun syncDiscussionWriters(space: SpaceUri) {
        val club = space.authority
        eachWriterChange(space, Clubs.discussionWritersCursor) { change ->
            when (change) {
                is SpaceUpdate.RepoWrite ->
                    if (change.repo != club && db.tx { writerRev(ClubDiscussionWriters, club, change.repo) } != change.repoRev) {
                        readWriter(space, change.repo, change.repoRev)
                    }
                is SpaceUpdate.RepoRemoved -> if (change.repo != club) forgetWriter(space, change.repo)
                else -> Unit
            }
        }
    }

    /**
     * An events space's writer set since the stored cursor (clubs/club-events): each member repo that moved is read again in full and its
     * RSVPs replaced ([readEventWriter]). One removed from the set keeps its RSVPs as last read: whether its author is still a confirmed
     * member is checked when they're served, and its revision is forgotten, so a return reads the copy again.
     */
    private suspend fun syncEventWriters(space: SpaceUri) {
        val club = space.authority
        eachWriterChange(space, Clubs.eventsWritersCursor) { change ->
            when (change) {
                is SpaceUpdate.RepoWrite ->
                    if (change.repo != club && db.tx { writerRev(ClubEventWriters, club, change.repo) } != change.repoRev) {
                        readEventWriter(space, change.repo, change.repoRev)
                    }
                is SpaceUpdate.RepoRemoved -> if (change.repo != club) db.tx { setWriterRev(ClubEventWriters, club, change.repo, null) }
                else -> Unit
            }
        }
    }

    /**
     * [writer]'s RSVPs and RSVP details in [space] as their verified copy holds them now, replacing those indexed before ([readWriter]).
     */
    private suspend fun readEventWriter(space: SpaceUri, writer: Did, rev: String) {
        val listing =
            member.listVerified(space, writer, WRITER_ATTEMPTS, gather = { mutableListOf<Space.ListRecords.Record>() }) { record ->
                if (record.collection in ClubSpaceTypes.EVENT_WRITER_COLLECTIONS) add(record)
            }
        val club = space.authority
        val records = listing.gathered
        // As for discussions ([readWriter]): the members space may not have shown this writer yet, and an answer is kept only from a
        // member, so their confirmation is read first, or the revision recorded below would leave their answers dropped.
        if (records.isNotEmpty()) learnMember(club, writer)
        for (record in records) {
            val value = record.value ?: continue
            indexOrSkip(log, { "${record.collection} ${record.rkey} of $writer in $space" }) {
                db.tx {
                    if (!lockSyncedSpace(space)) return@tx
                    val now = clock.now().toEpochMilliseconds()
                    if (record.collection == Nsid.CALENDAR_RSVP) upsertClubRsvp(space, writer, record.rkey, value, jobs, now)
                    else upsertClubRsvpDetails(space, writer, record.rkey, value, now)
                }
            }
        }
        val kept = records.groupBy({ it.collection }) { it.rkey }.mapValues { it.value.toSet() }
        db.tx {
            val now = clock.now().toEpochMilliseconds()
            (clubRsvpRkeys(club, writer, details = false) - kept[Nsid.CALENDAR_RSVP].orEmpty()).forEach {
                deleteClubRsvp(club, writer, it, jobs, now)
            }
            (clubRsvpRkeys(club, writer, details = true) - kept[Nsid.CLUB_RSVP_DETAILS].orEmpty()).forEach {
                deleteClubRsvpDetails(club, writer, it)
            }
            setWriterRev(ClubEventWriters, club, writer, rev)
        }
    }

    /**
     * [space]'s writer set changes since the cursor stored in [cursorColumn] of the club's row (`listWriters` on the club's host), a page
     * at a time: each page's changes go to [onChange], and only then is the page's cursor stored, so a failure reads that page again.
     */
    private suspend fun eachWriterChange(space: SpaceUri, cursorColumn: Column<String?>, onChange: suspend (SpaceUpdate) -> Unit) {
        val club = space.authority
        var cursor = db.tx { Clubs.select(cursorColumn).where { Clubs.did eq club.value }.singleOrNull()?.get(cursorColumn) }
        do {
            val page =
                member.call(space, club) { it.query(Space.ListWriters.method, Space.ListWriters.Params(space, WRITERS_PAGE, cursor)) }
            for (change in page.repos) onChange(change)
            val next = page.cursor?.takeIf { page.repos.isNotEmpty() }
            if (next != null) db.tx { Clubs.update({ Clubs.did eq club.value }) { it[cursorColumn] = next } }
            cursor = next
        } while (next != null)
    }

    /**
     * Every record of [writer]'s copy of [space] as it stands, tied to the copy's verified head commit by its set hash as a backfill is
     * ([listVerified]): only once the listing folds to the head's `data` are its threads, comments and likes indexed, those it no longer
     * lists dropped, and [rev] recorded. A head that moves mid-listing is read again, up to [WRITER_ATTEMPTS] times; a mismatch at a head
     * that didn't move, or one still moving after that, fails the sync, which backs off, dropping nothing.
     */
    private suspend fun readWriter(space: SpaceUri, writer: Did, rev: String) {
        val listing =
            member.listVerified(space, writer, WRITER_ATTEMPTS, gather = { mutableListOf<Space.ListRecords.Record>() }) { record ->
                if (record.collection in ClubSpaceTypes.WRITER_COLLECTIONS) add(record)
            }
        // A club's spaces sync side by side, so its members space may not have shown this writer yet: a new thread is kept only from a
        // member, and the revision recorded below means it wouldn't be read again, so their confirmation is read first.
        if (listing.gathered.any { it.collection == Nsid.CLUB_THREAD }) learnMember(space.authority, writer)
        applyWriter(space, writer, listing.gathered)
        db.tx { setWriterRev(ClubDiscussionWriters, space.authority, writer, rev) }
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
        indexOrSkip(log, { "thread $rkey of $writer in $space" }) {
            db.tx { if (lockSyncedSpace(space)) upsertClubThread(space, writer, rkey, cid, record, now) }
        }
    }

    /**
     * [writer] left [space]'s writer set (they left the club, or lost a writing role): the host stops syncing their copy, but what was
     * indexed from it stays as last read, so their threads and comments outlive their membership (clubs/club-discussions). Only their
     * revision is forgotten, so a return to the set reads their copy again in full, which replaces what was kept.
     */
    private suspend fun forgetWriter(space: SpaceUri, writer: Did) {
        db.tx { setWriterRev(ClubDiscussionWriters, space.authority, writer, null) }
    }

    /** [repo]'s confirmation in [space] as of [rev], read only if the repo moved since it was last read. */
    private suspend fun readConfirmation(space: SpaceUri, repo: Did, rev: String) {
        val club = space.authority
        if (db.tx { confirmationRev(club, repo) } == rev) return
        val present = hasConfirmation(space, repo)
        db.tx { setConfirmation(club, repo, rev, present, clock.now().toEpochMilliseconds()) }
    }

    /**
     * [writer] as a member of [club] if they aren't known as one yet but have confirmed in its members space, with no revision, so the
     * members space's own sync still reads their confirmation as it moves.
     */
    private suspend fun learnMember(club: Did, writer: Did) {
        if (db.tx { hasMemberRow(club.value, writer.value) }) return
        if (!hasConfirmation(SpaceUri.of(club, Nsid.ATGRP_MEMBERS, ClubSpaceTypes.SKEY), writer)) return
        db.tx { setConfirmation(club, writer, null, present = true, now = clock.now().toEpochMilliseconds()) }
    }

    /** Whether [repo] holds a confirmation in [space], a club's members space. */
    private suspend fun hasConfirmation(space: SpaceUri, repo: Did): Boolean =
        try {
            member.getRecord(space, repo, Nsid.ATGRP_CONFIRMATION, ClubSpaceTypes.SKEY)
            true
        } catch (e: XrpcException) {
            if (e.error != SpaceErrors.RECORD_NOT_FOUND && e.error != SpaceSyncer.REPO_NOT_FOUND) throw e
            false
        }

    private companion object {
        const val WRITERS_PAGE = 500
        const val WRITER_ATTEMPTS = 3
    }
}
