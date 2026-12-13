package io.github.solcott.activitytracker.lexicon.app

// Helpers beside the generated place records (feed.segment, feed.path, feed.diveSite, feed.segmentTrack), and the values the AppView
// derives for them, which no lexicon of theirs states.

/** The sport groups on snow: lift-served, backcountry, nordic and sled. */
val SegmentSportGroup.snow: List<String>
    get() = SNOW

/**
 * The groups whose runs only go down, alpine pistes and sled runs: their direction goes without saying, so nothing calls them one-way or
 * gives them a climb.
 */
val SegmentSportGroup.downhillOnly: List<String>
    get() = DOWNHILL_ONLY

/** The longest a segment of any group may be along its line, in meters. */
val SegmentSportGroup.MAX_METERS: Int
    get() = 50_000

/** The shortest a segment of [group] may be along its line, in meters; rides are longer so a short sprint isn't a segment. */
fun SegmentSportGroup.minMeters(group: String): Int = if (group == SegmentSportGroup.RIDE) MIN_RIDE_METERS else MIN_OTHER_METERS

/** The shortest a segment of [group] and [kind] may be along its line, in meters: a lap track's own minimum, else [minMeters]. */
fun SegmentSportGroup.minMeters(group: String, kind: String?): Int =
    if (SegmentKind.of(kind) == SegmentKind.TRACK) SegmentTracks.MIN_METERS else minMeters(group)

/**
 * The fastest average speed over a segment of [group] that leaderboards rank, in mm/s (segments/segment-leaderboards): 100 km/h for rides,
 * 40 for runs, 30 for hikes, 120 for skiing, alpine and sledding included, 150 for snowmobiling, 300 for motorsports and 25 for paddling. A
 * faster effort stays on its activity but off every board; snowmobile and motor efforts are never ranked, so their caps only drop GPS
 * spikes from the listed efforts and best laps.
 */
fun SegmentSportGroup.maxSpeedMmPerS(group: String): Int =
    when (group) {
        SegmentSportGroup.RIDE -> MAX_RIDE_MM_PER_S
        SegmentSportGroup.RUN -> MAX_RUN_MM_PER_S
        SegmentSportGroup.HIKE -> MAX_HIKE_MM_PER_S
        SegmentSportGroup.SKI,
        SegmentSportGroup.NORDIC,
        SegmentSportGroup.ALPINE,
        SegmentSportGroup.SLED -> MAX_SKI_MM_PER_S
        SegmentSportGroup.SNOWMOBILE -> MAX_SNOWMOBILE_MM_PER_S
        SegmentSportGroup.MOTOR -> MAX_MOTOR_MM_PER_S
        else -> MAX_PADDLE_MM_PER_S
    }

/**
 * How close a track must stay to a segment of [group] and [kind] to pass it (segments/segment-efforts): within [PassTolerance.startM] of
 * its start and [PassTolerance.endM] of its end, and [PassTolerance.corridorM] of its line. An alpine run's are wider, since skiers cross a
 * piste's width; every other segment's, lifts included, are 25, 25 and 30 m.
 */
fun SegmentSportGroup.passTolerance(group: String, kind: String?): PassTolerance =
    if (group == SegmentSportGroup.ALPINE && SegmentKind.of(kind) == SegmentKind.RUN) ALPINE_RUN_TOLERANCE else DEFAULT_TOLERANCE

/** Distances in meters a pass must keep to a segment's start, end and line ([SegmentSportGroup.passTolerance]). */
data class PassTolerance(val startM: Int, val endM: Int, val corridorM: Int)

private val SNOW = with(SegmentSportGroup) { listOf(ALPINE, SKI, NORDIC, SLED) }
private val DOWNHILL_ONLY = with(SegmentSportGroup) { listOf(ALPINE, SLED) }
private const val MIN_RIDE_METERS = 500
private const val MIN_OTHER_METERS = 200
private const val MAX_RIDE_MM_PER_S = 27_778
private const val MAX_RUN_MM_PER_S = 11_111
private const val MAX_HIKE_MM_PER_S = 8_333
private const val MAX_SKI_MM_PER_S = 33_333
private const val MAX_SNOWMOBILE_MM_PER_S = 41_667
private const val MAX_MOTOR_MM_PER_S = 83_333
private const val MAX_PADDLE_MM_PER_S = 6_944
private val DEFAULT_TOLERANCE = PassTolerance(startM = 25, endM = 25, corridorM = 30)
private val ALPINE_RUN_TOLERANCE = PassTolerance(startM = 40, endM = 40, corridorM = 50)

/** [climb] when it is one of the known climbs, else null. */
fun SegmentClimbs.of(climb: String?): String? = climb?.takeIf { it in all }

/** [kind] as the AppView reads it: null as [SegmentKind.RUN], any other value unchanged. */
fun SegmentKind.of(kind: String?): String = kind ?: SegmentKind.RUN

/** Whether [kind] is one the AppView indexes: null or a known kind. */
fun SegmentKind.isKnown(kind: String?): Boolean = of(kind) in all

/**
 * Whether segments of [kind] are ranked: on leaderboards and Mayors boards, marked as PRs and renamed by locals. Runs are; lifts never are
 * (segments/segment-lifts), and tracks only by their type and length ([SegmentTracks.isRanked]), never renamed. The one rule every board,
 * name and screen asks.
 */
