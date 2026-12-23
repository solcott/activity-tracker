package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatDecimal
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.location.GpsSignal
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** A control the recording screen offers, by what it does. */
enum class RecordAction {
    Start,
    StartWithoutGps,
    /** The app's page in the system's Settings, in Start's place once location was refused. */
    OpenSettings,
    Pause,
    Resume,
    Finish,
    SaveRide,
    KeepGoing,
    Discard,
    Save,
}

/**
 * One control as the screen offers it: what it does, its label, and its weight. The main control is [filled], the rest outlined, and a
 * [quiet] one (Discard) a text button in the error colour on its own line under the others (DESIGN.md "Live capture"). An object, since a
 * list of enums can't reach Swift.
 */
@Immutable data class RecordControl(val action: RecordAction, val label: AppText, val filled: Boolean = false, val quiet: Boolean = false)

/**
 * What the recording screen says and offers (record/gps-recording, record/record-screen-layout, dev/shared-display-text): its figures in
 * the athlete's units, the sheet's tiles and laps, its notices, and the controls for each phase. The shared `RecordUi` and the native iOS
 * screen ask them.
 */
@Suppress("TooManyFunctions") // One per thing the screen says.
object RecordTexts {
    val title: AppText = AppText.named("record_title")

    /** An unfinished recording offered back after the app stopped. */
    val recovered: AppText = AppText.named("record_recovered")

    /** The recording's last change couldn't be saved on the device; a failure. */
    val saveFailed: AppText = AppText.named("record_save_failed")

    /**
     * What the sheet says before Start, or null with a fix: location was refused, so it can't record until that's allowed in Settings; it
     * hasn't been asked for, which Start does; or Start waits for a fix.
     */
    fun readyNotice(state: RecordState): AppText? =
        when {
            state.locationRefused -> AppText.named("record_location_off")
            !state.hasPermission -> AppText.named("record_location_needed")
            state.signal.searching -> AppText.named("record_waiting_for_gps")
            else -> null
        }

    /** Asked before Discard throws the recording away. */
    val discardConfirm: AppText = AppText.named("record_discard_confirm")

    /** What the big time on the sheet is: the time recorded, pauses left out. */
    val timeLabel: AppText = AppText.named("record_time")

    /** The question Finish asks in the sheet. */
    val finishQuestion: AppText = AppText.named("record_finish_question")

    /** The Save step's title. */
    val saveStepTitle: AppText = AppText.named("record_save_step_title")

    /** The chip after Ready's recent sports that opens the full type picker. */
    val moreSports: AppText = AppText.named("record_more_sports")

    /** Said in the sheet while the recording is paused, with the time drawn muted; null otherwise. */
    fun pausedNotice(state: RecordState): AppText? = AppText.named("record_paused").takeIf { state.phase == RecordPhase.Paused }

    /**
     * What a screen reader says when the recording starts, resumes or pauses, which the native screen announces as the phase changes (the
     * shared screen's paused notice is a live region instead): null in the other phases.
     */
    fun phaseAnnouncement(state: RecordState): AppText? =
        when (state.phase) {
            RecordPhase.Recording -> AppText.named("record_announce_recording")
            RecordPhase.Paused -> AppText.named("record_paused")
            else -> null
        }

    val lapLabel: AppText = AppText.named("record_lap")
    val lapsTitle: AppText = AppText.named("record_laps")
    val recenter: AppText = AppText.named("record_recenter")
    val takePhoto: AppText = AppText.named("record_take_photo")

    /** The camera control once the activity holds as many photos as it can. */
    val photosFull: AppText = AppText.named("record_photos_full")

    /** The notice after a photo is taken, with Undo. */
    val photoTaken: AppText = AppText.named("record_photo_taken")
    val undo: AppText = AppText.named("record_undo")
    val editTiles: AppText = AppText.named("record_edit_tiles")
    val chooseFigure: AppText = AppText.named("record_choose_figure")
    val sheetDown: AppText = AppText.named("record_sheet_down")
    val sheetUp: AppText = AppText.named("record_sheet_up")

    /** The time recorded, pauses left out: "42:00", "1:05:12". */
    fun elapsed(state: RecordState): AppText = AppText.written(StatText.duration(state.elapsed.inWholeSeconds))

    /** The sheet pulled down: the time and the distance on one line, "42:00 · 15.3 km". */
    fun brief(state: RecordState, units: UnitSystem): AppText =
        AppText.dotted(elapsed(state), StatText.distance(state.distanceMeters, units))

