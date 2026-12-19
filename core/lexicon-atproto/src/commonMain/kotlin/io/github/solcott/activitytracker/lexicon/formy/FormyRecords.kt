package io.github.solcott.activitytracker.lexicon.formy

import io.github.solcott.activitytracker.lexicon.graphemeCount

/**
 * Another app's `space.for-my.activity` held to its lexicon (feed/formy-activities). Other apps write these records, so they're untrusted:
 * [sanitize] drops a record that lacks what it requires and drops each other field that breaks its bounds, keeping the rest, as the
 * lexicon's open fields tell readers to.
 */
/** Whether this record gives only its start's day (`startedAtPrecision` `day`), with no time or offset. */
val FormyActivityRecord.isDayPrecision: Boolean
    get() = startedAtPrecision == FormyRecords.DAY

object FormyRecords {
    /** The `startedAtPrecision` of a record that gives only its start's day, with no time or offset. */
    const val DAY = "day"

    /** [record] with every field that breaks the lexicon dropped, or null when its required fields don't hold. */
    fun sanitize(record: FormyActivityRecord): FormyActivityRecord? {
        if (!record.sport.fits(MIN_TOKEN, FormyActivityRecord.MAX_SPORT_LENGTH)) return null
        val day = record.isDayPrecision
        val polyline = record.polyline?.takeIf { it.length <= FormyActivityRecord.MAX_POLYLINE_LENGTH }
        val points = FormyValues.polylinePoints(polyline)
        return record.copy(
            discipline = record.discipline?.takeIf { it.fits(MIN_TOKEN, FormyActivityRecord.MAX_DISCIPLINE_LENGTH) },
            environment = record.environment?.takeIf { it.fits(MIN_TOKEN, FormyActivityRecord.MAX_ENVIRONMENT_LENGTH) },
            startedAtPrecision =
                record.startedAtPrecision?.takeIf { it.fits(MIN_TOKEN, FormyActivityRecord.MAX_STARTED_AT_PRECISION_LENGTH) },
            // Must be omitted for a day-precision start.
            utcOffsetMinutes = record.utcOffsetMinutes?.takeIf { !day && it in UTC_OFFSETS },
            createdWith = record.createdWith?.takeIf { validClientId(it.clientId) },
            title = record.title?.text(FormyActivityRecord.MAX_TITLE_LENGTH, FormyActivityRecord.MAX_TITLE_GRAPHEMES),
            description =
                record.description?.text(FormyActivityRecord.MAX_DESCRIPTION_LENGTH, FormyActivityRecord.MAX_DESCRIPTION_GRAPHEMES),
            location = record.location?.text(FormyActivityRecord.MAX_LOCATION_LENGTH, FormyActivityRecord.MAX_LOCATION_GRAPHEMES),
            distance = record.distance.measure(),
            movingTime = record.movingTime.count(),
            elapsedTime = record.elapsedTime.count(),
            officialTimeMs = record.officialTimeMs.count(),
            elevationGain = record.elevationGain.measure(),
            elevationLoss = record.elevationLoss.measure(),
            avgSpeed = record.avgSpeed.measure(),
            maxSpeed = record.maxSpeed.measure(),
            polyline = polyline.takeIf { points != null },
            altitude =
                record.altitude?.takeIf {
                    it.length <= FormyActivityRecord.MAX_ALTITUDE_LENGTH && FormyValues.altitude(it, points) != null
                },
            poolLength = record.poolLength.measure()?.takeIf { (FormyValues.decimal(it) ?: 0.0) > 0.0 },
            poolLengthUnit = record.poolLengthUnit?.takeIf { it.fits(MIN_TOKEN, FormyActivityRecord.MAX_POOL_LENGTH_UNIT_LENGTH) },
            metrics = record.metrics?.let(::metrics),
            laps = record.laps?.takeIf { it.size <= FormyActivityRecord.MAX_LAPS }?.mapNotNull(::lap),
            sources = record.sources?.takeIf { it.size <= FormyActivityRecord.MAX_SOURCES }?.mapNotNull(::source),
            device = record.device?.let(::device),
            langs = record.langs?.takeIf { it.size <= FormyActivityRecord.MAX_LANGS },
        )
    }

    /** Whether [clientId] can be an OAuth client_id to fetch: an https URL within the lexicon's length. */
    fun validClientId(clientId: String): Boolean =
        clientId.length <= Client.MAX_CLIENT_ID_LENGTH && clientId.startsWith(HTTPS) && clientId.length > HTTPS.length

    private fun metrics(m: Metrics) =
        m.copy(
            avgHeartRate = m.avgHeartRate.count(),
            maxHeartRate = m.maxHeartRate.count(),
            avgPower = m.avgPower.count(),
            maxPower = m.maxPower.count(),
            weightedAvgPower = m.weightedAvgPower.count(),
            avgCadence = m.avgCadence?.takeIf { it.length <= Metrics.MAX_AVG_CADENCE_LENGTH }.measure(),
            calories = m.calories.count(),
            totalWork = m.totalWork.count(),
        )

    private fun lap(lap: Lap): Lap? {
        if (lap.elapsedTimeMs < 0) return null
        return lap.copy(
            startOffsetMs = lap.startOffsetMs.count(),
            movingTimeMs = lap.movingTimeMs.count(),
            distance = lap.distance.measure(),
            elevationGain = lap.elevationGain.measure(),
            lengths = lap.lengths.count(),
            swimStroke = lap.swimStroke?.takeIf { it.fits(MIN_TOKEN, Lap.MAX_SWIM_STROKE_LENGTH) },
            strokes = lap.strokes.count(),
            avgHeartRate = lap.avgHeartRate.count(),
        )
    }

    private fun source(source: Source): Source? {
        if (!source.service.fits(MIN_TOKEN, Source.MAX_SERVICE_LENGTH)) return null
        return source.copy(
            id = source.id?.takeIf { it.length <= Source.MAX_ID_LENGTH },
            sport = source.sport?.takeIf { it.length <= Source.MAX_SPORT_LENGTH },
            originalFileSha256 = source.originalFileSha256?.takeIf { SHA256.matches(it) },
        )
    }

    private fun device(device: Device) =
        device.copy(
            manufacturer = device.manufacturer?.takeIf { it.length <= Device.MAX_MANUFACTURER_LENGTH },
            model = device.model?.takeIf { it.length <= Device.MAX_MODEL_LENGTH },
        )

    private fun String.fits(min: Int, max: Int) = length in min..max

    private fun String.text(maxLength: Int, maxGraphemes: Int): String? = takeIf {
        it.length <= maxLength && graphemeCount(it) <= maxGraphemes
    }

    /** A decimal string measure (metres, m/s, a cadence): kept only when it reads as one and isn't negative. */
    private fun String?.measure(): String? = this?.takeIf { (FormyValues.decimal(it) ?: -1.0) >= 0.0 }

    /** A count or duration the lexicon gives a minimum of 0. */
    private fun Long?.count(): Long? = this?.takeIf { it >= 0 }

    /** The UTC offsets, in minutes, the lexicon allows: -12:00 to +14:00. */
    val UTC_OFFSETS: LongRange = MIN_UTC_OFFSET_MINUTES..FormyActivityRecord.MAX_UTC_OFFSET_MINUTES.toLong()

    private const val MIN_TOKEN = 1
    private const val MIN_UTC_OFFSET_MINUTES = -720L
    private const val HTTPS = "https://"
    private val SHA256 = Regex("[0-9a-f]{64}")
}
