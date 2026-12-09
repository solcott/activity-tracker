package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.formy.Client
import io.github.solcott.activitytracker.lexicon.formy.Device
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord
import io.github.solcott.activitytracker.lexicon.formy.FormyMatch
import io.github.solcott.activitytracker.lexicon.formy.FormySports
import io.github.solcott.activitytracker.lexicon.formy.FormyValues
import io.github.solcott.activitytracker.lexicon.formy.FormyWorkout
import io.github.solcott.activitytracker.lexicon.formy.Metrics
import io.github.solcott.activitytracker.lexicon.formy.Source
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.TrackMath
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Where an activity's data came from, as its for-my record's `sources` says it (feed/formy-mirror). */
sealed interface FormySource {
    /** Imported from a file whose original bytes hash to [sha256] (lowercase hex), or null when imported before hashes were kept. */
    data class Imported(val sha256: String?) : FormySource

    /** Entered by hand. */
    data object Manual : FormySource

    /** Recorded in the app: no source is written. */
    data object Recorded : FormySource
}

/**
 * An activity's public form as a `space.for-my.activity` (feed/formy-mirror, design D1): built only from the record stored in the athlete's
 * repo, which already lacks every narrower category's fields, so it can never hold more than the public `feed.activity` does.
 */
object FormyProjection {
    /** At most this many route points, as the lexicon asks of writers. */
    const val MAX_POINTS = 1000

    private const val SOURCE_FILE = "file"
    private const val SOURCE_MANUAL = "manual"
    private const val DAY_PRECISION = FormyMatch.DAY
    private const val MM_PER_M = 1000.0
    private const val CM_PER_M = 100.0
    private const val SPEED_DECIMALS = 3
    private const val FIRST_TOLERANCE_M = 1.0
    private const val HALF_TURN_DEGREES = 180.0

    /**
     * The for-my record of [record], the activity record held in the athlete's repo. [exactStart] says whether its Start time category is
     * Public (else `startedAt` is its local day's start and the record gives only the day). [track] is the athlete's own track, read only
     * for the altitude at each kept route point, so it adds nothing the public altitude stream doesn't hold. [clientId] is our OAuth client
     * id, named in `createdWith` when it is one other apps can fetch.
     */
    fun of(
        record: ActivityRecord,
        exactStart: Boolean,
        source: FormySource,
        clientId: String?,
        track: List<LocationSample>? = null,
    ): FormyActivityRecord {
        val kind = FormySports.toFormy(ActivityType(record.sport, record.subSport))
        val route = if (kind.environment == FormySports.Values.VIRTUAL) null else route(record.polyline, record.polylineGaps, track)
        return FormyActivityRecord(
            sport = kind.sport,
            discipline = kind.discipline,
            environment = kind.environment,
            motorAssist = kind.motorAssist.takeIf { it },
            startedAt = if (exactStart) record.startedAt else noonOfLocalDay(record.startedAt, record.utcOffset),
            startedAtPrecision = DAY_PRECISION.takeUnless { exactStart },
            utcOffsetMinutes = record.utcOffset?.toLong()?.takeIf { exactStart },
            createdAt = record.createdAt,
            createdWith = clientId?.let(::Client),
            title = record.title?.takeIf { it.isNotBlank() },
            description = record.description?.takeIf { it.isNotBlank() },
            distance = record.distance?.let { FormyValues.decimalString(it.toDouble()) },
            movingTime = record.movingTime,
            elapsedTime = record.elapsedTime.takeIf { it > 0 },
            elevationGain = record.elevationGain?.let { FormyValues.decimalString(it.toDouble()) },
            elevationLoss = record.elevationLoss?.let { FormyValues.decimalString(it.toDouble()) },
            avgSpeed = record.avgSpeed?.let { FormyValues.decimalString(it / MM_PER_M, SPEED_DECIMALS) },
            maxSpeed = record.maxSpeed?.let { FormyValues.decimalString(it / MM_PER_M, SPEED_DECIMALS) },
            polyline = route?.polyline,
            altitude = route?.altitude,
            poolLength = record.poolLength?.let { FormyValues.decimalString(it / CM_PER_M) },
            metrics = metrics(record),
            sources = sources(source),
            device = record.device?.takeIf { it.isNotBlank() }?.let { Device(model = it.take(Device.MAX_MODEL_LENGTH)) },
        )
    }

    /**
     * The for-my record of [stored] as its repo copy shows it, or null when the repo holds no record of it (it isn't Public). Its start is
     * exact unless the repo copy starts at its local day's start ([hidesStart]).
     */
    fun of(stored: StoredActivity, source: FormySource, clientId: String?, track: List<LocationSample>?): FormyActivityRecord? {
        val record = stored.places[Visibility.PUBLIC]?.activity ?: return null
        return of(record, !hidesStart(record), source, clientId, track)
    }

