package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.ActivityBestEfforts
import io.github.solcott.activitytracker.appview.db.ActivityDetails
import io.github.solcott.activitytracker.appview.db.ActivityGear
import io.github.solcott.activitytracker.appview.db.Origins
import io.github.solcott.activitytracker.appview.db.RouteTicks
import io.github.solcott.activitytracker.appview.db.placeTierRow
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.upsert

// Indexing of `feed.activityDetails` records, which the Indexer hands off here.

/**
 * Details must sit under their own activity's rkey in the same repo, and in a tier space: they're only ever narrower than their activity,
 * so a repo copy is skipped (and logged, like any invalid record). Each tier's copy is its own row, served at [placement]'s visibility.
 */
@Suppress("LongParameterList") // The record, and where it's from.
internal fun JdbcTransaction.upsertDetails(
    record: ActivityDetailsRecord,
    author: Did,
    uri: AtUri,
    cid: String,
    placement: Placement,
    now: Long,
) {
    require(placement.origin != Origins.REPO) { "details in a repo" }
    val activity = record.activity
    requireOwnActivityChild(activity, author, uri, "details")
    // Re-encoded through the shared model, so only the fields it knows are stored; a polyline over the lexicon's limit is dropped, and the
    // feed card's previews are cut to the lexicon's length.
    val bounded =
        boundedPictures(record)
            .copy(
                polyline = record.polyline?.takeIf { it.length <= MAX_POLYLINE_LENGTH },
                lapSpeeds = boundedPreview(record.lapSpeeds),
                depthProfile = boundedPreview(record.depthProfile),
                ticks = boundedTicks(record.ticks),
                recordedStart = boundedRecordedStart(record.recordedStart),
                typedFigures = boundedMarks(record.typedFigures) { figure -> record.holds(figure) },
            )
    ActivityDetails.upsert {
        it[ActivityDetails.uri] = uri.value
        it[ActivityDetails.cid] = cid
        it.placeTierRow(ActivityDetails, author, activity, placement)
        it[ActivityDetails.record] = AtJson.encodeToString(ActivityDetailsRecord.serializer(), bounded)
        it[indexedAt] = now
    }
    replaceActivityGear(activity, author, placement, ActivityGear.SOURCE_DETAILS, record.gear)
    replaceBestEfforts(activity, author, placement, ActivityBestEfforts.SOURCE_DETAILS, record.bestEfforts)
    replaceTicks(activity, author, placement, RouteTicks.SOURCE_DETAILS, record.ticks)
}

/** Whether these details hold [figure] ([TypedFigure]); never one that's core, which only an activity record does. */
private fun ActivityDetailsRecord.holds(figure: String): Boolean =
    when (figure) {
        TypedFigure.AVG_HEART_RATE -> avgHeartRate
        TypedFigure.MAX_HEART_RATE -> maxHeartRate
        TypedFigure.AVG_POWER -> avgPower
        TypedFigure.CALORIES -> calories
        else -> null
    } != null

// The lexicon's maxLength for polyline.
private const val MAX_POLYLINE_LENGTH = 50_000

/**
 * Requires the record at [uri], a [what] of [activity], to sit under that activity's rkey in [author]'s own repo or spaces: a child record
 * (details, streams, zones, a segment track) only ever belongs to its own athlete's activity. Throws [IllegalArgumentException] otherwise.
 */
internal fun requireOwnActivityChild(activity: AtUri, author: Did, uri: AtUri, what: String) {
    require(activity.authority == author.value && activity.collection == Nsid.FEED_ACTIVITY && activity.rkey == uri.rkey) {
        "$what not under their activity's rkey"
    }
}
