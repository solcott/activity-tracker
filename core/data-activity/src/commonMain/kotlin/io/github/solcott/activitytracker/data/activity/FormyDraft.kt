package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.activityfile.ActivityFileException
import io.github.solcott.activitytracker.activityfile.ActivityFileReader
import io.github.solcott.activitytracker.activityfile.ImportedActivity
import io.github.solcott.activitytracker.activityfile.ImportedPower
import io.github.solcott.activitytracker.activityfile.SourceFile
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.data.units.UnitFactors.MM_PER_M
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.formy.FormyActivities
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord
import io.github.solcott.activitytracker.lexicon.formy.FormySports
import io.github.solcott.activitytracker.lexicon.formy.Source
import io.github.solcott.activitytracker.lexicon.formy.isDayPrecision
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.TrackMath
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.FixedOffsetTimeZone
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toLocalDateTime

/**
 * Another app's shared activity as the import screen and batch read it (feed/formy-adoption): its [activity] as a file's would be, the
 * attached file [kept] as the original when it was read and is small enough to keep, and why it holds only the record's summary when it
 * does ([fallback]; null when it was read from the file).
 */
class FormyRead(val activity: ImportedActivity, val kept: SourceFile?, val fallback: FormyFallback?) {
    /** The attached file was read, but is too large to keep as the original ([SourceFile.prepare]). */
    val originalTooLarge: Boolean
        get() = fallback == null && kept == null
}

/** A draft of another app's shared activity and why it holds only the record's summary, if it does ([FormyRead.fallback]). */
data class FormyDraftResult(val draft: ActivityDraft, val fallback: FormyFallback?)

/** Why a brought-in draft holds only the record's summary: no file attached, one over the cap, or one the app couldn't read. */
enum class FormyFallback {
    NO_FILE,
    TOO_LARGE,
    UNREADABLE,
}

/** Drafts from `space.for-my.activity` records (feed/formy-adoption design 1, 8 and 9). */
object FormyDraft {
    /** The most of an attached file fetched: the lexicon's limit for `sources[].file`. */
    const val MAX_FILE_BYTES: Int = Source.MAX_FILE_SIZE

    /** The first attached file the record names, if any: the one a draft is read from. */
    fun attachedFile(record: FormyActivityRecord): Source? = record.sources?.firstOrNull { it.file != null }

    /** Our activity type for [record]'s sport ([FormySports.toOurs]). */
    fun typeOf(record: FormyActivityRecord): ActivityType =
        FormySports.toOurs(record.sport, record.discipline, record.environment, record.motorAssist)

    /**
     * The sanitized [record] read as an import. With [file] (the attached blob, fetched with [MAX_FILE_BYTES] as its cap; null when there's
     * none, or [tooLarge] when it was over), it's the file's activity, with the record's title and description; otherwise, or when the file
     * can't be read as one activity, the record's [summary].
     */
    @Suppress("LongParameterList") // The record, where it goes, its file (or that it was too large), the reader and the zone.
    suspend fun read(
        record: FormyActivityRecord,
        rkey: String,
        file: ByteArray?,
        reader: ActivityFileReader,
        tooLarge: Boolean = false,
        zone: TimeZone = TimeZones.device(),
    ): FormyRead {
        val fallback =
            when {
                tooLarge || (file != null && file.size > MAX_FILE_BYTES) -> FormyFallback.TOO_LARGE
                file == null -> FormyFallback.NO_FILE
                else -> null
            }
        if (fallback == null && file != null) {
            return readFile(record, rkey, file, reader) ?: FormyRead(summary(record, zone), null, FormyFallback.UNREADABLE)
        }
        return FormyRead(summary(record, zone), null, fallback)
    }

    /**
     * [draft] of [record], read by [read], made ready to save at [rkey]: a summary's route from the record's polyline (with no times, so no
     * GPX, track or segment track) and, for a day-precision start, Start time at Only me. Applied after the visibility is chosen.
     */
    fun overlay(draft: ActivityDraft, record: FormyActivityRecord, rkey: String, fromFile: Boolean): ActivityDraft {
        if (fromFile) return draft.copy(rkey = rkey)
        val route =
            record.polyline?.let(TrackMath::decodePolylineOrNull).orEmpty().map {
                LocationSample(it.lat, it.lng, altitude = null, speed = null, accuracy = null, time = draft.startedAt)
            }
        val categories = if (record.isDayPrecision) draft.categories + (DetailCategory.START_TIME to Visibility.SELF) else draft.categories
        return draft.copy(route = route, categories = categories, rkey = rkey)
    }

