package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.decodeOrNull

/**
 * One of the signed-in athlete's activities, as an import compares against it. [cid] is null while it waits in the outbox. [visibility] is
 * where it's stored, which a recording combined with it takes too. [combinedInto] is the combined activity it's a member of, if any.
 */
data class OwnActivity(
    val uri: AtUri,
    val cid: Cid?,
    val record: ActivityRecord,
    val visibility: String = Visibility.PUBLIC,
    val combinedInto: AtUri? = null,
)

/** The activity this outbox write publishes for [did], or null when it's another kind of write. */
fun OutboxEntity.pendingActivity(did: Did): OwnActivity? {
    val json = recordJson?.takeIf { collection == Nsid.FEED_ACTIVITY && operation == OutboxProcessor.OP_PUT }
    val record = json?.let { AtJson.decodeOrNull(ActivityRecord.serializer(), it) } ?: return null
    val visibility = space?.let { SpaceUri(it).skey } ?: Visibility.PUBLIC
    return OwnActivity(AtUri.of(did, Nsid.FEED_ACTIVITY, rkey), cid = null, record, visibility)
}

/**
 * The activities these queued writes publish for [did], each with the details queued beside it laid over it, as [ActivityView]s read: a
 * hidden start time's activity record holds only its local day's.
 */
fun List<OutboxEntity>.pendingActivities(did: Did): List<OwnActivity> {
    // By activity and place: the last write at each is what stays there.
    val lastDetails = filter { it.collection == Nsid.FEED_ACTIVITY_DETAILS }.associateBy { it.rkey to it.space }.values
    val details =
        lastDetails
            .filter { it.operation == OutboxProcessor.OP_PUT }
            .groupBy({ it.rkey }) { write -> write.recordJson?.let { AtJson.decodeOrNull(ActivityDetailsRecord.serializer(), it) } }
    return mapNotNull { write ->
        write.pendingActivity(did)?.let { own ->
            own.copy(record = effectiveRecord(own.record, details[write.rkey].orEmpty().filterNotNull()))
        }
    }
}
