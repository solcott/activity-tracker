package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.combinedIntoOf
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.GroupPrefs
import io.github.solcott.activitytracker.appview.db.SegmentTracks
import io.github.solcott.activitytracker.appview.db.groupableTracks
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.SegmentSport
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.selectAll

/** A groupable track ([groupableTracks]) and what pairing and event links read of its activity ([groupableTrackSide]). */
@Suppress("LongParameterList") // What pairing and event links each read of the track and its activity.
internal class GroupableTrackSide(
    val uri: String,
    val author: Did,
    val activity: String,
    val dataCid: String,
    /** The athlete's grouping choice. */
    val mode: String,
    /** The activity's [SegmentSport] group. */
    val group: String,
    val tiers: ActivityTiers,
)

/** The groupable track at [trackUri], if its activity is indexed, isn't a valid member of a combined one and has a sport group. */
@Suppress("ReturnCount") // Each reason a track can't be used.
internal fun JdbcTransaction.groupableTrackSide(trackUri: String): GroupableTrackSide? {
    val track = groupableTracks().andWhere { SegmentTracks.uri eq trackUri }.firstOrNull() ?: return null
    val activity = track[SegmentTracks.activityUri]
    val row = unclaimedActivityRow(activity) ?: return null
    val group = SegmentSport.of(row[Activities.sport], row[Activities.subSport])?.group ?: return null
    return GroupableTrackSide(
        uri = trackUri,
        author = Did(track[SegmentTracks.authorDid]),
        activity = activity,
        dataCid = track[SegmentTracks.dataCid],
        mode = track[GroupPrefs.mode],
        group = group,
        tiers = activityTiers(row),
    )
}

/**
 * [activity]'s indexed row, unless it's missing or a valid member of a combined activity (whose efforts and pairs are its combined one's).
 */
internal fun JdbcTransaction.unclaimedActivityRow(activity: String): ResultRow? =
    Activities.selectAll().where { Activities.uri eq activity }.firstOrNull()?.takeIf { combinedIntoOf(listOf(activity)).isEmpty() }