    /** The figures under the time: the distance, the sport's average rate when it has one, and the climb. */
    fun stats(state: RecordState, units: UnitSystem): List<LabeledText> =
        listOfNotNull(
            LabeledText(AppText.named("stat_distance"), StatText.distance(state.distanceMeters, units)),
            StatText.rate(state.type.selected.sport, state.distanceMeters, state.movingSeconds, units),
            LabeledText(AppText.named("stat_elevation"), StatText.elevation(state.elevationGainMeters, units)),
        )

    /** The six tiles a sport shows until the athlete chooses its own. */
    val defaultTiles: ImmutableList<FigureTile> =
        persistentListOf(
                FigureKind.Distance,
                FigureKind.MovingTime,
                FigureKind.AverageRate,
                FigureKind.Climb,
                FigureKind.MaxSpeed,
                FigureKind.LapTime,
            )
            .map(::FigureTile)
            .toImmutableList()

    /** The default tiles while a heart rate sensor is connected: Heart rate in place of Max speed (record/record-screen-layout). */
    val defaultTilesWithHeart: ImmutableList<FigureTile> =
        defaultTiles.map { if (it.kind == FigureKind.MaxSpeed) FigureTile(FigureKind.HeartRate) else it }.toImmutableList()

    /** Every figure a tile can show, in the order the choice lists them. */
    val tileChoices: List<FigureTile>
        get() = FigureKind.entries.map(::FigureTile)

    /** What a tile of [kind] is called: "Distance", "Lap time". */
    fun tileLabel(kind: FigureKind, sport: String): AppText =
        when (kind) {
            FigureKind.Distance -> AppText.named("stat_distance")
            FigureKind.MovingTime -> AppText.named("stat_moving_time")
            FigureKind.ElapsedTime -> AppText.named("record_tile_elapsed")
            FigureKind.AverageRate -> StatText.rate(sport, null, null, UnitSystem.Metric)?.label ?: AppText.named("stat_speed")
            FigureKind.MaxSpeed -> AppText.named("record_tile_max_speed")
            FigureKind.Climb -> AppText.named("stat_elevation")
            FigureKind.LapTime -> AppText.named("record_tile_lap_time")
            FigureKind.LapDistance -> AppText.named("record_tile_lap_distance")
            FigureKind.HeartRate -> AppText.named("record_tile_heart_rate")
            FigureKind.AverageHeartRate -> AppText.named("record_tile_average_heart_rate")
            FigureKind.MaxHeartRate -> AppText.named("record_tile_max_heart_rate")
            FigureKind.LapHeartRate -> AppText.named("record_tile_lap_heart_rate")
        }

    /** A tile of [kind] as it reads now: its label over its value. */
    fun tile(kind: FigureKind, state: RecordState, units: UnitSystem): LabeledText {
        val sport = state.type.selected.sport
        val value =
            when (kind) {
                FigureKind.Distance -> StatText.distance(state.distanceMeters, units)
                FigureKind.MovingTime -> AppText.written(StatText.duration(state.movingSeconds))
                FigureKind.ElapsedTime -> elapsed(state)
                FigureKind.AverageRate ->
                    StatText.rate(sport, state.distanceMeters, state.movingSeconds, units)?.value
                        ?: StatText.speed(averageMmPerSecond(state.distanceMeters, state.movingSeconds), units)
                FigureKind.MaxSpeed -> StatText.speed((state.maxSpeedMps * MILLIS).toLong(), units)
                FigureKind.Climb -> StatText.elevation(state.elevationGainMeters, units)
                FigureKind.LapTime -> AppText.written(StatText.duration(state.lapSeconds))
                FigureKind.LapDistance -> StatText.distance(state.lapDistanceMeters, units)
                FigureKind.HeartRate -> bpm(state.heart.bpm)
                FigureKind.AverageHeartRate -> bpm(state.heart.average)
                FigureKind.MaxHeartRate -> bpm(state.heart.max)
                FigureKind.LapHeartRate -> bpm(state.heart.lapAverage)
            }
        return LabeledText(tileLabel(kind, sport), value)
    }

    /** One lap in the sheet's list: "Lap 3" (or "Lap 3 · Now" for the current one) over its time and distance. */
    fun lap(row: LapRow, units: UnitSystem): LabeledText {
        val number = AppText.named("record_lap_number", AppText.whole(row.number))
        val label = if (row.current) AppText.dotted(number, AppText.named("record_lap_now")) else number
        return LabeledText(
            label,
            AppText.dotted(
                AppText.written(StatText.duration(row.seconds)),
                StatText.distance(row.distanceMeters, units),
            ),
        )
    }

