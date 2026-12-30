package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.activityfile.ExportActivity
import io.github.solcott.activitytracker.activityfile.ExportPoints
import io.github.solcott.activitytracker.activityfile.ExportTotals
import io.github.solcott.activitytracker.activityfile.FitWriter
import io.github.solcott.activitytracker.activityfile.GpxWriter
import io.github.solcott.activitytracker.activityfile.TcxSport
import io.github.solcott.activitytracker.activityfile.TcxWriter
import io.github.solcott.activitytracker.activityfile.UddfWriter
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.sport.SportCatalog
import io.github.solcott.activitytracker.data.sport.SportCategory
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.SourceFormat
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TrainingLoad
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.location.LocationSample
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.FixedOffsetTimeZone
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonObject

/** The activity still has writes in the outbox, so a file built now would miss what's queued. */
class NotSentYetException : IllegalStateException("The activity can be exported once it's sent")

/** The track or streams couldn't be read, so the file would be thinner than what's stored. */
class ExportUnreadableException(cause: Throwable? = null) : IllegalStateException("Couldn't read the activity's track or streams", cause)

/**
 * Rebuilds the signed-in athlete's own activity as a GPX, TCX, FIT or (for a dive) UDDF file from its record, its streams (from the
 * AppView, as charts read them) and its full track (from the `self` space, untrimmed by privacy zones: it's the athlete's own data), or
 * hands back the file it was imported from ([original]).
 */
