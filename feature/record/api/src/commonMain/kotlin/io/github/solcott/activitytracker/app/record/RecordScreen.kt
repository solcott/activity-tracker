package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.PublishesNew
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.SignInAgainNotice
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.detail.ZoneRow
import io.github.solcott.activitytracker.app.edit.ActivityDetailsFields
import io.github.solcott.activitytracker.app.edit.ActivityFormTexts
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.sensors.SensorsSheet
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.GpsSignal
import io.github.solcott.activitytracker.location.RecordingState
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.time.Duration
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@CircuitSerializable(SessionScope::class) data object RecordScreen : Screen

/**
 * Where a recording is (record/record-screen-layout): one screen with a phase, the map and its sheet showing what each needs. [Ready]
 * before Start; [Recording] and [Paused]; [Finishing], the sheet asking Save ride, Keep going or Discard over a recording that goes on
 * underneath; and [Save], the Save step's activity form over the paused recording, whose back returns to [Finishing].
 */
enum class RecordPhase {
    Ready,
    Recording,
    Paused,
    Finishing,
    Save,
}

/** A figure a tile with the sheet up can show (record/record-screen-layout, Figure tiles per sport). */
enum class FigureKind {
    Distance,
    MovingTime,
    ElapsedTime,
    AverageRate,
    MaxSpeed,
    Climb,
    LapTime,
    LapDistance,
    /** The current heart rate (record/sensors). */
    HeartRate,
    AverageHeartRate,
    MaxHeartRate,
    /** The current lap's average heart rate. */
    LapHeartRate,
}

/** The heart rate sensor as the status pill draws it (record/sensors, The status pill shows the heart rate sensor). */
enum class HeartSensorStatus {
    NotPaired,
    Connecting,
    Connected,
    Lost,
}

/**
 * Time in heart rate zones so far (record/sensors, Heart rate zones show with the sheet up): each zone with its time and share, lowest
 * first as the strip draws it, and which zone the rate is in now ([current], an index into [rows]; null before any reading).
 */
@Immutable
data class LiveZonesField(val rows: ImmutableList<ZoneRow>, val current: Int? = null) {
    /** The row of the zone the rate is in now, which the card's dot is drawn in the tone of; null before any reading. */
    val currentRow: ZoneRow?
        get() = current?.let { rows.getOrNull(it) }
}

/**
 * The heart rate on Record: the paired sensor's [status], the current rate within 5 s ([bpm]), the recording's average and maximum and the
 * current lap's average, time in zones ([zones], null without zones or a paired sensor), and [zonesMissing] while a sensor is paired but
 * the athlete has no heart rate zones.
 */
@Immutable
data class HeartField(
    val status: HeartSensorStatus = HeartSensorStatus.NotPaired,
    val bpm: Int? = null,
    val average: Int? = null,
    val max: Int? = null,
    val lapAverage: Int? = null,
    val zones: LiveZonesField? = null,
    val zonesMissing: Boolean = false,
) {
    /** Whether a sensor is paired. */
    val paired: Boolean
        get() = status != HeartSensorStatus.NotPaired

    /** Whether the zones card shows: while a sensor is paired, with its zones or to say they're missing. */
    val showsZones: Boolean
        get() = paired && (zones != null || zonesMissing)
}

/** One figure tile, in the sheet's order. An object, since a list of enums can't reach Swift. */
@Immutable data class FigureTile(val kind: FigureKind)

/** One lap in the sheet's list, newest first: its number, how long it ran and how far, and whether it's the one going now. */
@Immutable data class LapRow(val number: Int, val seconds: Long, val distanceMeters: Double, val current: Boolean)

/** Where a photo taken while recording was taken, as a pin on the device's map only. */
@Immutable data class PhotoMark(val id: Long, val at: GeoPoint)

/**
 * The segment the athlete is on (record/live-segments): its [name], how far along it they are of its length, the seconds since its start,
 * and the gap to their best estimated at this point by distance (negative is ahead), or null without a best.
 */
@Immutable
data class LiveSegmentCard(
    val name: String,
    val alongMeters: Double,
    val lengthMeters: Double,
    val elapsedSeconds: Long,
    val gapSeconds: Long?,
) {
    /** How far along it is, from 0 to 1. */
    val fraction: Float
        get() = if (lengthMeters > 0) (alongMeters / lengthMeters).coerceIn(0.0, 1.0).toFloat() else 0f

    val metersToGo: Double
        get() = (lengthMeters - alongMeters).coerceAtLeast(0.0)
}

/** A segment done on this ride: its [name], its time, and the athlete's best on it when loaded, or null. [key] tells two passes apart. */
@Immutable data class DoneSegmentRow(val key: String, val name: String, val seconds: Long, val bestSeconds: Long?)

