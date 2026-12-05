package io.github.solcott.activitytracker.sensors

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.location.ReadingChannel
import io.github.solcott.activitytracker.location.SensorDevice
import io.github.solcott.activitytracker.location.SensorFeed
import io.github.solcott.activitytracker.location.SensorKind
import io.github.solcott.activitytracker.location.SensorReading
import io.github.solcott.activitytracker.location.SensorReadings
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A paired sensor's connection, as the pill and the Sensors sheet show it (record/sensors). */
sealed interface SensorStatus {
    val device: SensorDevice

    data class Connecting(override val device: SensorDevice) : SensorStatus

    /** Connected, with its [latest] reading and when it came, or null before the first. */
    data class Connected(override val device: SensorDevice, val latest: Int? = null, val at: Instant? = null) : SensorStatus {
        /** The latest reading if it's at most [stale] old at [now], else null: an old reading counts as none. */
        fun current(now: Instant, stale: Duration = SensorReadings.STALE): Int? = SensorReadings.freshOrNull(latest, at, now, stale)
    }

    /** Paired, and not connected because nothing holds the session (record/sensors, Sensors connect only for recording). */
    data class Idle(override val device: SensorDevice) : SensorStatus

    /** It stopped answering, and the session keeps trying until it's back or released. */
    data class Lost(override val device: SensorDevice) : SensorStatus
}

/**
 * The paired sensors' connections (record/sensors, Sensors connect only for recording): connected while something holds the session (Record
 * on screen, through [hold]) or the recorder is reading its [SensorFeed], and at no other time. A sensor that stops answering is tried
 * again at once, then after a growing wait up to [RETRY_MAX], until it's back or the session is released.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class SensorSession(
    private val hub: SensorHub,
    private val pairedSensors: PairedSensors,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : SensorFeed {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    /** How many hold the session now: Record's screens and the recorder's collections. */
    private val holders = MutableStateFlow(0)

    /** Each paired sensor's connection, by kind; a kind with no paired sensor is absent. */
    val status: StateFlow<Map<SensorKind, SensorStatus>>
        field = MutableStateFlow(emptyMap())

    private val heard = MutableSharedFlow<SensorReading>(extraBufferCapacity = READING_BUFFER)

    /** The sensors connected now, as they connect; what the recorder keeps with a recording. */
    private val connectedNow = MutableStateFlow<Map<SensorKind, SensorDevice>>(emptyMap())

    override val readings: Flow<SensorReading> = heard.holding()

    override val connected: Flow<SensorDevice> = connectedNow.flatMapConcat { it.values.asFlow() }.holding()

    init {
        scope.launch {
            holders
                .map { it > 0 }
                .distinctUntilChanged()
                .flatMapLatest { held ->
                    // Released: null, so collectLatest cancels the links it was running (an empty flow would leave them connected).
                    if (!held) flowOf(null)
                    else
                    // Only a change of which sensor is paired restarts a connection, not newer information about the same one.
                    pairedSensors.paired.distinctUntilChanged { a, b ->
                            a.map { it.kind to it.identifier } == b.map { it.kind to it.identifier }
                        }
                }
                .collectLatest { paired ->
                    if (paired == null) return@collectLatest
                    status.value = paired.associate { it.kind to SensorStatus.Connecting(it) }
                    connectedNow.value = emptyMap()
                    paired.map(::link).merge().collect(::onLink)
                }
        }
        // Released: the paired sensors are idle, and nothing is connected.
        scope.launch {
            combine(holders.map { it > 0 }.distinctUntilChanged(), pairedSensors.paired) { held, paired -> held to paired }
                .collect { (held, paired) ->
                    if (!held) {
                        status.value = paired.associate { it.kind to SensorStatus.Idle(it) }
                        connectedNow.value = emptyMap()
                    }
                }
        }
    }

    /** Holds the session until cancelled, as Record does while it's on screen. */
    suspend fun hold() {
        holders.update { it + 1 }
        try {
            awaitCancellation()
        } finally {
            holders.update { it - 1 }
        }
    }

    /** Pairs [device] (replacing its kind's sensor) and connects to it while the session is held. */
    suspend fun pair(device: SensorDevice) = pairedSensors.pair(device)

    /** Forgets the sensor of [kind], which disconnects it. */
    suspend fun forget(kind: SensorKind) = pairedSensors.forget(kind)

    /** [device]'s connections, one after another, each tagged with it, until cancelled. */
    private fun link(device: SensorDevice): Flow<Pair<SensorDevice, SensorLink>> = flow {
        var failures = 0
        while (true) {
            var reached = false
            hub.connect(device).collect { link ->
                if (link is SensorLink.Connected) reached = true
                emit(device to link)
            }
            if (reached) failures = 0
            delay(retryDelay(failures++))
        }
    }

    private suspend fun onLink(tagged: Pair<SensorDevice, SensorLink>) {
        val (device, link) = tagged
        when (link) {
            // A retry while lost stays lost until it's back, so the pill doesn't flicker between the two.
            SensorLink.Connecting ->
                status.update { it.withStatus(device.kind) { old -> old as? SensorStatus.Lost ?: SensorStatus.Connecting(device) } }
            is SensorLink.Connected -> {
                status.update { it.withStatus(device.kind) { SensorStatus.Connected(link.device) } }
                connectedNow.update { it + (device.kind to link.device) }
                pairedSensors.pair(link.device)
            }
            is SensorLink.Reading -> {
                status.update { current ->
                    current.withStatus(device.kind) { old ->
                        (old as? SensorStatus.Connected ?: SensorStatus.Connected(device)).copy(
                            latest = link.reading.value,
                            at = link.reading.at,
                        )
                    }
                }
                heard.emit(link.reading)
            }
            SensorLink.Lost -> {
                status.update { it.withStatus(device.kind) { old -> SensorStatus.Lost(old?.device ?: device) } }
                connectedNow.update { it - device.kind }
            }
        }
    }

    /** This flow, holding the session while it's collected. */
    private fun <T> Flow<T>.holding(): Flow<T> = onStart {
        holders.update { count -> count + 1 }
    }
        .onCompletion { holders.update { count -> count - 1 } }

    private fun Map<SensorKind, SensorStatus>.withStatus(
        kind: SensorKind,
        next: (SensorStatus?) -> SensorStatus,
    ): Map<SensorKind, SensorStatus> = this + (kind to next(this[kind]))

    companion object {
        /** The longest wait between tries at a lost sensor. */
        val RETRY_MAX: Duration = 10.seconds
        private val RETRY_STEP: Duration = 2.seconds
        private const val READING_BUFFER = 64

        /** No wait before the first try again, then 2, 4, 8 s, then [RETRY_MAX] each time. */
        fun retryDelay(failures: Int): Duration =
            if (failures == 0) Duration.ZERO else minOf(RETRY_MAX, RETRY_STEP * (1 shl (failures - 1).coerceAtMost(MAX_SHIFT)))

        private const val MAX_SHIFT = 4
    }
}

/** The heart rate reading channel's kind, for presenters that show one figure per kind. */
val ReadingChannel.kind: SensorKind
    get() =
        when (this) {
            ReadingChannel.HeartRate -> SensorKind.HeartRate
        }
