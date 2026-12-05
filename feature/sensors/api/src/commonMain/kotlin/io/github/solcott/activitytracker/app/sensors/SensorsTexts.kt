package io.github.solcott.activitytracker.app.sensors

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.location.SensorDevice
import io.github.solcott.activitytracker.location.SensorKind

/** What Sensors says that follows a rule (record/sensors), chosen here for the shared and the native UI (dev/shared-display-text). */
object SensorsTexts {
    val title: AppText = AppText.named("sensors_title")

    val forget: AppText = AppText.named("sensors_forget")

    val lookAgain: AppText = AppText.named("sensors_look_again")

    val openSettings: AppText = AppText.named("sensors_open_settings")

    /** Under the groups: where pairings are kept. */
    val footer: AppText = AppText.named("sensors_footer")

    /** A kind's heading: "Heart rate". */
    fun kind(kind: SensorKind): AppText =
        when (kind) {
            SensorKind.HeartRate -> AppText.named("sensors_kind_heart_rate")
        }

    /** A paired sensor's name: as it advertises itself, else its kind's sensor ("Heart rate sensor"). */
    fun pairedName(kind: SensorKind, row: PairedSensorRow): AppText = row.name?.let(AppText::written) ?: unnamed(kind)

    /**
     * A paired sensor's state line: "Connected · 142 bpm · Battery 80%", "Connecting…", "Not answering · trying again" or when it connects.
     */
    fun pairedLine(row: PairedSensorRow): AppText =
        when (row.connection) {
            SensorConnection.Idle -> AppText.named("sensors_idle")
            SensorConnection.Connecting -> AppText.named("sensors_connecting")
            SensorConnection.Lost -> AppText.named("sensors_lost")
            SensorConnection.Connected ->
                AppText.dotted(
                    listOfNotNull(
                        AppText.named("sensors_connected"),
                        row.rate?.let { StatText.heartRate(it) },
                        row.batteryPercent?.let { AppText.named("sensor_battery_percent", AppText.whole(it)) },
                    ),
                ) ?: AppText.named("sensors_connected")
        }

    /** The scan's button: "Pair a sensor", or "Pair a different sensor" once one is paired. */
    fun look(group: SensorGroup): AppText = AppText.named(if (group.paired == null) "sensors_pair" else "sensors_pair_different")

    /** While looking: "Looking for heart rate sensors…". */
    fun looking(kind: SensorKind): AppText =
        when (kind) {
            SensorKind.HeartRate -> AppText.named("sensors_looking_heart_rate")
        }

    /** A scan that heard nothing: "No heart rate sensors found. Make sure yours is on and worn." */
    fun nothingFound(kind: SensorKind): AppText =
        when (kind) {
            SensorKind.HeartRate -> AppText.named("sensors_nothing_found_heart_rate")
        }

    /** A found sensor's name, else its kind's sensor. */
    fun foundName(kind: SensorKind, row: FoundSensorRow): AppText = row.name?.let(AppText::written) ?: unnamed(kind)

    fun noticeTitle(notice: BluetoothNotice): AppText =
        when (notice) {
            BluetoothNotice.Off -> AppText.named("sensors_bluetooth_off")
            BluetoothNotice.NotAllowed -> AppText.named("sensors_bluetooth_not_allowed")
        }

    fun noticeLine(notice: BluetoothNotice): AppText =
        when (notice) {
            BluetoothNotice.Off -> AppText.named("sensors_bluetooth_off_line")
            BluetoothNotice.NotAllowed -> AppText.named("sensors_bluetooth_not_allowed_line")
        }

    /** Settings' Sensors row summary: the paired sensors' names, or that none is. */
    fun summary(paired: List<SensorDevice>): AppText =
        AppText.joined(paired.map { it.name?.let(AppText::written) ?: unnamed(it.kind) }) ?: AppText.named("sensors_none_paired")

    private fun unnamed(kind: SensorKind): AppText =
        when (kind) {
            SensorKind.HeartRate -> AppText.named("sensors_unnamed_heart_rate")
        }
}
