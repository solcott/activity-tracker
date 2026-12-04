package io.github.solcott.activitytracker.sensors

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.juul.kable.Peripheral
import com.juul.kable.toIdentifier
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

@Suppress("TooGenericExceptionCaught", "SwallowedException") // A bad address or no adapter is a sensor that can't be had.
internal actual fun knownPeripheral(identifier: String): Peripheral? =
    try {
        Peripheral(identifier.toIdentifier())
    } catch (e: IllegalArgumentException) {
        null
    } catch (e: IllegalStateException) {
        null
    }

/**
 * Bluetooth on Android: off when the adapter is; without the scan and connect permissions (Android 12+), not asked until the app has asked
 * once on this phone, and not allowed after.
 */
@ContributesBinding(AppScope::class)
@Inject
class AndroidBluetoothAccess(private val context: Context) : BluetoothAccess {
    override fun state(): BluetoothState =
        when {
            !allowed() -> if (preferences.getBoolean(ASKED, false)) BluetoothState.NotAllowed else BluetoothState.NotAsked
            context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true -> BluetoothState.Available
            else -> BluetoothState.Off
        }

    override fun asked() {
        preferences.edit().putBoolean(ASKED, true).apply()
    }

    private val preferences
        get() = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    private fun allowed(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            PERMISSIONS.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    companion object {
        /**
         * What the app asks for before looking for sensors on Android 12+; earlier versions scan with the location recording already has.
         */
        val PERMISSIONS: List<String> = listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)

        private const val PREFERENCES = "sensors"
        private const val ASKED = "bluetooth_asked"
    }
}