fun SegmentKind.isRanked(kind: String?): Boolean = of(kind) == SegmentKind.RUN

/** The known kinds that are [isRanked], for queries. */
val SegmentKind.ranked: List<String>
    get() = RANKED

private val RANKED = SegmentKind.all.filter { SegmentKind.isRanked(it) }

/**
 * Whether efforts on a segment of [group] and [kind] are ranked: on leaderboards and Mayors boards and marked as the athlete's fastest. A
 * lift's never are (segments/segment-lifts), nor a snowmobile segment's (segments/segment-leaderboards). The one rule every board and
 * screen asks.
 */
fun SegmentSportGroup.isRanked(group: String, kind: String?): Boolean = SegmentKind.isRanked(kind) && group !in UNRANKED_GROUPS

/**
 * Whether efforts on a segment of [group] and [kind] are ranked, a track by the AppView's [track] view of it (segments/lap-tracks): what a
 * screen asks of a served segment.
 */
fun SegmentSportGroup.isRanked(group: String, kind: String?, track: TrackView?): Boolean =
    if (SegmentKind.of(kind) == SegmentKind.TRACK) track?.ranked == true && group !in UNRANKED_GROUPS else isRanked(group, kind)

/** The groups whose efforts are never ranked, whatever their kind, for queries. */
val SegmentSportGroup.unranked: List<String>
    get() = UNRANKED_GROUPS

private val UNRANKED_GROUPS = listOf(SegmentSportGroup.SNOWMOBILE, SegmentSportGroup.MOTOR)

/** The rules of lap tracks, segments of kind [SegmentKind.TRACK] (segments/lap-tracks), which no lexicon states. */
object SegmentTracks {
    /** The shortest a track may be round, in meters. */
    const val MIN_METERS = 50

    /** How near a track's line must end to where it starts, in meters. */
    const val CLOSE_METERS = 25

    /** The ranked-track length the AppView uses unless configured otherwise, in meters. */
    const val DEFAULT_RANKED_METERS = 800

    /** The least time on a pump or BMX track, within one piece, that gives an effort, in seconds. */
    const val MIN_TIME_WITHIN_S = 60

    /** The sport group a track of [type] belongs to, or null for an unknown or missing type. */
    fun groupOf(type: String?): String? =
        when (type) {
            TrackType.RUNNING -> SegmentSportGroup.RUN
            TrackType.CYCLING,
            TrackType.PUMP,
            TrackType.BMX -> SegmentSportGroup.RIDE
            TrackType.CIRCUIT -> SegmentSportGroup.MOTOR
            else -> null
        }

    /** Whether a track of [type] may be in [group]: the one pairing the AppView indexes. */
    fun isPaired(type: String?, group: String): Boolean = groupOf(type) == group

    /** Whether a track of [type], [lengthM] round, is ranked when tracks of [rankedMeters] and more are. */
    fun isRanked(type: String?, lengthM: Long, rankedMeters: Int): Boolean =
        (type == TrackType.RUNNING || type == TrackType.CYCLING) && lengthM >= rankedMeters

    /** Whether efforts on a track of [type] count laps; pump and BMX tracks count time on the track only. */
    fun countsLaps(type: String?): Boolean = type != TrackType.PUMP && type != TrackType.BMX

    /** Whether a track's best lap is served: on a ranked track or a circuit, never a short track's. */
    fun showsBestLap(type: String?, ranked: Boolean): Boolean = ranked || type == TrackType.CIRCUIT
}

/** The radius range's lower end, in meters: the lexicon's `minimum` for [DiveSiteRecord.radius]. */
val DiveSiteRecord.Companion.MIN_RADIUS: Int
    get() = 25

/** The radius an athlete's new site starts with, in meters. */
val DiveSiteRecord.Companion.DEFAULT_RADIUS: Int
    get() = 100

/** The radius of a site extracted from OpenStreetMap, in meters. */
val DiveSiteRecord.Companion.OSM_RADIUS: Int
    get() = 150

/** The longest side the importer encodes, in pixels. */
val OfficialPhoto.Companion.MAX_SIDE: Int
    get() = 2000

val OfficialPhoto.Companion.MIME_TYPE: String
    get() = "image/jpeg"

/** The record's blob field, for [SegmentTrackRecord.data]. */
val SegmentTrackRecord.Companion.DATA_FIELD: String
    get() = "data"

val SegmentTrackRecord.Companion.MIME_TYPE: String
    get() = "application/json"

/** The lexicon's `maxLength` for each of [PathRecord.lines]. */
val PathRecord.Companion.MAX_PIECE_CHARS: Int
    get() = 100_000

private val NOT_ACTIVE = setOf(SegmentStatus.PROPOSED, SegmentStatus.DUPLICATE, SegmentStatus.ARCHIVED)

/** [status] as shown, with null or an unknown value as [SegmentStatus.ACTIVE]. */
fun SegmentStatus.of(status: String?): String = status?.takeIf { it in NOT_ACTIVE } ?: ACTIVE

/** Limits of `feed.segment#features` and `feed.path#features` (segments/official-trail-status). */
object OfficialFeatures {
    const val MAX_ON_SEGMENT = SegmentRecord.MAX_FEATURES
    const val MAX_ON_PATH = PathRecord.MAX_FEATURES
    const val MAX_LENGTH = 128
}
