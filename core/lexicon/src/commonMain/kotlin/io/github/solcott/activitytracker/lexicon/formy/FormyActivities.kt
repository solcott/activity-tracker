package io.github.solcott.activitytracker.lexicon.formy

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.publishedDescription
import io.github.solcott.activitytracker.lexicon.app.publishedTitle
import kotlin.math.roundToLong
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Whether this names another app's shared activity (feed/formy-activities): it has no streams, segments, likes or comments here, so nothing
 * asks the AppView for them.
 */
val AtUri.isSharedActivity: Boolean
    get() = collection == Nsid.FORMY_ACTIVITY

/** Shared activities (feed/formy-activities) as the app shows them: an `activityView`'s record. */
object FormyActivities {
    /**
     * A sanitized ([FormyRecords.sanitize]) [record] as one of our activity records of [kind] ([FormySports.toOurs]), holding only what it
     * holds, in our units. A day-precision record starts at its day's start in UTC with no offset; a record with neither time is 0 seconds
     * long. Laps, sources, altitude and labels aren't shown.
     */
    fun asActivity(record: FormyActivityRecord, kind: ActivityType): ActivityRecord {
        val day = record.startedAtPrecision == FormyMatch.DAY
        val metrics = record.metrics
        return ActivityRecord(
            sport = kind.sport,
            startedAt = if (day) startOfDay(record.startedAt) else record.startedAt,
            elapsedTime = record.elapsedTime ?: record.movingTime ?: 0L,
            createdAt = record.createdAt,
            subSport = kind.subSport,
            title = ActivityRecord.publishedTitle(record.title),
            description = ActivityRecord.publishedDescription(record.description),
            movingTime = record.movingTime,
            distance = metres(record.distance),
            elevationGain = metres(record.elevationGain),
            elevationLoss = metres(record.elevationLoss),
            avgSpeed = millis(record.avgSpeed),
            maxSpeed = millis(record.maxSpeed),
            avgHeartRate = metrics?.avgHeartRate?.let(::heartRate),
            maxHeartRate = metrics?.maxHeartRate?.let(::heartRate),
            avgCadence = FormyValues.decimal(metrics?.avgCadence)?.let { it.roundToLong().toInt(Int.MAX_VALUE) },
            avgPower = metrics?.avgPower?.toInt(Int.MAX_VALUE),
            maxPower = metrics?.maxPower?.toInt(Int.MAX_VALUE),
            normalizedPower = metrics?.weightedAvgPower?.toInt(Int.MAX_VALUE),
            work = metrics?.totalWork,
            calories = metrics?.calories?.toInt(Int.MAX_VALUE),
            poolLength = FormyValues.decimal(record.poolLength)?.let { (it * CM_PER_M).roundToLong().toInt(Int.MAX_VALUE) },
            utcOffset = record.utcOffsetMinutes?.takeIf { !day }?.toInt(),
            polyline = record.polyline?.takeIf { it.length <= ActivityRecord.MAX_POLYLINE_LENGTH },
            device =
                record.device
                    ?.let { listOfNotNull(it.manufacturer, it.model).joinToString(" ").trim().take(ActivityRecord.MAX_DEVICE_LENGTH) }
                    ?.ifEmpty { null },
        )
    }

    /** Whether [record] gives only its day. */
    fun dateOnly(record: FormyActivityRecord): Boolean = record.startedAtPrecision == FormyMatch.DAY

    private fun startOfDay(at: Instant): Instant {
        val dayMs = 1.days.inWholeMilliseconds
        return Instant.fromEpochMilliseconds(at.toEpochMilliseconds().floorDiv(dayMs) * dayMs)
    }

    private fun metres(value: String?): Long? = FormyValues.decimal(value)?.roundToLong()

    private fun millis(value: String?): Long? = FormyValues.decimal(value)?.let { (it * MM_PER_M).roundToLong() }

    private fun heartRate(bpm: Long): Int? = bpm.takeIf { it in 0..ActivityRecord.MAX_AVG_HEART_RATE.toLong() }?.toInt()

    private fun Long.toInt(max: Int): Int = coerceIn(0L, max.toLong()).toInt()

    private const val CM_PER_M = 100.0
    private const val MM_PER_M = 1000.0
}
