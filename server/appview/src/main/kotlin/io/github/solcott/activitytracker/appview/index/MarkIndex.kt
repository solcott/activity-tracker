package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.ActivityBestEfforts
import io.github.solcott.activitytracker.appview.db.AthleteFtp
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.BEST_EFFORT_DISTANCES
import io.github.solcott.activitytracker.lexicon.app.BestEffort
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Threshold
import io.github.solcott.activitytracker.lexicon.app.TrainingDetails
import io.github.solcott.activitytracker.lexicon.app.thresholdValues
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere

/**
 * Replaces the best efforts [activity] lists in its [listing] record ([ActivityBestEfforts.SOURCE_RECORD] or
 * [ActivityBestEfforts.SOURCE_DETAILS]) from [placement]'s origin with [efforts] (goals/goal-marks). Untrusted: only the standard
 * distances, once each, with a time of at least a second. The activity record has one copy indexed, so its efforts replace every origin's,
 * as its gear does.
 */
internal fun JdbcTransaction.replaceBestEfforts(
    activity: AtUri,
    author: Did,
    placement: Placement,
    listing: String,
    efforts: List<BestEffort>?,
) {
    if (listing == ActivityBestEfforts.SOURCE_RECORD) {
        ActivityBestEfforts.deleteWhere { (activityUri eq activity.value) and (listedIn eq listing) }
    } else {
        ActivityBestEfforts.deleteWhere { (activityUri eq activity.value) and (listedIn eq listing) and (origin eq placement.origin) }
    }
    val kept =
        efforts.orEmpty().filter { it.distance in ActivityRecord.BEST_EFFORT_DISTANCES && it.seconds >= 1 }.distinctBy { it.distance }
    ActivityBestEfforts.batchInsert(kept) { effort ->
        this[ActivityBestEfforts.activityUri] = activity.value
        this[ActivityBestEfforts.origin] = placement.origin
        this[ActivityBestEfforts.listedIn] = listing
        this[ActivityBestEfforts.distance] = effort.distance
        this[ActivityBestEfforts.seconds] = effort.seconds
        this[ActivityBestEfforts.authorDid] = author.value
        this[ActivityBestEfforts.visibility] = placement.visibility
    }
}

/** Drops the best efforts [activity]'s details record at [origin] listed. */
internal fun JdbcTransaction.deleteDetailsBestEfforts(activity: AtUri, origin: String) {
    ActivityBestEfforts.deleteWhere {
        (activityUri eq activity.value) and (listedIn eq ActivityBestEfforts.SOURCE_DETAILS) and (ActivityBestEfforts.origin eq origin)
    }
}

/**
 * Replaces [author]'s FTP entries from [placement]'s origin with those of [training] (goals/goal-marks): its history entries of FTP for no
 * sport or cycling, and the current FTP of its defaults and of its cycling override, each at its `setAt`, at most [MAX_FTP_ENTRIES], all of
 * them dropped when [training] is null. Nothing else of the training, or of the details holding it, is kept.
 */
internal fun JdbcTransaction.replaceFtp(author: Did, placement: Placement, training: TrainingDetails?) {
    AthleteFtp.deleteWhere { (authorDid eq author.value) and (origin eq placement.origin) }
    AthleteFtp.batchInsert(ftpEntries(training).withIndex()) { (position, entry) ->
        this[AthleteFtp.authorDid] = author.value
        this[AthleteFtp.origin] = placement.origin
        this[AthleteFtp.position] = position
        this[AthleteFtp.watts] = entry.watts
        this[AthleteFtp.setAt] = entry.setAt.toEpochMilliseconds()
        this[AthleteFtp.visibility] = placement.visibility
    }
}

/** Drops every FTP entry of [author]'s from [origin]. */
internal fun JdbcTransaction.deleteFtp(author: Did, origin: String) {
    AthleteFtp.deleteWhere { (authorDid eq author.value) and (AthleteFtp.origin eq origin) }
}

/** An FTP entry: [watts] set at [setAt]. */
internal data class FtpEntry(val watts: Int, val setAt: Instant)

/**
 * [training]'s FTP entries, oldest first: every value the defaults' FTP and cycling's override have had ([thresholdValues]), each in the
 * lexicon's range (judged before it becomes an `Int`, so a crafted value can't wrap into it), the newest [MAX_FTP_ENTRIES] kept.
 */
internal fun ftpEntries(training: TrainingDetails?): List<FtpEntry> {
    if (training == null) return emptyList()
    val values =
        training.thresholdValues(Threshold.FUNCTIONAL_THRESHOLD_POWER) +
            training.thresholdValues(Threshold.FUNCTIONAL_THRESHOLD_POWER, Sport.RIDE)
    return values
        .filter { it.value in 1L..TrainingDetails.MAX_FUNCTIONAL_THRESHOLD_POWER }
        .map { FtpEntry(it.value.toInt(), it.setAt) }
        .distinct()
        .sortedBy { it.setAt }
        .takeLast(MAX_FTP_ENTRIES)
}

/** The most FTP entries kept per origin: a mark's attempts are served at most `goal.defs#periodView.attempts`' length. */
private const val MAX_FTP_ENTRIES = 200