/**
 * Live segments on Record (record/live-segments), only for the athlete: the one they're on, those done on this ride (newest first), and the
 * one just done, shown for a few seconds. Empty while segment matching is off or none is near.
 */
@Immutable
data class LiveSegmentsField(
    val current: LiveSegmentCard? = null,
    val done: ImmutableList<DoneSegmentRow> = persistentListOf(),
    val justDone: DoneSegmentRow? = null,
) {
    /** Whether the sheet pulled up has a Segments group. */
    val isEmpty: Boolean
        get() = current == null && done.isEmpty()
}

@Immutable
data class RecordState(
    val status: RecordingState.Status,
    val elapsed: Duration,
    val distanceMeters: Double,
    val movingSeconds: Long,
    val elevationGainMeters: Double,
    /** An unfinished recording offered back after the app stopped: the athlete resumes, finishes or discards it. */
    val recovered: Boolean = false,
    /** The recording's last change couldn't be saved on the device; recording goes on and tries again. */
    val saveFailed: Boolean = false,
    val type: ActivityTypeField,
    val title: TextFieldState,
    /** Whether the app may read the location. Without it Start asks, unless it was refused ([locationRefused]). */
    val hasPermission: Boolean,
    val saving: Boolean,
    val error: UiError?,
    /** Location was refused and asking again would show nothing, so Open Settings takes Start's place. Never while [hasPermission]. */
    val locationRefused: Boolean = false,
    /** Who may see the activity and each detail category; starts at the athlete's defaults. */
    val visibility: VisibilityFields = VisibilityFields(),
    /** The gear used; starts at the athlete's defaults for the type. */
    val gear: GearField = GearField(),
    /**
     * The title and description fit their limits (`ActivityTextLimits`). The presenter fills it from them as they change, so a new state
     * follows typing over or back under a limit (a native Save redraws only on one).
     */
    val textsFit: Boolean = true,
    /** The trim offered for the finished recording (feed/activity-trim); null while recording, or for one that can't be trimmed. */
    val trim: TrimOffer? = null,
    /** Whether Finish has asked its question: Save ride, Keep going or Discard. */
    val finishing: Boolean = false,
    /** Whether the Save step's form shows. */
    val saveStep: Boolean = false,
    /** How good the position is, from the last fix ([GpsSignal.of]). */
    val signal: GpsSignal = GpsSignal.Searching,
    /** The route so far, its key fixed while recording so a new point doesn't frame the map again; null before two fixes. */
    val route: RouteMap? = null,
    /** The last fix, where the map's position dot is and what it follows; null before one. */
    val position: GeoPoint? = null,
    val maxSpeedMps: Double = 0.0,
    /** Every lap, newest first, the current one leading; empty until a lap is marked. */
    val laps: ImmutableList<LapRow> = persistentListOf(),
    /** The current lap's time and distance, for the lap tiles. */
    val lapSeconds: Long = 0,
    val lapDistanceMeters: Double = 0.0,
    /** The tiles shown with the sheet up, as chosen for this sport on this device or its defaults. */
    val tiles: ImmutableList<FigureTile> = RecordTexts.defaultTiles,
    /** The live segments: the one the athlete is on, whose line is [route]'s highlight, and those done (record/live-segments). */
    val segments: LiveSegmentsField = LiveSegmentsField(),
    /** Where each photo taken while recording was, for the map's pins. */
    val photoMarks: ImmutableList<PhotoMark> = persistentListOf(),
    /** How many photos the recording holds, and how many an activity can. */
    val photoCount: Int = 0,
    val maxPhotos: Int = 0,
    /** The photo just taken, offered for Undo until the notice goes; null for none. */
    val photoJustTaken: Long? = null,
    /** The Save step's description and photos: those taken on the way first, then any added there. */
    val details: ActivityDetailsFields =
        ActivityDetailsFields(textFieldStateOf(), diveSite = null, media = persistentListOf(), maxMedia = 0, eventSink = {}),
    /** The heart rate sensor and what it reads (record/sensors). */
    val heart: HeartField = HeartField(),
    /** The Sensors sheet while it's open over Record, which the status pill opens. */
    val sensorsSheet: SensorsSheet? = null,
    /** The Save step's strip of sensors the recording used that aren't linked to gear yet (gear/gear-sensors). */
    val newDevices: NewDevicesFields = NewDevicesFields(),
    val eventSink: (RecordEvent) -> Unit,
) : CircuitUiState, PublishesNew {
    /** A save refused for a permission the session lacks, as a notice with Sign in again ([RecordEvent.SignInAgain]); else null. */
    val signInAgainNotice: SignInAgainNotice?
        get() = SignInAgainNotice.forFailure(error)

    /** Where the recording is, which decides what the sheet holds. */
    val phase: RecordPhase
        get() =
            when {
                saveStep -> RecordPhase.Save
                finishing -> RecordPhase.Finishing
                status == RecordingState.Status.Recording -> RecordPhase.Recording
                status == RecordingState.Status.Paused -> RecordPhase.Paused
                else -> RecordPhase.Ready
            }

    /**
     * Whether [action]'s control can be used: none while saving; Start not while GPS searches, but always without location access, which it
     * asks for (nothing searches until then); Save only while the texts fit and who sees it is chosen.
     */
    fun enabled(action: RecordAction): Boolean =
        !saving &&
            when (action) {
                RecordAction.Start -> !hasPermission || !signal.searching
                RecordAction.Save -> textsFit && !visibility.mustChoose
                else -> true
            }

    /** Whether the camera takes another photo: only while recording or paused, and under the activity's limit. */
    val canTakePhoto: Boolean
        get() = (phase == RecordPhase.Recording || phase == RecordPhase.Paused) && photoCount < maxPhotos

    /** Whether the activity's photo limit is reached, which the camera control then says. */
    val photosFull: Boolean
        get() = maxPhotos in 1..photoCount

    /** [details]' description, for Swift, whose export leaves out a member named `description`. */
    val about: TextFieldState
        get() = details.about

    /** The Save step's bar (DESIGN.md "Save bar"): "Saves to your log". */
    override val publishTitle: AppText
        get() = ActivityFormTexts.publishTitle(visibility)

    /** The sport, who sees it and how many photos: "Ride · Followers · 2 photos". */
    override val publishLine: AppText
        get() = ActivityFormTexts.publishLine(type.selected, visibility, details.media.size)

    override val publishLabel: AppText
        get() = LabelText.save(saving)

    override val publishing: Boolean
        get() = saving

    override val canPublish: Boolean
        get() = enabled(RecordAction.Save)
}

