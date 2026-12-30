package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.activityfile.ImportedActivity
import io.github.solcott.activitytracker.activityfile.ImportedDevice
import io.github.solcott.activitytracker.activityfile.ImportedDevices
import io.github.solcott.activitytracker.activityfile.ImportedDive
import io.github.solcott.activitytracker.activityfile.StreamBuilder
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitFactors.MM_PER_M
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityMedia
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivitySensor
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.CragPick
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.DeviceConnection
import io.github.solcott.activitytracker.lexicon.app.FacetedText
import io.github.solcott.activitytracker.lexicon.app.Lap
import io.github.solcott.activitytracker.lexicon.app.MIN_UTC_OFFSET
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.TrainingLoad
import io.github.solcott.activitytracker.lexicon.app.VenuePick
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.ZoneSnapshot
import io.github.solcott.activitytracker.lexicon.app.channels
import io.github.solcott.activitytracker.lexicon.app.heldCategories
import io.github.solcott.activitytracker.lexicon.app.isEmpty
import io.github.solcott.activitytracker.lexicon.app.publishedText
import io.github.solcott.activitytracker.lexicon.app.publishedTitle
import io.github.solcott.activitytracker.location.Gpx
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.ReadingChannel
import io.github.solcott.activitytracker.location.RecordingResult
import io.github.solcott.activitytracker.location.SensorDevice
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt

