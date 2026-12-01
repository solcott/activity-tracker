package io.github.solcott.activitytracker.appview.sync

import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.SpaceSync
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.ClubSpaceTypes
import io.github.solcott.activitytracker.appview.index.clubRkeys
import io.github.solcott.activitytracker.appview.index.confirmationRev
import io.github.solcott.activitytracker.appview.index.deleteClubRecord
import io.github.solcott.activitytracker.appview.index.dropClubSpace
import io.github.solcott.activitytracker.appview.index.setConfirmation
import io.github.solcott.activitytracker.appview.index.updateClubAccess
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.atproto.space.SpaceMember
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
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
 * `org.atgrp.confirmation` with a verified MAC. A missing one leaves them unconfirmed.
 */
class ClubSpaces(private val db: Database, private val member: SpaceMember, private val clock: Clock = Clock.System) : SpaceIndex {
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
    }
}
