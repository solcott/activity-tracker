package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.SegmentTracks
import io.github.solcott.activitytracker.lexicon.app.TrackType
import io.github.solcott.activitytracker.lexicon.app.TrackView
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes

/** A lap time to the tenth of a second, cut rather than rounded, as boards rank it (segments/lap-tracks): "52.8", "2:58.1", "1:02:03.4". */
object LapTimeFormat {
    /** [millis] written to the tenth. */
    fun format(millis: Long): String {
        val tenths = millis.coerceAtLeast(0) / MS_PER_TENTH
        val seconds = tenths / TENTHS_PER_SECOND
        val tenth = tenths % TENTHS_PER_SECOND
        val h = seconds / SECONDS_PER_HOUR
        val m = seconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
        val s = seconds % SECONDS_PER_MINUTE
        return when {
            h > 0 -> "$h:${two(m)}:${two(s)}.$tenth"
            m > 0 -> "$m:${two(s)}.$tenth"
            else -> "$s.$tenth"
        }
    }

    /** [millis] apart from the board's first, as the pinned bar says it: "3.4 s behind 1st", or "1:05.2 behind 1st" from a minute. */
    fun behindFirst(millis: Long): AppText =
        if (millis < SECONDS_PER_MINUTE * MS_PER_SECOND)
            AppText.named("leaderboard_behind_first_lap_seconds", AppText.written(format(millis)))
        else AppText.named("leaderboard_behind_first", AppText.written(format(millis)))

    private fun two(value: Long) = value.toString().padStart(2, '0')

    private const val MS_PER_TENTH = 100L
    private const val TENTHS_PER_SECOND = 10L
    private const val MS_PER_SECOND = 1_000L
    private const val SECONDS_PER_MINUTE = 60L
    private const val SECONDS_PER_HOUR = 3_600L
}

/** A track's lap on its sign's tile (segments/lap-tracks): "400" over "m", and the whole as one phrase ("Lap 400 m"). */
@Immutable data class SignLap(val value: AppText, val unit: AppText, val spoken: AppText)

/**
 * What a lap track is and what its efforts say, for both UIs (segments/lap-tracks, dev/shared-display-text): its kind, its sign's look and
 * tile, lap counts and times, and why it isn't ranked. The AppView says whether a track is ranked ([TrackView.ranked]); nothing here
 * applies the threshold, except to name it in the short-track line.
 */
@Suppress("TooManyFunctions") // One per thing a track or its session says, so both UIs ask the same.
object TrackTexts {
    /** The track's kind: "Running track", "Velodrome" (unranked) or "Cycle circuit", "Pump track", "BMX track", "Circuit"; else "Track". */
    fun kind(track: TrackView): AppText =
        AppText.named(
            when (track.type) {
                TrackType.RUNNING -> "track_kind_running"
                TrackType.CYCLING -> if (track.ranked) "track_kind_cycle_circuit" else "track_kind_velodrome"
                TrackType.PUMP -> "track_kind_pump"
                TrackType.BMX -> "track_kind_bmx"
                TrackType.CIRCUIT -> "track_kind_circuit"
                else -> "track_kind_track"
            },
        )

    /** The sign's kicker: its kind, then its sport group ("Running track · Run", "Circuit · Motor"). */
    fun kicker(track: TrackView, sport: String): AppText = AppText.dotted(kind(track), SegmentTexts.sportGroup(sport))

    /**
     * The sign's look: tartan for a running track, asphalt with a kerb band for a cycling track or a circuit, and for a pump or BMX track
     * the trail's park brown, or the asphalt sign when [trail] says it is paved.
     */
    fun look(track: TrackView, trail: TrailAttributes?): PlaceSignLook =
        when (track.type) {
            TrackType.RUNNING -> PlaceSignLook.Tartan
            TrackType.CYCLING,
            TrackType.CIRCUIT -> PlaceSignLook.Kerb
            else -> PlaceSignLook.of(trail, road = false)
        }

    /** The swatch's look on an activity's Tracks card, where the surface isn't known: [look] with no trail details. */
    fun swatch(track: TrackView?): PlaceSignLook = track?.let { look(it, null) } ?: PlaceSignLook.Trail