    /**
     * Whether [record], an activity's repo copy, gives only its day: a hidden start leaves it at its local day's start. An exact start at
     * local midnight reads as a day too, which is never wider than the athlete chose.
     */
    fun hidesStart(record: ActivityRecord): Boolean = record.startedAt == DetailCategory.localMidnight(record.startedAt, record.utcOffset)

    /** [record] at [rkey] in the form [FormyMatch] compares. */
    fun workout(rkey: String, record: FormyActivityRecord): FormyWorkout = FormyWorkout(rkey, record)

    /** Noon UTC on the local date of [localMidnight] (a hidden start's `startedAt`, the local day's start by [utcOffset]). */
    private fun noonOfLocalDay(localMidnight: Instant, utcOffset: Int?): Instant {
        val local = localMidnight + (utcOffset ?: 0).minutes
        val day = 1.days.inWholeSeconds
        return Instant.fromEpochSeconds(local.epochSeconds.floorDiv(day) * day) + 12.hours
    }

    private fun metrics(record: ActivityRecord): Metrics? =
        Metrics(
                avgHeartRate = record.avgHeartRate?.toLong(),
                maxHeartRate = record.maxHeartRate?.toLong(),
                avgPower = record.avgPower?.toLong(),
                maxPower = record.maxPower?.toLong(),
                weightedAvgPower = record.normalizedPower?.toLong(),
                // Ours is one foot's strides on foot, which is for-my.space's cycle: the same number.
                avgCadence = record.avgCadence?.let { FormyValues.decimalString(it.toDouble()) },
                calories = record.calories?.toLong(),
                totalWork = record.work,
            )
            .takeUnless { it == Metrics() }

    private fun sources(source: FormySource): List<Source>? =
        when (source) {
            is FormySource.Imported -> source.sha256?.let { listOf(Source(service = SOURCE_FILE, originalFileSha256 = it)) }
            FormySource.Manual -> listOf(Source(service = SOURCE_MANUAL))
            FormySource.Recorded -> null
        }

    /**
     * [polyline] (already trimmed by the athlete's privacy zones) simplified to at most [MAX_POINTS] points, each piece between [gaps] on
     * its own so a break's ends stay, and the altitude at each kept point from [track], when it has one for every point. Null with no
     * polyline, or one that can't be brought under the limit.
     */
    private fun route(polyline: String?, gaps: List<Int>?, track: List<LocationSample>?): FormyRoute? {
        val points = polyline?.let(TrackMath::decodePolylineOrNull)?.takeIf { it.isNotEmpty() } ?: return null
        val samples = points.map { LocationSample(it.lat, it.lng, null, null, null, Instant.DISTANT_PAST) }
        val breaks = gaps.orEmpty().filter { it in 0 until samples.lastIndex }.distinct().sorted()
        val pieces = (listOf(-1) + breaks + samples.lastIndex).zipWithNext { a, b -> samples.subList(a + 1, b + 1) }
        var tolerance = FIRST_TOLERANCE_M
        var kept: List<LocationSample>
        do {
            kept = pieces.flatMap { TrackMath.simplify(it, tolerance) }
            val stuck = pieces.all { it.size <= 2 }
            tolerance *= 2
        } while (kept.size > MAX_POINTS && !stuck)
        return if (kept.size > MAX_POINTS) null
        else FormyRoute(TrackMath.encodePolyline(kept), altitudes(kept, track)?.let(FormyValues::encodeAltitude))
    }

    /** A projected route: its encoded [polyline] and the [altitude] at each of its points, when known. */
    private data class FormyRoute(val polyline: String, val altitude: String?)

    /** The altitude of the [track] point nearest each of [points], in whole metres; null without a track, or with one lacking altitude. */
    private fun altitudes(points: List<LocationSample>, track: List<LocationSample>?): List<Int>? {
        val withAltitude = track?.filter { it.altitude != null }?.takeIf { it.isNotEmpty() } ?: return null
        val lats = DoubleArray(withAltitude.size) { withAltitude[it].latitude }
        val lons = DoubleArray(withAltitude.size) { withAltitude[it].longitude }
        return points.map { p ->
            // Equirectangular squared distance: only the order matters, and it's cheap enough to compare every track point.
            val scale = cos(p.latitude * PI / HALF_TURN_DEGREES)
            var best = 0
            var bestD = Double.MAX_VALUE
            for (i in lats.indices) {
                val dy = lats[i] - p.latitude
                val dx = (lons[i] - p.longitude) * scale
                val d = dx * dx + dy * dy
                if (d < bestD) {
                    bestD = d
                    best = i
                }
            }
            checkNotNull(withAltitude[best].altitude).roundToInt()
        }
    }
}