    /** [read], then [overlay]: the draft as saved at the athlete's default visibility. */
    @Suppress("LongParameterList") // The record, where it goes, its file (or that it was too large), the reader and the zone.
    suspend fun from(
        record: FormyActivityRecord,
        rkey: String,
        file: ByteArray?,
        reader: ActivityFileReader,
        tooLarge: Boolean = false,
        zone: TimeZone = TimeZones.device(),
    ): FormyDraftResult {
        val read = read(record, rkey, file, reader, tooLarge, zone)
        val draft =
            ActivityDraft.fromImport(read.activity, typeOf(record), read.activity.title).copy(source = read.kept?.let(::DraftSource))
        return FormyDraftResult(overlay(draft, record, rkey, fromFile = read.fallback == null), read.fallback)
    }

    @Suppress("SwallowedException") // An unreadable file falls back to the summary; the athlete is told so, not why.
    private suspend fun readFile(record: FormyActivityRecord, rkey: String, bytes: ByteArray, reader: ActivityFileReader): FormyRead? {
        val file =
            try {
                reader.readFile(bytes)
            } catch (e: ActivityFileException) {
                null
            }
        val imported = file?.activities?.singleOrNull() ?: return null
        val kept = SourceFile.prepare(bytes, "$rkey.${file.format.token}", file)
        val worded =
            imported.copy(
                type = typeOf(record),
                title = record.title ?: imported.title,
                description = record.description ?: imported.description,
            )
        return FormyRead(worded, kept, null)
    }

    /**
     * The record's summary as an activity read from a file with no samples: its figures in our units, and a day-precision start at local
     * midnight in its offset, else [zone]'s.
     */
    fun summary(record: FormyActivityRecord, zone: TimeZone = TimeZones.device()): ImportedActivity {
        val figures = FormyActivities.asActivity(record, typeOf(record))
        val day = record.isDayPrecision
        val offset = record.utcOffsetMinutes?.toInt()
        val startedAt = if (day) localMidnight(record.startedAt, offset, zone) else record.startedAt
        val power =
            ImportedPower(
                avgWatts = figures.avgPower,
                maxWatts = figures.maxPower,
                normalizedWatts = figures.normalizedPower,
                workJoules = figures.work?.let { it * J_PER_KJ },
                ftpWatts = null,
                intensityFactor = null,
                trainingStressScore = null,
            )
        return ImportedActivity(
            type = typeOf(record),
            startedAt = startedAt,
            elapsed = figures.elapsedTime.seconds,
            movingSeconds = figures.movingTime,
            distanceMeters = figures.distance?.toDouble(),
            elevationGainMeters = figures.elevationGain?.toDouble(),
            maxSpeedMps = figures.maxSpeed?.let { it.toDouble() / MM_PER_M },
            avgHeartRate = figures.avgHeartRate,
            maxHeartRate = figures.maxHeartRate,
            avgTemperatureCelsius = null,
            device = figures.device,
            samples = emptyList(),
            title = record.title,
            description = record.description,
            elevationLossMeters = figures.elevationLoss?.toDouble(),
            avgCadence = figures.avgCadence,
            power = power.takeIf { it.avgWatts != null || it.maxWatts != null || it.normalizedWatts != null || it.workJoules != null },
            calories = figures.calories,
            poolLengthCentimeters = figures.poolLength,
            utcOffsetMinutes = if (day) (offset ?: zone.offsetAt(startedAt).totalSeconds / SECONDS_PER_MINUTE) else figures.utcOffset,
        )
    }

    /** The start of [at]'s UTC day, as local midnight [offsetMinutes] east of UTC, else in [zone]. */
    private fun localMidnight(at: Instant, offsetMinutes: Int?, zone: TimeZone): Instant {
        val date = at.toLocalDateTime(TimeZone.UTC).date
        val local = offsetMinutes?.let { FixedOffsetTimeZone(UtcOffset(seconds = it * SECONDS_PER_MINUTE)) } ?: zone
        return date.atStartOfDayIn(local)
    }

    private const val J_PER_KJ = 1000.0
}