/** An activity ready to publish, from a GPS recording, an imported file or manual entry. */
data class ActivityDraft(
    val type: ActivityType,
    val title: String?,
    val description: String?,
    val startedAt: Instant,
    val elapsed: Duration,
    val movingSeconds: Long? = null,
    val distanceMeters: Double? = null,
    val elevationGainMeters: Double? = null,
    val maxSpeedMps: Double? = null,
    val avgTemperatureCelsius: Double? = null,
    val avgHeartRate: Int? = null,
    val maxHeartRate: Int? = null,
    /** Recording device, e.g. "Garmin fenix7". */
    val device: String? = null,
    /** Paired with [device]; public, so make and model only. */
    val sensors: List<ActivitySensor> = emptyList(),
    /**
     * The GPS points, full resolution. Never published as they are: `ActivityRepository` trims them by the athlete's privacy zones for the
     * record's polyline, and the track keeps them only in the `self` space ([gpx]).
     */
    val route: List<LocationSample> = emptyList(),
    val gpx: ByteArray? = null,
    /**
     * A trackless dive's surface fixes (its entry, then its exit), kept in [gpx] and matched to dive sites through its segment track
     * (sites/site-visits); empty for anything with a [route].
     */
    val surfaceFixes: List<LocationSample> = emptyList(),
    /** Per-sample data for charts, published as the activity's streams record. */
    val streams: ActivityStreamData? = null,
    /** Who may see the activity: a [Visibility] value, which decides where it's stored. */
    val visibility: String = Visibility.PUBLIC,
    /**
     * Who may see each [DetailCategory] of it, by token: [Visibility] values, each capped at [visibility] once published ([tiers]). A
     * category left out is at [visibility].
     */
    val categories: Map<String, String> = emptyMap(),
    /** The athlete's zones for this activity, kept with [streams]. */
    val heartRateZones: ZoneSnapshot? = null,
    val powerZones: ZoneSnapshot? = null,
    /** A dive's summary, from its computer or typed by its athlete (feed/dive-editor). */
    val dive: ActivityDive? = null,
    /** Photos to upload with it, in order. */
    val photos: List<NewPhoto> = emptyList(),
    val elevationLossMeters: Double? = null,
    /** Revolutions per minute, or on foot one foot's strides per minute, as files record it (apps show twice it as steps). */
    val avgCadence: Int? = null,
    val maxCadence: Int? = null,
    val avgPowerWatts: Int? = null,
    val maxPowerWatts: Int? = null,
    val normalizedPowerWatts: Int? = null,
    val workJoules: Double? = null,
    /** Kilocalories. */
    val calories: Int? = null,
    val frontShifts: Int? = null,
    val rearShifts: Int? = null,
    /** Garmin's mountain bike dynamics. */
    val jumps: Int? = null,
    val grit: Double? = null,
    val flow: Double? = null,
    /** The recording device's training load, kept with the zones (it reveals thresholds), never on the record. */
    val trainingLoad: TrainingLoad? = null,
    /** The file it was imported from, kept as is in the `self` space ([ActivitySourceStore]); null for a recording or a manual entry. */
    val source: DraftSource? = null,
    /** The file's devices and their serial numbers, kept privately in the `self` space ([ActivityDevicesStore]); null for none. */
    val devices: ImportedDevices? = null,
    /** A pool swim's pool length, in centimeters. */
    val poolLengthCentimeters: Int? = null,
    /** How many lengths were swum, typed by hand; lengths in the [streams] are counted instead. */
    val lengthCount: Int? = null,
    /** The device's cycle count: steps, strokes or pushes by sport ([ActivityRecord.cycles]). */
    val cycles: Int? = null,
    val avgStrokeDistanceCentimeters: Int? = null,
    /** The UTC offset where the activity started, in minutes east of UTC. */
    val utcOffsetMinutes: Int? = null,
    /** The athlete's gear used, by canonical [io.github.solcott.activitytracker.lexicon.app.GearItemRecord] URI, in their order. */
    val gear: List<AtUri> = emptyList(),
    /** The batch import it's saved from ([ActivityRecord.importBatch]), shared by the whole save; null for one saved on its own. */
    val importBatch: String? = null,
    /** Another athlete's activity this one copies, accepted from their invite ([ActivityRecord.copyOf], feed/activity-invites). */
    val copyOf: AtUri? = null,
    /** What the athlete chose to show on its feed card ([ActivityRecord.cardPreview], feed/feed-cards); null chooses by what it has. */
    val cardPreview: String? = null,
    /** Kept off every club feed ([ActivityRecord.clubsHidden], clubs/club-feed); a new one starts from the athlete's default. */
    val clubsHidden: Boolean = false,
    /**
     * The record key to save it under, chosen ahead so saving it again rewrites the same records (a batch save resumed, feed/batch-import);
     * null for a new one.
     */
    val rkey: String? = null,
    /** The people and places the athlete's [description] mentions (feed/mentions), by its UTF-8 bytes: true of that text alone. */
    val descriptionFacets: List<RichTextFacet>? = null,
    /** The crag the athlete picked for a climb (sites/crags), by its site's URI; a Map category field. Null for no pick. */
    val crag: AtUri? = null,
    /** The venue the athlete picked for an indoor session (sites/venues), by its site's URI; a Map category field. Null for no pick. */
    val venue: AtUri? = null,
    /**
     * An outdoor climb's ticks in the order climbed (climbing/route-ticks); a Ticks category field. A route just added has a blank CID
     * ([TicksChange.PENDING_ROUTE_CID]) until it's sent, which `ActivityRepository` never queues in the record.
     */
    val ticks: List<Tick> = emptyList(),
) {
    /**
     * This draft with what the athlete wrote about it: [description] with its mentions, [photos], and for a dive its [diveSite] (blank
     * clears the logbook's; null leaves the dive as it is).
     */
    fun withDetails(description: FacetedText?, diveSite: String?, photos: List<NewPhoto>): ActivityDraft =
        copy(
            description = description?.text,
            descriptionFacets = description?.facets,
            photos = photos,
            dive = if (diveSite == null) dive else dive.withSite(diveSite),
        )

    /** This draft shown to [choice]'s viewers: the activity at its visibility, each category capped at it. */
    fun withVisibility(choice: VisibilityChoice): ActivityDraft =
        choice.capped().let { copy(visibility = it.activity, categories = it.details) }

    /** This draft at [visibility] (a combined activity's, which its members share), its categories capped at it. */
    fun atVisibility(visibility: String): ActivityDraft =
        copy(visibility = visibility, categories = DetailCategory.tiers(visibility, tiers))

    /** Every category's visibility as published: never wider than the activity. */
    val tiers: Map<String, String>
        get() = DetailCategory.tiers(visibility, categories)

    /**
     * The categories this draft has data in, as [DetailCategory.currentTiers] will see them once published: Start time, each summary
     * field's category, Map when it has a [route] (its polyline is built at publish), and its streams' channel and lap and leg categories.
     */
    fun heldCategories(): Set<String> {
        val record = toRecord(createdAt = startedAt)
        return buildSet {
            add(DetailCategory.START_TIME)
            DetailCategory.SUMMARY_FIELDS.filter { it.isSet(record) }.forEach { add(it.category) }
            if (route.isNotEmpty()) add(DetailCategory.MAP)
            streams?.let { addAll(it.heldCategories()) }
        }
    }

    /** Whether its streams have running form ([DetailCategory.RUNNING_FORM_CHANNELS]), beyond cadence itself. */
    val hasRunningForm: Boolean
        get() = streams?.channels.orEmpty().any { it in DetailCategory.RUNNING_FORM_CHANNELS }

    /** The record, holding [media] ([photos] once uploaded) and [polyline] ([route] as trimmed for it, with its breaks). */
    fun toRecord(createdAt: Instant, media: List<ActivityMedia> = emptyList(), polyline: SegmentedPolyline? = null): ActivityRecord {
        val written = publishedText(description, descriptionFacets, ActivityRecord.MAX_DESCRIPTION_GRAPHEMES)
        return CardPreviewData.summarized(
            ActivityRecord(
                sport = type.sport,
                subSport = type.subSport,
                title = ActivityRecord.publishedTitle(title),
                description = written?.text,
                descriptionFacets = written?.facets,
                startedAt = startedAt,
                elapsedTime = elapsed.inWholeSeconds,
                movingTime = movingSeconds,
                distance = distanceMeters?.roundToLong(),
                elevationGain = elevationGainMeters?.roundToLong(),
                avgSpeed = UnitConversions.averageSpeed(distanceMeters, movingSeconds ?: elapsed.inWholeSeconds),
                maxSpeed = maxSpeedMps?.let { (it * MM_PER_M).roundToLong() },
                avgTemperature = avgTemperatureCelsius?.let { (it * TENTHS_PER_DEGREE).roundToLong() },
                avgHeartRate = avgHeartRate,
                maxHeartRate = maxHeartRate,
                polyline = polyline?.polyline,
                polylineGaps = polyline?.gaps,
                device = device,
                sensors = sensors.take(ActivityRecord.MAX_SENSORS).ifEmpty { null },
                dive = dive,
                media = media.take(ActivityRecord.MAX_MEDIA).ifEmpty { null },
                createdAt = createdAt,
                elevationLoss = elevationLossMeters?.roundToLong()?.coerceAtLeast(0),
                avgCadence = avgCadence,
                maxCadence = maxCadence,
                avgPower = avgPowerWatts,
                maxPower = maxPowerWatts,
                normalizedPower = normalizedPowerWatts,
                work = workJoules?.let { (it / J_PER_KJ).roundToLong() },
                calories = calories,
                frontShifts = frontShifts,
                rearShifts = rearShifts,
                jumps = jumps,
                grit = grit?.let { (it * TENTHS).roundToInt().coerceAtLeast(0) },
                flow = flow?.let { (it * TENTHS).roundToInt().coerceAtLeast(0) },
                poolLength = poolLengthCentimeters,
                lengthCount = lengthCount,
                cycles = cycles,
                avgStrokeDistance = avgStrokeDistanceCentimeters,
                utcOffset = utcOffsetMinutes?.takeIf { it in ActivityRecord.MIN_UTC_OFFSET..ActivityRecord.MAX_UTC_OFFSET },
                gear = gear.distinct().take(ActivityRecord.MAX_GEAR).ifEmpty { null },
                importBatch = importBatch,
                copyOf = copyOf,
                bestEfforts = BestEfforts.of(streams),
                cardPreview = cardPreview,
                clubsHidden = clubsHidden.takeIf { it },
                crag = crag?.let { CragPick(site = it) },
                venue = venue?.let { VenuePick(site = it) },
                ticks = ticks.take(ActivityRecord.MAX_TICKS).ifEmpty { null },
            ),
            streams,
        )
    }

    // Generated equals/hashCode compare arrays by identity; compare gpx by content instead.
    private fun fieldsExceptGpx(): List<Any?> =
        listOf(
            type,
            title,
            description,
            descriptionFacets,
            startedAt,
            elapsed,
            movingSeconds,
            distanceMeters,
            elevationGainMeters,
            maxSpeedMps,
            avgTemperatureCelsius,
            avgHeartRate,
            maxHeartRate,
            device,
            sensors,
            route,
            streams,
            visibility,
            categories,
            heartRateZones,
            powerZones,
            dive,
            photos,
            elevationLossMeters,
            avgCadence,
            maxCadence,
            avgPowerWatts,
            maxPowerWatts,
            normalizedPowerWatts,
            workJoules,
            calories,
            frontShifts,
            rearShifts,
            jumps,
            grit,
            flow,
            trainingLoad,
            poolLengthCentimeters,
            lengthCount,
            cycles,
            avgStrokeDistanceCentimeters,
            utcOffsetMinutes,
            gear,
            importBatch,
            copyOf,
            cardPreview,
            clubsHidden,
            crag,
            venue,
            ticks,
        )

    override fun equals(other: Any?): Boolean =
        this === other || other is ActivityDraft && fieldsExceptGpx() == other.fieldsExceptGpx() && gpx.contentEquals(other.gpx)

    override fun hashCode(): Int = 31 * fieldsExceptGpx().hashCode() + gpx.contentHashCode()

    companion object {
        /** Lexicon speeds are integer mm/s. */

        /** Lexicon temperatures are integer tenths of a degree Celsius. */
        private const val TENTHS_PER_DEGREE = 10
        private const val TENTHS = 10
        private const val HUNDREDTHS = 100
        private const val J_PER_KJ = 1000.0
        private const val MILLIS_PER_SECOND = 1000L

        /** The categories a GPS recording ([fromRecording]) has data in, offered before it has any: its start, its map and its speed. */
        val RECORDED_CATEGORIES: List<String> = listOf(DetailCategory.START_TIME, DetailCategory.SPEED, DetailCategory.MAP)

        /**
         * A recording in the app; its UTC offset is [zone]'s (this device's) at the start, and its device the app ([inAppRecorderName]).
         */
        fun fromRecording(
            result: RecordingResult,
            type: ActivityType,
            title: String?,
            zone: TimeZone = TimeZones.device(),
        ): ActivityDraft {
            val state = result.state
            val samples = result.samples
            val startedAt = state.startedAt ?: result.endedAt
            return ActivityDraft(
                type = type,
                title = title,
                description = null,
                startedAt = startedAt,
                utcOffsetMinutes = zone.offsetAt(startedAt).totalSeconds / SECONDS_PER_MINUTE,
                elapsed = state.activeBeforeSegment,
                movingSeconds = state.movingSeconds,
                distanceMeters = state.distanceMeters,
                elevationGainMeters = state.elevationGainMeters,
                maxSpeedMps = state.maxSpeedMps,
                route = samples,
                gpx = gpxOf(samples, title, type.sport),
                streams =
                    StreamBuilder.fromRecording(samples, result.readings, startedAt)?.let {
                        it.copy(laps = recordedLaps(result, startedAt))
                    },
                device = inAppRecorderName,
                avgHeartRate = state.heart.average,
                maxHeartRate = state.heart.max,
                sensors = result.sensors.map { ActivitySensor(it.kind.fileKind.token, manufacturer = it.manufacturer, model = it.model) },
                devices = recordedDevices(result.sensors),
            )
        }

        /** The laps the athlete marked while recording, as the streams keep them; null while it was one lap. */
        private fun recordedLaps(result: RecordingResult, startedAt: Instant): List<Lap>? {
            if (result.state.laps.isEmpty()) return null
            val heart = result.readings.filter { it.channel == ReadingChannel.HeartRate }
            val totals = result.state.lapTotals(result.endedAt)
            return totals.mapIndexed { index, lap ->
                val moving = (lap.movingMillis / MILLIS_PER_SECOND).toInt()
                val end = totals.getOrNull(index + 1)?.startedAt ?: result.endedAt
                val lapHeart = heart.filter { it.at >= lap.startedAt && it.at < end }.map { it.value }
                Lap(
                    start = (lap.startedAt - startedAt).inWholeSeconds.toInt(),
                    elapsed = lap.active.inWholeSeconds.toInt(),
                    moving = moving,
                    distance = lap.distanceMeters.roundToInt(),
                    avgSpeed = if (moving > 0) (lap.distanceMeters * MILLIS_PER_SECOND / moving).roundToInt() else null,
                    avgHeartRate = lapHeart.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
                    maxHeartRate = lapHeart.maxOrNull(),
                )
            }
        }

        /** The sensors a recording used, as an import's devices: what's stored and what gear links match (gear/gear-sensors). */
        fun recordedDevices(sensors: List<SensorDevice>): ImportedDevices? =
            sensors.takeIf { it.isNotEmpty() }?.let { used -> ImportedDevices(used.map(::recordedDevice)) }

        /**
         * A sensor used while recording, as an activity's private device (feed/activity-devices): a sensor over Bluetooth Low Energy with
         * what it reported. The phone itself gets no recorder entry.
         */
        private fun recordedDevice(device: SensorDevice) =
            ImportedDevice(
                recorder = false,
                kind = device.kind.fileKind,
                manufacturer = device.manufacturer,
                model = device.model ?: device.name,
                serialNumber = device.serialNumber,
                connection = DeviceConnection.BLUETOOTH_LOW_ENERGY,
                softwareVersion = device.firmware,
                batteryPercent = device.batteryPercent,
            )

        /** A recorded sensor's kind as a file's ([io.github.solcott.activitytracker.activityfile.SensorKind]), which devices use. */
        private val io.github.solcott.activitytracker.location.SensorKind.fileKind
            get() =
                when (this) {
                    io.github.solcott.activitytracker.location.SensorKind.HeartRate ->
                        io.github.solcott.activitytracker.activityfile.SensorKind.HeartRate
                }

        /**
         * An activity read from a file. Its track is published as GPX, like a recorded one; a dive with no GPS track gets one from where it
         * went in and came out (or its logbook site), timed at its start and end, which stays in the track and makes no polyline. Its
         * description starts from the file's notes, for the athlete to keep or change.
         */
        fun fromImport(
            imported: ImportedActivity,
            type: ActivityType,
            title: String?,
        ): ActivityDraft {
            val diveFixes = if (imported.samples.isEmpty()) imported.dive?.let { diveFixes(it, imported) }.orEmpty() else emptyList()
            return ActivityDraft(
                type = type,
                title = title,
                description = imported.description,
                startedAt = imported.startedAt,
                elapsed = imported.elapsed,
                movingSeconds = imported.movingSeconds,
                distanceMeters = imported.distanceMeters,
                elevationGainMeters = imported.elevationGainMeters,
                maxSpeedMps = imported.maxSpeedMps,
                avgTemperatureCelsius = imported.avgTemperatureCelsius,
                avgHeartRate = imported.avgHeartRate,
                maxHeartRate = imported.maxHeartRate,
                device = imported.device,
                sensors = imported.sensors.map { ActivitySensor(it.kind.token, manufacturer = it.manufacturer, model = it.model) },
                devices = imported.devices,
                route = imported.samples,
                gpx = gpxOf(imported.samples.ifEmpty { diveFixes }, title, type.sport),
                surfaceFixes = diveFixes,
                streams = imported.streams,
                dive = imported.dive?.let(DiveSummary::of),
                elevationLossMeters = imported.elevationLossMeters,
                avgCadence = imported.avgCadence,
                maxCadence = imported.maxCadence,
                avgPowerWatts = imported.power?.avgWatts,
                maxPowerWatts = imported.power?.maxWatts,
                normalizedPowerWatts = imported.power?.normalizedWatts,
                workJoules = imported.power?.workJoules,
                calories = imported.calories,
                frontShifts = imported.shifting?.frontShifts,
                rearShifts = imported.shifting?.rearShifts,
                jumps = imported.mtb?.jumps,
                grit = imported.mtb?.grit,
                flow = imported.mtb?.flow,
                trainingLoad = trainingLoadOf(imported),
                poolLengthCentimeters = imported.poolLengthCentimeters,
                cycles = imported.cycles,
                avgStrokeDistanceCentimeters = imported.avgStrokeDistanceCentimeters,
                utcOffsetMinutes = imported.utcOffsetMinutes,
            )
        }

        /** The device's FTP, IF, TSS, training effect, exercise load, stamina and sweat loss, and the file's HRV, or null without any. */
        private fun trainingLoadOf(imported: ImportedActivity): TrainingLoad? =
            TrainingLoad(
                    ftp = imported.power?.ftpWatts?.takeIf { it > 0 },
                    intensityFactor = imported.power?.intensityFactor?.let { (it * HUNDREDTHS).roundToInt() }?.takeIf { it > 0 },
                    trainingStressScore = imported.power?.trainingStressScore?.let { (it * TENTHS).roundToInt() }?.takeIf { it > 0 },
                    aerobicTrainingEffect = imported.aerobicTrainingEffect?.let { (it * TENTHS).roundToInt() },
                    anaerobicTrainingEffect = imported.anaerobicTrainingEffect?.let { (it * TENTHS).roundToInt() },
                    exerciseLoad = imported.physiology?.exerciseLoad,
                    staminaStart = imported.physiology?.staminaStart,
                    staminaEnd = imported.physiology?.staminaEnd,
                    staminaMin = imported.physiology?.staminaMin,
                    sweatLoss = imported.physiology?.sweatLossMl,
                    hrvRmssd = imported.hrvRmssd?.takeIf { it > 0 },
                )
                .takeUnless { it.isEmpty }

        /**
         * A trackless dive's surface fixes: its entry at the start and its exit at the end. A logbook's site position comes through as its
         * entry, so it's one point.
         */
        private fun diveFixes(dive: ImportedDive, imported: ImportedActivity): List<LocationSample> =
            listOfNotNull(
                dive.header.entry?.let { LocationSample(it.latitude, it.longitude, null, null, null, imported.startedAt) },
                dive.header.exit?.let {
                    LocationSample(it.latitude, it.longitude, null, null, null, imported.startedAt + imported.elapsed)
                },
            )

        /**
         * The polyline for a single activity's track: broken where positions were recorded far apart ([RouteBreaks]), each piece
         * simplified, then encoded. Null below two points. Untrimmed: only the athlete's own screens draw it as it is; records get
         * `RouteTrim.polylineOf`.
         */
        fun polylineOf(samples: List<LocationSample>): SegmentedPolyline? = SegmentedPolyline.of(RouteBreaks.segments(samples))

        internal fun gpxOf(samples: List<LocationSample>, title: String?, sport: String): ByteArray? =
            samples.takeIf { it.isNotEmpty() }?.let { Gpx.write(title ?: sport, sport, it).encodeToByteArray() }
    }
}
