package io.github.solcott.activitytracker.sensors

import com.juul.kable.Peripheral
import com.juul.kable.toIdentifier
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import platform.CoreBluetooth.CBManager
import platform.CoreBluetooth.CBManagerAuthorizationDenied
import platform.CoreBluetooth.CBManagerAuthorizationNotDetermined
import platform.CoreBluetooth.CBManagerAuthorizationRestricted

@Suppress("TooGenericExceptionCaught", "SwallowedException") // A bad UUID, or one iOS no longer knows, is a sensor that can't be had.
internal actual fun knownPeripheral(identifier: String): Peripheral? =
    try {
        Peripheral(identifier.toIdentifier())
    } catch (e: IllegalArgumentException) {
        null
    } catch (e: NoSuchElementException) {
        null
    }

/**
 * Bluetooth on iOS: not asked until the first scan, which iOS asks for by itself, and not allowed once the athlete refused it. Bluetooth
 * turned off shows as a scan that finds nothing and a connection that's lost.
 */
@ContributesBinding(AppScope::class)
@Inject
class IosBluetoothAccess : BluetoothAccess {
    override fun state(): BluetoothState =
        when (CBManager.authorization) {
            CBManagerAuthorizationDenied,
            CBManagerAuthorizationRestricted -> BluetoothState.NotAllowed
            CBManagerAuthorizationNotDetermined -> BluetoothState.NotAsked
            else -> BluetoothState.Available
        }
}

/**
 * Turns on CoreBluetooth state restoration (record/sensors, Sensors keep reading in the background), so iOS can relaunch the app for a
 * connected strap. It must run before anything uses Bluetooth; the iOS app calls it at launch.
 */
fun enableBluetoothRestoration() {
    com.juul.kable.CentralManager.configure { stateRestoration = true }
}
