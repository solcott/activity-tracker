package io.github.solcott.activitytracker.sensors

import com.juul.kable.Bluetooth
import com.juul.kable.Peripheral
import com.juul.kable.Scanner
import com.juul.kable.State
import com.juul.kable.characteristicOf
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.location.ReadingChannel
import io.github.solcott.activitytracker.location.SensorDevice
import io.github.solcott.activitytracker.location.SensorKind
import io.github.solcott.activitytracker.location.SensorReading
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** [SensorHub] over Kable on Android and iOS (record/sensors). */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class KableSensorHub(private val access: BluetoothAccess, private val clock: Clock) : SensorHub {
    override val isSupported: Boolean = true

    override fun accessAsked() = access.asked()

    override fun state(): Flow<BluetoothState> = flow {
        while (true) {
            emit(access.state())
            delay(STATE_POLL)
        }
    }
        .distinctUntilChanged()

    override fun scan(kind: SensorKind): Flow<FoundSensor> = Scanner {
        filters { match { services = listOf(kind.service) } }
    }
        .advertisements
        .map { FoundSensor(kind, it.identifier.toString(), it.name ?: it.peripheralName, it.rssi) }

    @Suppress("TooGenericExceptionCaught") // Any failure to reach the sensor is a lost link, which the session retries.
    override fun connect(device: SensorDevice): Flow<SensorLink> = channelFlow {
        send(SensorLink.Connecting)
        val peripheral = knownPeripheral(device.identifier)
        if (peripheral == null) {
            send(SensorLink.Lost)
            return@channelFlow
        }
        // Kable keeps an observation across disconnects, so it's stopped here: a channelFlow ends only once its children have, and the
        // session tries again only once this flow ends.
        var observing: Job? = null
        try {
            peripheral.connect()
            send(SensorLink.Connected(describe(peripheral, device)))
            observing = launch {
                peripheral.observe(characteristicOf(HEART_RATE_SERVICE, HEART_RATE_MEASUREMENT)).collect { value ->
                    HeartRateMeasurement.bpm(value)?.let {
                        send(SensorLink.Reading(SensorReading(clock.now(), ReadingChannel.HeartRate, it)))
                    }
                }
            }
            peripheral.state.first { it is State.Disconnected }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Out of range, turned off or refused: reported as lost below.
        } finally {
            observing?.cancel()
            peripheral.close()
        }
        send(SensorLink.Lost)
    }
        .catch { emit(SensorLink.Lost) }

    /** [device] with what its Device Information and Battery services say, each left as it was when the sensor doesn't offer it. */
    private suspend fun describe(peripheral: Peripheral, device: SensorDevice): SensorDevice =
        device.copy(
            manufacturer = peripheral.text(MANUFACTURER_NAME) ?: device.manufacturer,
            model = peripheral.text(MODEL_NUMBER) ?: device.model,
            serialNumber = peripheral.text(SERIAL_NUMBER) ?: device.serialNumber,
            firmware = peripheral.text(FIRMWARE_REVISION) ?: device.firmware,
            batteryPercent = peripheral.battery() ?: device.batteryPercent,
        )

    @Suppress("TooGenericExceptionCaught", "SwallowedException") // A sensor without the characteristic just doesn't say.
    private suspend fun Peripheral.text(characteristic: Int): String? =
        try {
            read(characteristicOf(DEVICE_INFORMATION_SERVICE, Bluetooth.BaseUuid + characteristic))
                .decodeToString()
                .trim { it <= ' ' }
                .ifEmpty { null }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    @Suppress("TooGenericExceptionCaught", "SwallowedException") // As text: no Battery service, no level.
    private suspend fun Peripheral.battery(): Int? =
        try {
            read(characteristicOf(BATTERY_SERVICE, BATTERY_LEVEL)).firstOrNull()?.toInt()?.and(BYTE)?.takeIf { it in 0..PERCENT }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    private companion object {
        val STATE_POLL = 2.seconds
        val HEART_RATE_SERVICE = Bluetooth.BaseUuid + 0x180D
        val HEART_RATE_MEASUREMENT = Bluetooth.BaseUuid + 0x2A37
        val DEVICE_INFORMATION_SERVICE = Bluetooth.BaseUuid + 0x180A
        val BATTERY_SERVICE = Bluetooth.BaseUuid + 0x180F
        val BATTERY_LEVEL = Bluetooth.BaseUuid + 0x2A19
        const val MODEL_NUMBER = 0x2A24
        const val SERIAL_NUMBER = 0x2A25
        const val FIRMWARE_REVISION = 0x2A26
        const val MANUFACTURER_NAME = 0x2A29
        const val BYTE = 0xFF
        const val PERCENT = 100

        val SensorKind.service
            get() =
                when (this) {
                    SensorKind.HeartRate -> HEART_RATE_SERVICE
                }
    }
}

/** The peripheral this phone knows as [identifier], without scanning, or null when it can't be had. */
internal expect fun knownPeripheral(identifier: String): Peripheral?
