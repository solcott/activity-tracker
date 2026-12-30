package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityMembers
import io.github.solcott.activitytracker.appview.db.ActivityMoves
import io.github.solcott.activitytracker.appview.segments.exactRecord
import io.github.solcott.activitytracker.data.activity.isMoved
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.MIN_UTC_OFFSET
import io.github.solcott.activitytracker.lexicon.app.RecordedStart
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert

// Activities whose start was corrected (feed/time-correction).

/** [start] as stored: untrusted, so an offset no zone has is dropped, as the record's own is. */
internal fun boundedRecordedStart(start: RecordedStart?): RecordedStart? =
    start?.copy(utcOffset = start.utcOffset?.takeIf { it in ActivityRecord.MIN_UTC_OFFSET..ActivityRecord.MAX_UTC_OFFSET })

/** Writes whether [activity] was moved, from its record and every tier's details, after a change to either or their delete. */
internal fun JdbcTransaction.refreshMove(activity: String) {
    val row = Activities.selectAll().where { Activities.uri eq activity }.firstOrNull()
    val record = row?.let { exactRecord(it) }
    if (row == null || record?.isMoved != true) {
        ActivityMoves.deleteWhere { activityUri eq activity }
        return
    }
    ActivityMoves.upsert {
        it[activityUri] = activity
        it[authorDid] = row[Activities.authorDid]
        it[recordedAt] = record.recordedStart?.at?.toEpochMilliseconds()
    }
}

/**
 * Whether [activity], one of [author]'s, was moved to another moment, or combines one of their activities that was, whether or not the
 * combined one says so. A corrected time zone alone doesn't count.
 */
internal fun wasMoved(activity: Expression<String>, author: Expression<String>): Op<Boolean> =
    exists(ActivityMoves.select(ActivityMoves.activityUri).where { ActivityMoves.activityUri eq activity }) or
        exists(
            ActivityMembers.join(ActivityMoves, JoinType.INNER, ActivityMembers.memberUri, ActivityMoves.activityUri)
                .select(ActivityMembers.memberUri)
                .where { (ActivityMembers.combinedUri eq activity) and (ActivityMoves.authorDid eq author) },
        )
