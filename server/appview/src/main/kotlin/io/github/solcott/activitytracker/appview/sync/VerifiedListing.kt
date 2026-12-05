package io.github.solcott.activitytracker.appview.sync

import io.github.solcott.activitytracker.atproto.space.SpaceMember
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.atproto.Space
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("io.github.solcott.activitytracker.appview.sync.VerifiedListing")

/** A listing of one repo's copy of a space that folded to its verified head commit (null if never written), with what was [gathered]. */
internal class VerifiedListing<T>(val head: Space.ListRepoOps.Commit?, val hash: LtHash, val gathered: T)

/**
 * Every record of [repo]'s copy of [space] as it stands, tied to the copy's verified head commit by its set hash ([LtHash]): the head, then
 * every page of `listRecords`, each record folded into a fresh hash and handed to [onRecord] on what [gather] started for this try. Returns
 * once the hash matches the head's `data`, so the caller may then drop what the listing lacks. A write landing mid-listing moves the head
 * and the listing starts over, up to [attempts] tries; a mismatch at a head that didn't move, or one still moving after the last try,
 * throws [SetHashMismatchException], so the caller drops nothing. What [onRecord] did on a failed try stays done.
 */
internal suspend fun <T> SpaceMember.listVerified(
    space: SpaceUri,
    repo: Did,
    attempts: Int,
    gather: () -> T,
    onRecord: suspend T.(Space.ListRecords.Record) -> Unit,
): VerifiedListing<T> {
    var attempt = 0
    while (true) {
        attempt++
        val head = headCommit(this, space, repo)
        val hash = LtHash()
        val gathered = gather()
        var cursor: String? = null
        do {
            val page =
                call(space, repo) { pds ->
                    try {
                        pds.query(Space.ListRecords.method, Space.ListRecords.Params(space, repo, limit = LIST_PAGE, cursor = cursor))
                    } catch (e: XrpcException) {
                        // The repo hasn't written to this space yet.
                        if (e.error != SpaceSyncer.REPO_NOT_FOUND) throw e
                        Space.ListRecords.Output(emptyList())
                    }
                }
            for (record in page.records) {
                hash.add(LtHash.element(record.collection, record.rkey, record.cid.value))
                gathered.onRecord(record)
            }
            cursor = page.cursor?.takeIf { page.records.isNotEmpty() }
        } while (cursor != null)
        if (hash.digest().contentEquals(head?.data?.decode() ?: EMPTY_DIGEST)) return VerifiedListing(head, hash, gathered)
        val moved = headCommit(this, space, repo)?.rev != head?.rev
        if (!moved || attempt >= attempts) {
            throw SetHashMismatchException(
                "$repo's records in $space don't match its commit at ${head?.rev}${if (moved) ", still moving" else ""}",
            )
        }
        log.info("{}'s copy of {} was written while it was listed; starting over", repo, space)
    }
}

/**
 * The head commit of [repo]'s copy of [space], with a verified MAC, or null if the repo was never written (or its host discarded it once
 * emptied, which reads the same). Every page carries it, so one op is enough.
 */
internal suspend fun headCommit(member: SpaceMember, space: SpaceUri, repo: Did = space.authority): Space.ListRepoOps.Commit? =
    try {
        member.listRepoOps(space, repo, Space.ListRepoOps.Params(space, repo, limit = 1, excludeValues = true)).commit
    } catch (e: XrpcException) {
        if (e.error != SpaceSyncer.REPO_NOT_FOUND) throw e
        null
    }

private const val LIST_PAGE = 100

/** The `data` of a repo with no records: sha256 of the zero LtHash state. */
private val EMPTY_DIGEST = LtHash().digest()