sealed interface RecordEvent {
    /** Sign in again, from the notice a refused save shows. */
    data object SignInAgain : RecordEvent

    /**
     * The athlete's answer to the location prompt Start asked for: once granted, Start goes ahead as soon as there's a fix. Refused with
     * [canAskAgain] false, the prompt won't show again, so only Settings can allow it.
     */
    data class PermissionResult(val granted: Boolean, val canAskAgain: Boolean = true) : RecordEvent

    /** The screen came to the front, perhaps back from Settings, where the athlete may have allowed location: reads the access again. */
    data object CheckAccess : RecordEvent

    /** Open Settings was tapped, which the UI opens. What is chosen there may let Start ask again. */
    data object SettingsOpened : RecordEvent

    /** Starts recording, once there's a fix. */
    data object Start : RecordEvent

    /** Starts recording before a fix: time counts now, the route from the first fix. */
    data object StartWithoutGps : RecordEvent

    data object Pause : RecordEvent

    data object Resume : RecordEvent

    /** Asks in the sheet: Save ride, Keep going or Discard. */
    data object Finish : RecordEvent

    /** Answers Finish by going on as if it wasn't tapped. */
    data object KeepGoing : RecordEvent

    /** Answers Finish by opening the Save step over the paused recording. */
    data object SaveRide : RecordEvent

    /** Saves the activity from the Save step. */
    data object Save : RecordEvent

    /** Throws the recording away; the UI asks first. */
    data object Discard : RecordEvent

    /** Leaves the screen, or from the Save step returns to the Finish question. */
    data object Back : RecordEvent

    /** Opens the trim screen on the paused recording ([RecordState.trim]). */
    data object Trim : RecordEvent

    /** Ends the current lap and starts the next. */
    data object Lap : RecordEvent

    /** A photo the camera took and the UI compressed: kept with the recording at the last fix. */
    data class PhotoTaken(val photo: PickedPhoto) : RecordEvent

    /** Takes the photo just taken back. */
    data object UndoPhoto : RecordEvent

    /** The photo notice went away. */
    data object PhotoNoticeShown : RecordEvent

    /** Shows [kind] in the tile at [index] for this sport, from now on on this device. */
    data class ChooseTile(val index: Int, val kind: FigureKind) : RecordEvent

    /** The status pill: opens the Sensors sheet. */
    data object OpenSensors : RecordEvent

    /** The Sensors sheet closed. */
    data object CloseSensors : RecordEvent

    /** The heart rate zones card's link, without zones: opens Training zones. */
    data object OpenTrainingZones : RecordEvent
}

/** [rows] for Swift, which builds no immutable list: samples and snapshots. */
fun doneSegmentRows(rows: List<DoneSegmentRow>): ImmutableList<DoneSegmentRow> = rows.toImmutableList()

/** [tiles] for Swift, which builds no immutable list. */
fun figureTiles(kinds: List<FigureKind>): ImmutableList<FigureTile> = kinds.map(::FigureTile).toImmutableList()