    /** What the sheet says once the signal turns Weak or Lost while recording; null otherwise. Lost says time is still recorded. */
    fun signalNotice(state: RecordState): AppText? {
        if (state.phase != RecordPhase.Recording && state.phase != RecordPhase.Paused) return null
        return when (state.signal) {
            GpsSignal.Weak -> AppText.named("record_gps_weak_notice")
            GpsSignal.Lost -> AppText.named("record_gps_lost_notice")
            else -> null
        }
    }

    /** A heart rate: "142 bpm", or "–" without one. */
    fun bpm(value: Int?): AppText = StatText.heartRate(value)

    /**
     * Said in the sheet while the heart rate sensor is lost during a recording (record/sensors, A lost sensor is retried while recording
     * continues): once per drop-out, since a retry stays lost until the sensor is back; null otherwise.
     */
    fun heartNotice(state: RecordState): AppText? {
        if (state.phase != RecordPhase.Recording && state.phase != RecordPhase.Paused) return null
        return AppText.named("record_heart_lost_notice").takeIf { state.heart.status == HeartSensorStatus.Lost }
    }

    /** The heart rate zones card's heading. */
    val zonesHeading: AppText = AppText.named("chart_heart_rate_zones")

    /** The zones card's line: the current zone and the time in it, "Z3 Tempo · 12:40", or "No heart rate yet" before a reading. */
    fun zoneLine(zones: LiveZonesField): AppText =
        zones.currentRow?.let { AppText.dotted(it.title, it.time) } ?: AppText.named("record_no_heart_rate")

    /** The zones card without zones: why it's empty, and its link. */
    val zonesMissing: AppText = AppText.named("record_zones_missing")
    val setZones: AppText = AppText.named("record_set_zones")

    /** The heart in the status pill, as a screen reader says it: "heart rate 142", or the sensor's state. */
    fun heartStatus(heart: HeartField): AppText =
        when (heart.status) {
            HeartSensorStatus.NotPaired -> AppText.named("record_heart_not_paired")
            HeartSensorStatus.Connecting -> AppText.named("record_heart_connecting")
            HeartSensorStatus.Lost -> AppText.named("record_heart_lost")
            HeartSensorStatus.Connected ->
                heart.bpm?.let { AppText.named("record_heart_rate_now", AppText.whole(it)) } ?: AppText.named("record_heart_waiting")
        }

    /** The rate beside the pill's heart, in its figures without a unit ("142"), or null without a reading. */
    fun pillRate(heart: HeartField): AppText? = heart.bpm?.let { AppText.whole(it) }

    /** The status pill's accessible name: the GPS status, the heart rate or the sensor's state, and that it opens Sensors. */
    fun statusPill(state: RecordState): AppText {
        val gps =
            when (state.signal) {
                GpsSignal.Searching -> "gps_status_searching"
                GpsSignal.Weak -> "gps_status_weak"
                GpsSignal.Good -> "gps_status_good"
                GpsSignal.Lost -> "gps_status_lost"
            }
        return AppText.named("record_status_pill", AppText.named(gps), heartStatus(state.heart))
    }

    /** What Finish shows while it asks: the time, the distance and the climb. */
    fun finishSummary(state: RecordState, units: UnitSystem): List<LabeledText> =
        listOf(
            LabeledText(timeLabel, elapsed(state)),
            LabeledText(AppText.named("stat_distance"), StatText.distance(state.distanceMeters, units)),
            LabeledText(AppText.named("stat_elevation"), StatText.elevation(state.elevationGainMeters, units)),
        )

    /** How many photos were taken on the way, for the Finish question; null for none. */
    fun photosTaken(state: RecordState): AppText? = AppText.countOrNull("record_photos_count", state.photoCount)

    /** The controls for the recording's phase, in order. Every one is held while the recording is being saved ([RecordState.saving]). */
    fun controls(state: RecordState): List<RecordControl> =
        when (state.phase) {
            RecordPhase.Ready ->
                when {
                    state.locationRefused -> listOf(RecordAction.OpenSettings)
                    // Any recording needs the access, so Start asks for it first.
                    !state.hasPermission || !state.signal.searching -> listOf(RecordAction.Start)
                    else -> listOf(RecordAction.Start, RecordAction.StartWithoutGps)
                }
            RecordPhase.Recording -> listOf(RecordAction.Pause, RecordAction.Finish)
            RecordPhase.Paused -> listOf(RecordAction.Resume, RecordAction.Finish)
            RecordPhase.Finishing -> listOf(RecordAction.SaveRide, RecordAction.KeepGoing, RecordAction.Discard)
            RecordPhase.Save -> listOf(RecordAction.Save)
        }.mapIndexed { index, action ->
            // The first is the main control; paused, Resume leads and Finish waits outlined beside it.
            RecordControl(action, label(action, state.type.selected.sport), filled = index == 0, quiet = action == RecordAction.Discard)
        }

