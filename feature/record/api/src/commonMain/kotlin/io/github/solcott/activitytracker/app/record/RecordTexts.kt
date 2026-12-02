package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.location.GpsSignal
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** A control the recording screen offers, by what it does. */
enum class RecordAction {
    Start,
    StartWithoutGps,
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

    /** Location access was refused, so Start can't record until it's allowed in Settings. */
    val locationOff: AppText = AppText.named("record_location_off")

    val openSettings: AppText = AppText.named("record_open_settings")

    /** Asked before Discard throws the recording away. */
    val discardConfirm: AppText = AppText.named("record_discard_confirm")

    /** What the big time on the sheet is: the time recorded, pauses left out. */
    val timeLabel: AppText = AppText.named("record_time")

    /** The question Finish asks in the sheet. */
    val finishQuestion: AppText = AppText.named("record_finish_question")

    /** The Save step's title. */
    val saveStepTitle: AppText = AppText.named("record_save_step_title")

    /** Said while Start waits for a fix. */
    val waitingForGps: AppText = AppText.named("record_waiting_for_gps")

    /** The chip after Ready's recent sports that opens the full type picker. */
    val moreSports: AppText = AppText.named("record_more_sports")

    /** Said in the sheet while the recording is paused, with the time drawn muted; null otherwise. */
    fun pausedNotice(state: RecordState): AppText? = AppText.named("record_paused").takeIf { state.phase == RecordPhase.Paused }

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
        AppText.named("activity_form_line", elapsed(state), StatText.distance(state.distanceMeters, units))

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
            }
        return LabeledText(tileLabel(kind, sport), value)
    }

    /** One lap in the sheet's list: "Lap 3" (or "Lap 3 · Now" for the current one) over its time and distance. */
    fun lap(row: LapRow, units: UnitSystem): LabeledText {
        val number = AppText.named("record_lap_number", AppText.whole(row.number))
        val label = if (row.current) AppText.named("activity_form_line", number, AppText.named("record_lap_now")) else number
        return LabeledText(
            label,
            AppText.named(
                "activity_form_line",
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

    /** What Finish shows while it asks: the time, the distance and the climb. */
    fun finishSummary(state: RecordState, units: UnitSystem): List<LabeledText> =
        listOf(
            LabeledText(timeLabel, elapsed(state)),
            LabeledText(AppText.named("stat_distance"), StatText.distance(state.distanceMeters, units)),
            LabeledText(AppText.named("stat_elevation"), StatText.elevation(state.elevationGainMeters, units)),
        )

    /** How many photos were taken on the way, for the Finish question; null for none. */
    fun photosTaken(state: RecordState): AppText? = state.photoCount.takeIf { it > 0 }?.let { AppText.count("record_photos_count", it) }

    /** The controls for the recording's phase, in order. Every one is held while the recording is being saved ([RecordState.saving]). */
    fun controls(state: RecordState): List<RecordControl> =
        when (state.phase) {
            RecordPhase.Ready -> listOfNotNull(RecordAction.Start, RecordAction.StartWithoutGps.takeIf { state.signal.searching })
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

    /** The type is chosen before recording starts: the recorder's samples are measured for it. */
    fun typeChangeable(state: RecordState): Boolean = state.phase == RecordPhase.Ready && !state.saving

    private fun averageMmPerSecond(meters: Double, seconds: Long): Long? = if (seconds > 0) (meters * MILLIS / seconds).toLong() else null

    private const val MILLIS = 1000.0
}
