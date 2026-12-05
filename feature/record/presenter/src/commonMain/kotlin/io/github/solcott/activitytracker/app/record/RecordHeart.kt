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
import io.github.solcott.activitytracker.location.zoneIndex
import io.github.solcott.activitytracker.sensors.SensorSession
import io.github.solcott.activitytracker.sensors.SensorStatus
import kotlin.time.Instant
import kotlinx.collections.immutable.toImmutableList

/** The heart rate Record shows ([field]), and the zones the recording took at Start, which its activity is saved with ([zones]). */
internal class RecordHeart(val field: HeartField, val zones: ZoneSnapshot?)

/**
 * Record's heart rate (record/sensors): holds [session] while Record is composed, so the paired strap connects; the pill's state and the
 * rate within 5 s; and time in zones, from the zone lows taken at Start ([training]'s, for [sport], as last read), so the zones don't move
 * mid-ride, over the time at each rate the recording keeps ([HeartTotals.millisByBpm]), so it survives leaving Record and recovery.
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
    val heart = recording.heart
    val zones =
        if (paired && snapshot != null) {
            liveZones(snapshot, if (snapshot === taken.snapshot) heart.millisInZones(snapshot.lows) else emptyList(), bpm)
        } else {
            null
        }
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

/** The zones a recording took at Start ([snapshot], null before Start or with none), and whether it has. */
private class TakenZones(val snapshot: ZoneSnapshot?, val started: Boolean)

/** The zone lows taken at Start (or once the profile is read, if that's later) and kept for the recording. */
@Composable
private fun rememberTakenZones(recording: RecordingState, live: ZoneSnapshot?, trainingRead: Boolean): TakenZones {
    var taken by rememberRetained { mutableStateOf<ZoneSnapshot?>(null) }
    var takenFor by rememberRetained { mutableStateOf<Instant?>(null) }
    val startedAt = recording.startedAt
    SideEffect {
        if (startedAt != null && takenFor != startedAt && trainingRead) {
            taken = live
            takenFor = startedAt
        }
    }
    val started = startedAt != null && takenFor == startedAt
    return TakenZones(taken.takeIf { started }, started)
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
        current = bpm?.let { zoneIndex(it, snapshot.lows) },
    )
}

private const val MILLIS_PER_SECOND = 1000L