    /** The one control the sheet keeps when pulled down: the first of [controls]. */
    fun mainControl(state: RecordState): RecordControl? = controls(state).firstOrNull()

    fun label(action: RecordAction, sport: String = Sport.RIDE): AppText =
        AppText.named(
            when (action) {
                RecordAction.Start -> "record_start"
                RecordAction.StartWithoutGps -> "record_start_without_gps"
                RecordAction.OpenSettings -> "record_open_settings"
                RecordAction.Pause -> "record_pause"
                RecordAction.Resume -> "record_resume"
                RecordAction.Finish -> "record_finish"
                RecordAction.SaveRide ->
                    when (sport) {
                        Sport.RIDE -> "record_save_ride"
                        Sport.RUN -> "record_save_run"
                        else -> "record_save_activity"
                    }
                RecordAction.KeepGoing -> "record_keep_going"
                RecordAction.Discard -> "record_discard"
                RecordAction.Save -> "action_save"
            },
        )

    /** The heading of the sheet's segment group, pulled up. */
    val segmentsTitle: AppText = AppText.named("record_segments")

    /** What the card at a segment's end says it is. */
    val segmentDone: AppText = AppText.named("record_segment_done")

    /** How far along the segment the athlete is: "1.2 of 2.0 km". */
    fun segmentProgress(card: LiveSegmentCard, units: UnitSystem): AppText {
        val along = formatDecimal(UnitConversions.toDistanceUnit(card.alongMeters, units), SEGMENT_DECIMALS)
        val length = formatDecimal(UnitConversions.toDistanceUnit(card.lengthMeters, units), SEGMENT_DECIMALS)
        val name = if (units == UnitSystem.Imperial) "record_segment_progress_mi" else "record_segment_progress_km"
        return AppText.named(name, AppText.written(along), AppText.written(length))
    }

    /** The segment card's figures: the time since its start, then the gap to the athlete's best, or the distance to go without one. */
    fun segmentFigures(card: LiveSegmentCard, units: UnitSystem): List<LabeledText> =
        listOf(
            LabeledText(AppText.named("record_segment_elapsed"), AppText.written(StatText.duration(card.elapsedSeconds))),
            card.gapSeconds?.let { LabeledText(AppText.named("record_segment_vs_best"), AppText.written(signedDuration(it))) }
                ?: LabeledText(AppText.named("record_segment_to_go"), StatText.distance(card.metersToGo, units, SEGMENT_DECIMALS)),
        )

    /** A done segment's time: "6:31". */
    fun segmentTime(row: DoneSegmentRow): AppText = AppText.written(StatText.duration(row.seconds))

    /** How a done segment compares with the athlete's best: "12 s faster than your best"; null without a best. */
    fun versusBest(row: DoneSegmentRow): AppText? {
        val best = row.bestSeconds ?: return null
        val difference = row.seconds - best
        val amount =
            if (abs(difference) < SECONDS_PER_MINUTE) {
                AppText.named("record_segment_seconds", AppText.whole(abs(difference)))
            } else {
                AppText.written(StatText.duration(abs(difference)))
            }
        return when {
            difference < 0 -> AppText.named("record_segment_faster", amount)
            difference > 0 -> AppText.named("record_segment_slower", amount)
            else -> AppText.named("record_segment_same")
        }
    }

    /** A done segment's row line: "Done · 18 s faster than your best", or "Done". */
    fun doneLine(row: DoneSegmentRow): AppText =
        versusBest(row)?.let { AppText.dotted(AppText.named("record_segment_done_row"), it) } ?: AppText.named("record_segment_done_row")

    /** Under the smaller time while a segment card has the sheet: "Time · 26.1 km". */
    fun timeWithDistance(state: RecordState, units: UnitSystem): AppText =
        AppText.dotted(timeLabel, StatText.distance(state.distanceMeters, units))

    /** A gap in seconds with its sign: "−0:12" ahead, "+0:05" behind, "0:00" level. */
    private fun signedDuration(seconds: Long): String =
        when {
            seconds < 0 -> "\u2212" + StatText.duration(-seconds)
            seconds > 0 -> "+" + StatText.duration(seconds)
            else -> StatText.duration(0)
        }

    /** The type is chosen before recording starts: the recorder's samples are measured for it. */
    fun typeChangeable(state: RecordState): Boolean = state.phase == RecordPhase.Ready && !state.saving

    private fun averageMmPerSecond(meters: Double, seconds: Long): Long? = if (seconds > 0) (meters * MILLIS / seconds).toLong() else null

    private const val MILLIS = 1000.0
    private const val SEGMENT_DECIMALS = 1
    private const val SECONDS_PER_MINUTE = 60L
}