@SingleIn(SessionScope::class)
@Inject
class ActivityExporter(
    private val db: AppDatabase,
    private val clients: SessionClients,
    private val tracks: ActivityTrackStore,
    private val sources: ActivitySourceStore,
    private val activityViews: ActivityViews,
) {
    /**
     * Builds [view] as [format], reading its track and streams fresh. Throws [NotSentYetException] while its record, streams or track wait
     * in the outbox, and [ExportUnreadableException] when either can't be read or [format] has nothing to write.
     */
    suspend fun export(view: ActivityView, format: ExportFormat): ExportedFile {
        requireSent(view)
        val track = readTrack(view)?.on(view.effectiveRecord())
        val streams = readStreams(view)
        if (format !in formats(track, streams != null, view.effectiveRecord())) throw ExportUnreadableException()
        // Every category, whatever its visibility: the owner's own view has every tier's details.
        return build(view.effectiveRecord(), zoneOf(view.record), format, track, streams?.data, streams?.trainingLoad)
    }

    /**
     * [stored] (the athlete's activity as their PDS holds it, every tier's details and streams merged) rebuilt as FIT with its full
     * [recorded] track, for a data export (auth/data-export); null when there's nothing to write (no track, no streams) or no record. Reads
     * nothing: the training load, which only the AppView serves, is left out.
     */
    suspend fun rebuiltFit(stored: StoredActivity, recorded: RecordedTrack?): ExportedFile? {
        val record = stored.full ?: return null
        val track = recorded?.on(record)
        val data = stored.data
        val fits = ExportFormat.FIT in formats(track, data != null, record)
        return if (fits) build(record, zoneOf(record), ExportFormat.FIT, track, data, trainingLoad = null) else null
    }

    /**
     * [view]'s original file, byte for byte as imported, under its name as picked (a logbook dive's is the whole logbook). Throws
     * [NotSentYetException] while the file waits in the outbox, and [ExportUnreadableException] when it can't be read or there's none.
     */
    suspend fun original(view: ActivityView): ExportedFile {
        val info = sentOriginal(view)
        val bytes = runSuspendCatching { sources.read(view.uri) }.getOrElse { throw ExportUnreadableException(it) }
        val name = info.fileName.replace(INVALID_FILE_NAME_CHARS, "_").ifBlank { "activity" }
        return ExportedFile(name, originalMimeType(info.format, bytes), bytes)
    }

    /** [view]'s original file once it's sent; throws as [original] does when it isn't, or there's none. */
    private suspend fun sentOriginal(view: ActivityView): SourceInfo {
        val info = runSuspendCatching { sources.info(view.uri) }.getOrNull() ?: throw ExportUnreadableException()
        if (info.queued) throw NotSentYetException()
        return info
    }

    /** [view]'s original file, stored or queued; null for none, and when it can't be read (offline, say), as charts are. */
    suspend fun originalInfo(view: ActivityView): SourceInfo? = runSuspendCatching { sources.info(view.uri) }.getOrNull()

    private suspend fun requireSent(view: ActivityView) {
        val rkey = requireNotNull(view.uri.rkey)
        if (db.outbox().pending(clients.did.value, rkey).any { it.collection in EXPORTED_COLLECTIONS }) {
            throw NotSentYetException()
        }
    }

    /** The streams and, as the owner may see the zones record, the training load stored with the zones. */
    private suspend fun readStreams(view: ActivityView): GetActivityStreams.Output? = runSuspendCatching {
        activityViews.streams(view.uri)
    }
        .getOrElse { throw ExportUnreadableException(it) }

    // `read` says null both for no track and for one it couldn't read, so a null asks whether there's one to read.
    private suspend fun readTrack(view: ActivityView): RecordedTrack? {
        tracks.read(view.uri)?.let {
            return it
        }
        val has = runSuspendCatching { tracks.has(view.uri) }.getOrElse { throw ExportUnreadableException(it) }
        if (has) throw ExportUnreadableException()
        return null
    }

    @Suppress("InjectDispatcher", "LongParameterList") // CPU-bound, as charts are; and the activity, then what's written of it.
    private suspend fun build(
        record: ActivityRecord,
        zone: TimeZone,
        format: ExportFormat,
        track: List<LocationSample>?,
        streams: ActivityStreamData?,
        trainingLoad: TrainingLoad?,
    ): ExportedFile =
        withContext(Dispatchers.Default) {
            val activity =
                ExportActivity(
                    name = displayName(record),
                    sport = record.sport,
                    tcxSport = tcxSport(record.sport),
                    startedAt = record.startedAt,
                    elapsed = record.elapsedTime.seconds,
                    moving = record.movingTime?.seconds,
                    distanceMeters = record.distance?.toDouble(),
                    avgHeartRate = record.avgHeartRate,
                    maxHeartRate = record.maxHeartRate,
                    isDive = record.sport == Sport.DIVE,
                    points = ExportPoints.join(record.startedAt, track, streams),
                    subSport = record.subSport,
                    elevationGainMeters = record.elevationGain?.toDouble(),
                    avgSpeedMps = record.avgSpeed?.div(MILLI),
                    maxSpeedMps = record.maxSpeed?.div(MILLI),
                    avgTemperatureCelsius = record.avgTemperature?.div(DECI),
                    gearChanges = streams?.gears.orEmpty(),
                    dive = record.dive,
                    gasSwitches = DiveCorrections.switched(streams?.gasSwitches.orEmpty(), record.dive),
                    diveAlerts = streams?.diveAlerts.orEmpty(),
                    laps = streams?.laps.orEmpty(),
                    totals = ExportTotals.of(record),
                    trainingLoad = trainingLoad,
                    device = record.device,
                    lengths = streams?.lengths.orEmpty(),
                    sets = streams?.sets.orEmpty(),
                    legs = streams?.legs.orEmpty(),
                    poolLengthCentimeters = record.poolLength,
                )
            val bytes =
                when (format) {
                    ExportFormat.GPX -> GpxWriter.write(activity).encodeToByteArray()
                    ExportFormat.TCX -> TcxWriter.write(activity).encodeToByteArray()
                    ExportFormat.FIT -> FitWriter.write(activity, zone)
                    ExportFormat.UDDF -> UddfWriter.write(activity, zone).encodeToByteArray()
                }
            ExportedFile(fileName(record, format, zone), format.mimeType, bytes)
        }

    companion object {
        private val EXPORTED_COLLECTIONS =
            setOf(Nsid.FEED_ACTIVITY, Nsid.FEED_ACTIVITY_DETAILS, Nsid.FEED_ACTIVITY_STREAMS, Nsid.FEED_ACTIVITY_TRACK)
        private val INVALID_FILE_NAME_CHARS = Regex("""[/\\:*?"<>|\u0000-\u001F]""")
        private const val MAX_NAME_LENGTH = 80
        private const val MILLI = 1000.0
        private const val DECI = 10.0
        private const val GZIP_MAGIC_0 = 0x1f.toByte()
        private const val GZIP_MAGIC_1 = 0x8b.toByte()

        /**
         * What [track], streams and [record] allow: GPX needs a track of two points or more, TCX and FIT a track or streams, and UDDF the
         * same on a dive only. A dive with neither that says more than its site ([hasSummary]) has UDDF and FIT, which can hold a dive's
         * summary with no profile; TCX could say only how long it was.
         */
        fun formats(track: List<LocationSample>?, hasStreams: Boolean, record: ActivityRecord): Set<ExportFormat> = buildSet {
            val isDive = record.sport == Sport.DIVE
            if ((track?.size ?: 0) >= 2) add(ExportFormat.GPX)
            if (!track.isNullOrEmpty() || hasStreams) {
                add(ExportFormat.TCX)
                add(ExportFormat.FIT)
                if (isDive) add(ExportFormat.UDDF)
            } else if (isDive && record.dive.hasSummary()) {
                add(ExportFormat.FIT)
                add(ExportFormat.UDDF)
            }
        }

        /** The dive holds a figure, a gas or a tank, not only its site. */
        private fun ActivityDive?.hasSummary(): Boolean =
            this != null && copy(site = null, unknownFields = JsonObject(emptyMap())) != ActivityDive()

        /**
         * A FIT, GPX, TCX or UDDF original has its export's type, the other XML logs `application/xml`, and one that came gzipped gzip's.
         */
        fun originalMimeType(format: String, bytes: ByteArray): String =
            when {
                bytes.size >= 2 && bytes[0] == GZIP_MAGIC_0 && bytes[1] == GZIP_MAGIC_1 -> "application/gzip"
                format == SourceFormat.FIT -> ExportFormat.FIT.mimeType
                format == SourceFormat.GPX -> ExportFormat.GPX.mimeType
                format == SourceFormat.TCX -> ExportFormat.TCX.mimeType
                format == SourceFormat.UDDF -> ExportFormat.UDDF.mimeType
                format == SourceFormat.SHEARWATER || format == SourceFormat.SUBSURFACE -> "application/xml"
                else -> "application/octet-stream"
            }

        /** TCX knows only running and biking; everything else is `Other`. */
        fun tcxSport(sport: String): TcxSport =
            when (SportCatalog.info(sport)?.category) {
                SportCategory.Running -> TcxSport.Running
                SportCategory.Cycling -> TcxSport.Biking
                else -> TcxSport.Other
            }

        /**
         * The title, or the sport's name, and the local start date, e.g. `Morning Run 2026-10-15.gpx`, without characters any platform
         * refuses in a file name.
         */
        /** Where the activity's clock was: its stored UTC offset as a fixed zone, else this device's zone. */
        fun zoneOf(record: ActivityRecord): TimeZone =
            record.utcOffset?.let { FixedOffsetTimeZone(UtcOffset(seconds = it * SECONDS_PER_MINUTE)) } ?: TimeZone.currentSystemDefault()

        fun fileName(view: ActivityView, format: ExportFormat, zone: TimeZone): String = fileName(view.record, format, zone)

        fun fileName(record: ActivityRecord, format: ExportFormat, zone: TimeZone): String {
            val date = record.startedAt.toLocalDateTime(zone).date
            return "${safeName(displayName(record)).ifEmpty { format.name }} $date.${format.extension}"
        }

        /** [name] without characters any platform refuses in a file name, trimmed and capped in length. */
        fun safeName(name: String): String = name.replace(INVALID_FILE_NAME_CHARS, "_").trim().trimEnd('.').take(MAX_NAME_LENGTH).trim()

        /** The activity's title, else its sport's token spelt as words ("xcSki" → "Xc ski"); the data layer has no localized names. */
        fun displayName(record: ActivityRecord): String =
            record.title?.takeIf { it.isNotBlank() }
                ?: record.sport
                    .replace(Regex("([a-z])([A-Z])")) { "${it.groupValues[1]} ${it.groupValues[2].lowercase()}" }
                    .replaceFirstChar { it.uppercase() }
    }
}