    /** The lap on the sign's tile in [units]: "400" over "m" under a kilometre in metric, else "3.60" over "km" or "0.25" over "mi". */
    fun lap(meters: Long, units: UnitSystem): SignLap {
        val parts =
            if (units == UnitSystem.Metric && meters < METERS_PER_KM)
                MapBrowseTexts.lengthParts(meters.toDouble(), units)
                    .copy(value = AppText.whole(meters), unit = AppText.named("unit_symbol_m"))
            else MapBrowseTexts.lengthParts(meters.toDouble(), units)
        return SignLap(parts.value, parts.unit, AppText.named("track_sign_lap_spoken", length(meters, units)))
    }

    /** A lap's length as the tile says it: "400 m" under a kilometre in metric, else the distance ("3.60 km", "0.25 mi"). */
    fun length(meters: Long, units: UnitSystem): AppText =
        if (units == UnitSystem.Metric && meters < METERS_PER_KM) StatText.elevation(meters.toDouble(), units)
        else StatText.distance(meters.toDouble(), units)

    /** The sign's first figure's label: Lap. */
    val lapFigure: AppText = AppText.named("track_figure_lap")

    /** "24 laps". */
    fun laps(count: Int): AppText = AppText.count("track_laps", count)

    /** "of 18 laps", under a best lap on a board. */
    fun ofLaps(count: Int): AppText = AppText.count("track_of_laps", count)

    /** "38:20 on track". */
    fun onTrack(seconds: Long): AppText = AppText.named("track_on_track_time", AppText.written(StatText.duration(seconds)))

    /** The muted word under a best lap: "best lap". */
    val bestLapLabel: AppText = AppText.named("track_best_lap")

    /** The muted word under a time on the track: "on track". */
    val onTrackLabel: AppText = AppText.named("track_on_track")

    /** A board of best laps' title, and the segment page's Leaderboard card on a ranked track: "Best laps". */
    val bestLaps: AppText = AppText.named("track_best_laps")

    /** An unranked track's efforts heading: "Your sessions". */
    val yourSessions: AppText = AppText.named("track_your_sessions")

    /** The activity page's card of tracks: "Tracks". */
    val tracksHeading: AppText = AppText.named("detail_section_tracks")

    /**
     * Why an unranked track's efforts aren't ranked, ending its efforts part: the short-track line with the ranked length in [units] on a
     * running or cycling track, or the circuit's, pump track's or BMX track's; null on a ranked track.
     */
    fun unranked(track: TrackView, units: UnitSystem): AppText? =
        when {
            track.ranked -> null
            track.type == TrackType.CIRCUIT -> AppText.named("track_unranked_circuit")
            track.type == TrackType.PUMP -> AppText.named("track_unranked_pump")
            track.type == TrackType.BMX -> AppText.named("track_unranked_bmx")
            else ->
                AppText.named(
                    "track_unranked_short",
                    // "800 m" in metric, as the length of a lap is said, and "0.5 mi" in imperial.
                    if (units == UnitSystem.Metric) StatText.elevation(RANKED_METERS, units)
                    else StatText.distance(RANKED_METERS, units, decimals = 1),
                )
        }

    /** Whether [effort] is on a lap track. */
    fun isTrack(effort: EffortView): Boolean = effort.segment.track != null

    /**
     * What a track effort's value is: its best lap to the tenth when the AppView served one (a ranked track or a circuit), else its time on
     * the track.
     */
    fun value(effort: EffortView): String = effort.bestLapMs?.let { LapTimeFormat.format(it.toLong()) } ?: StatText.duration(effort.elapsed)

    /** The muted word under [value]: "best lap" or "on track". */
    fun valueLabel(effort: EffortView): AppText = if (effort.bestLapMs != null) bestLapLabel else onTrackLabel

    /**
     * What a track effort says beside its [value]: its laps (none on a pump or BMX track), and its time on the track when the value is its
     * best lap ("15 laps · 14:31 on track", "24 laps"); null when there's nothing to add.
     */
    fun detail(effort: EffortView): AppText? =
        AppText.dotted(
            listOfNotNull(effort.lapCount?.let(::laps), effort.bestLapMs?.let { onTrack(effort.elapsed) }),
        )

    /** A track effort's row line on the activity page: its kind, then [detail] ("Circuit · 15 laps · 14:31 on track"). */
    fun rowLine(effort: EffortView): AppText {
        val kind = effort.segment.track?.let(::kind) ?: AppText.named("track_kind_track")
        return detail(effort)?.let { AppText.dotted(kind, it) } ?: kind
    }

    private const val METERS_PER_KM = 1_000L
    private val RANKED_METERS = SegmentTracks.DEFAULT_RANKED_METERS.toDouble()
}
