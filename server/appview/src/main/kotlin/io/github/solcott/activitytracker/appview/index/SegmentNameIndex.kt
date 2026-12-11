package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.SegmentNameProposals
import io.github.solcott.activitytracker.appview.db.SegmentNameVotes
import io.github.solcott.activitytracker.appview.segments.NAME_PROPOSALS
import io.github.solcott.activitytracker.appview.segments.SITE_COLLECTIONS
import io.github.solcott.activitytracker.appview.segments.SegmentNameRules
import io.github.solcott.activitytracker.appview.segments.deleteProposals
import io.github.solcott.activitytracker.appview.segments.deleteProposalsBy
import io.github.solcott.activitytracker.appview.segments.mayPropose
import io.github.solcott.activitytracker.appview.segments.nameTaken
import io.github.solcott.activitytracker.appview.segments.upsertProposal
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.SegmentNameProposalRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentNameVoteDirection
import io.github.solcott.activitytracker.lexicon.app.SegmentNameVoteRecord
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.upsert

// Indexing of `feed.segmentNameProposal` (from repos) and `feed.segmentNameVote` (from interactions spaces), segments/segment-names.

/**
 * A name proposal from [author]'s repo. A new one is accepted only when its name is valid and new ([nameTaken]) and [author] [mayPropose]
 * for an indexed segment; anything else is dropped like an undecodable record, for good. A rewrite of a stored proposal is an edit: ignored
 * unless the proposal is open, it names the same segment and its name changed to a valid new one, which then takes the new version, so
 * every earlier vote stops counting, and restarts its time open.
 */
@Suppress("LongParameterList") // The record, and where it's from.
internal fun JdbcTransaction.upsertNameProposal(
    json: JsonObject,
    author: Did,
    uri: AtUri,
    cid: String,
    rules: SegmentNameRules,
    now: Long,
) {
    val record = AtJson.decodeFromJsonElement(SegmentNameProposalRecord.serializer(), json)
    val name = validName(record.name)
    // A proposal naming a moved dive site's old URI names the feed.site it moved to (sites/site-moves).
    val segment = movedSiteUri(record.segment.value)
    upsertProposal(
        NAME_PROPOSALS,
        uri.value,
        cid,
        segment,
        author.value,
        now,
        changed = { stored -> stored[SegmentNameProposals.name] != name && !nameTaken(segment, name, except = uri.value) },
        admit = {
            // A segment or a site of any kind (sites/site-names); mayPropose finds neither unless it's indexed.
            require(record.segment.collection == Nsid.FEED_SEGMENT || record.segment.collection in SITE_COLLECTIONS) {
                "a proposal for ${record.segment}"
            }
            require(mayPropose(segment, author.value, now, rules)) { "a proposer who may not propose for $segment" }
            require(!nameTaken(segment, name)) { "a name $segment already has or is offered" }
        },
    ) {
        it[SegmentNameProposals.name] = name.take(MAX_NAME_LENGTH)
    }
}

/**
 * Deleted proposals: an adopted one keeps its row without its proposer ([SegmentNameProposals.recordGone]), so the segment keeps the name;
 * any other goes with its votes (an open one is withdrawn).
 */
internal fun JdbcTransaction.deleteNameProposals(uris: Collection<String>) = deleteProposals(NAME_PROPOSALS, uris)

/** [author]'s proposals and votes, for a deleted account. */
internal fun JdbcTransaction.deleteSegmentNamesBy(author: Did) = deleteProposalsBy(NAME_PROPOSALS, author.value)

/**
 * A vote from [author]'s interactions space, on a proposal at the version its subject names. Its first indexing time is kept on a replay:
 * of a voter's votes on one proposal the latest counts, and a client changes its vote by rewriting the same record. An unknown direction
 * removes the vote.
 */
internal fun JdbcTransaction.upsertNameVote(json: JsonObject, author: Did, uri: AtUri, now: Long) {
    val record = AtJson.decodeFromJsonElement(SegmentNameVoteRecord.serializer(), json)
    val up =
        when (record.direction) {
            SegmentNameVoteDirection.UP -> true
            SegmentNameVoteDirection.DOWN -> false
            else -> null
        }
    if (up == null || record.subject.uri.collection != Nsid.FEED_SEGMENT_NAME_PROPOSAL) {
        SegmentNameVotes.deleteWhere { SegmentNameVotes.uri eq uri.value }
        return
    }
    SegmentNameVotes.upsert(onUpdateExclude = listOf(SegmentNameVotes.indexedAt)) {
        it[SegmentNameVotes.uri] = uri.value
        it[voterDid] = author.value
        it[proposalUri] = record.subject.uri.value
        it[proposalCid] = record.subject.cid.value
        it[SegmentNameVotes.up] = up
        it[indexedAt] = now
    }
}

internal fun JdbcTransaction.deleteNameVote(uri: AtUri) {
    SegmentNameVotes.deleteWhere { SegmentNameVotes.uri eq uri.value }
}
