package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.detail.DetailSection
import io.github.solcott.activitytracker.app.detail.ZoneRows
import io.github.solcott.activitytracker.app.detail.ZoneTime
import io.github.solcott.activitytracker.data.training.ZoneModels
import io.github.solcott.activitytracker.data.training.ZoneSnapshots
import io.github.solcott.activitytracker.lexicon.app.TrainingDetails
import io.github.solcott.activitytracker.lexicon.app.ZoneSnapshot
import io.github.solcott.activitytracker.location.HeartTotals
import io.github.solcott.activitytracker.location.RecordingState
import io.github.solcott.activitytracker.location.SensorKind
import io.github.solcott.activitytracker.sensors.SensorSession
import io.github.solcott.activitytracker.sensors.SensorStatus
import kotlin.time.Instant
import kotlinx.collections.immutable.toImmutableList

/** The heart rate Record shows ([field]), and the zones the recording took at Start, which its activity is saved with ([zones]). */
internal class RecordHeart(val field: HeartField, val zones: ZoneSnapshot?)

/** The last reading counted into time in zones. */
private data class Counted(val value: Int, val at: Instant)

/**
 * Record's heart rate (record/sensors): holds [session] while Record is composed, so the paired strap connects; the pill's state and the
 * rate within 5 s; and time in zones, counted per reading from the zone lows taken at Start ([training]'s, for [sport], as last read), so
 * the zones don't move mid-ride. A reading counts for the time until the next, at most 5 s, so a gap adds nothing.
 */
@Composable
internal fun rememberRecordHeart(
    session: SensorSession,
    recording: RecordingState,
    sport: String,
    training: TrainingDetails?,
    trainingRead: Boolean,
    now: Instant,
): RecordHeart {
    LaunchedEffect(session) { session.hold() }
    val status by session.status.collectAsState()
    val sensor = status[SensorKind.HeartRate]
    val live = remember(training, sport) { ZoneSnapshots.heartRate(training, sport) }
    val taken = rememberTakenZones(recording, live, trainingRead)
    val snapshot = taken.snapshot ?: live.takeIf { !taken.started }

    val bpm = (sensor as? SensorStatus.Connected)?.current(now)
    val paired = sensor != null
    val zones =
        if (paired && snapshot != null) liveZones(snapshot, if (snapshot === taken.snapshot) taken.millis else emptyList(), bpm) else null
    val heart = recording.heart
    return RecordHeart(
        HeartField(
            status = heartStatusOf(sensor),
            bpm = bpm,
            average = heart.average,
            max = heart.max,
            lapAverage = heart.lapAverage,
            zones = zones,
            zonesMissing = paired && trainingRead && live == null && snapshot == null,
        ),
        zones = taken.snapshot?.takeIf { heart.count > 0 },
    )
}

/** The zones a recording took at Start ([snapshot], null before Start or with none), whether it has, and the time in each so far. */
private class TakenZones(val snapshot: ZoneSnapshot?, val started: Boolean, val millis: List<Long>)

/**
 * The zone lows taken at Start (or once the profile is read, if that's later) and kept for the recording, with the time counted in each:
 * each reading while recording adds the time since the one before, at most [HeartTotals.STALE], to that one's zone.
 */
@Composable
private fun rememberTakenZones(recording: RecordingState, live: ZoneSnapshot?, trainingRead: Boolean): TakenZones {
    var taken by rememberRetained { mutableStateOf<ZoneSnapshot?>(null) }
    var takenFor by rememberRetained { mutableStateOf<Instant?>(null) }
    var millis by rememberRetained { mutableStateOf<List<Long>>(emptyList()) }
    var counted by rememberRetained { mutableStateOf<Counted?>(null) }
    val startedAt = recording.startedAt
    SideEffect {
        if (startedAt != null && takenFor != startedAt && trainingRead) {
            taken = live
            takenFor = startedAt
            millis = List(live?.lows?.size ?: 0) { 0L }
            counted = null
        }
    }
    val heart = recording.heart
    SideEffect(heart.latestAt) {
        val reading = heart.latest?.let { value -> heart.latestAt?.let { at -> Counted(value, at) } }
        val lows = taken?.lows
        if (reading != null && lows != null && reading.at != counted?.at) {
            millis = counted(millis, counted, reading.at, lows)
            counted = reading
        }
    }
    val started = startedAt != null && takenFor == startedAt
    return TakenZones(taken.takeIf { started }, started, millis)
}

/** [millis] with the time from [last] to [at] added to [last]'s zone, when [at] follows it. */
private fun counted(millis: List<Long>, last: Counted?, at: Instant, lows: List<Int>): List<Long> {
    if (last == null || at <= last.at || millis.size != lows.size) return millis
    val span = minOf(at - last.at, HeartTotals.STALE)
    val index = zoneOf(last.value, lows)
    return millis.mapIndexed { i, s -> if (i == index) s + span.inWholeMilliseconds else s }
}

private fun heartStatusOf(sensor: SensorStatus?): HeartSensorStatus =
    when (sensor) {
        null -> HeartSensorStatus.NotPaired
        is SensorStatus.Connected -> HeartSensorStatus.Connected
        is SensorStatus.Lost -> HeartSensorStatus.Lost
        is SensorStatus.Connecting,
        is SensorStatus.Idle -> HeartSensorStatus.Connecting
    }

/** [snapshot]'s zones with the time in each ([millis], by zone; empty for none yet), and the zone [bpm] is in now. */
private fun liveZones(snapshot: ZoneSnapshot, millis: List<Long>, bpm: Int?): LiveZonesField? {
    val zones = ZoneSnapshots.zones(snapshot, ZoneModels.heartRate) ?: return null
    val times = zones.mapIndexed { i, zone ->
        ZoneTime(zone.label, zone.name, zone.low, zone.high, (millis.getOrElse(i) { 0L } / MILLIS_PER_SECOND).toInt())
    }
    return LiveZonesField(
        rows = ZoneRows.of(times, DetailSection.HeartRate).toImmutableList(),
        current = bpm?.let { zoneOf(it, snapshot.lows) },
    )
}

/** The zone [value] falls in: the last whose low it reaches, the first below them all. */
private fun zoneOf(value: Int, lows: List<Int>): Int = lows.indexOfLast { value >= it }.coerceAtLeast(0)

private const val MILLIS_PER_SECOND = 1000L
