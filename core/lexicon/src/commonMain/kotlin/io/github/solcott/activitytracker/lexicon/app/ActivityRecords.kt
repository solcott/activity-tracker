package io.github.solcott.activitytracker.lexicon.app

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.graphemeCount
import io.github.solcott.activitytracker.lexicon.graphemeEnds

// Helpers beside the generated activity records (feed.activity, feed.activityDetails, feed.activityStreams, feed.activityTrack,
// feed.activitySource, feed.activityDevices, feed.activityZones) and feed.activityInvite, and limits no field of theirs states.

/** The lexicon's `maxLength` for [ActivityRecord.lapSpeeds], [ActivityRecord.depthProfile] and [ActivityRecord.skiRuns]. */
val ActivityRecord.Companion.MAX_PREVIEW: Int
    get() = ActivityRecord.MAX_LAP_SPEEDS

/**
 * The standard distances an activity's [ActivityRecord.bestEfforts] cover and a distance time goal names, in meters (goals/goal-marks): 400
 * m, 1 km, 1 mile, 5 km, 10 km, half marathon and marathon.
 */
val ActivityRecord.Companion.BEST_EFFORT_DISTANCES: List<Int>
    get() = listOf(400, 1_000, 1_609, 5_000, 10_000, 21_098, 42_195)

/** Minutes east of UTC: UTC−12:00 to UTC+14:00, the lexicon's `minimum` for [ActivityRecord.utcOffset]. */
val ActivityRecord.Companion.MIN_UTC_OFFSET: Int
    get() = -720

/**
 * The lexicon's `maxLength` (UTF-8 bytes) over its `maxGraphemes`, for every text [textFits] and [clampText] serve: titles, descriptions
 * and trail report notes all allow ten bytes a grapheme.
 */
val ActivityRecord.Companion.BYTES_PER_GRAPHEME: Int
    get() = 10

/** How long [text] is against those limits: its graphemes ([graphemeCount]), as the lexicon and the AppView count them. */
fun ActivityRecord.Companion.textLength(text: String): Int = graphemeCount(text)

/** Whether [text] is within [maxGraphemes] graphemes and the `maxLength` in bytes that goes with it ([BYTES_PER_GRAPHEME]). */
fun ActivityRecord.Companion.textFits(text: String, maxGraphemes: Int): Boolean =
    text.encodeToByteArray().size <= maxGraphemes * BYTES_PER_GRAPHEME && textLength(text) <= maxGraphemes

/** [text] cut to its first [max] graphemes, fewer if they'd pass the `maxLength` that goes with it; never inside a grapheme. */
fun ActivityRecord.Companion.clampText(text: String, max: Int): String {
    if (textFits(text, max)) return text
    var end = 0
    var bytes = 0
    for (next in graphemeEnds(text).take(max)) {
        bytes += text.substring(end, next).encodeToByteArray().size
        if (bytes > max * BYTES_PER_GRAPHEME) break
        end = next
    }
    return text.substring(0, end)
}

/** A title as published: trimmed, at most [ActivityRecord.MAX_TITLE_GRAPHEMES] graphemes, null when blank. */
fun ActivityRecord.Companion.publishedTitle(title: String?): String? =
    title?.trim()?.ifEmpty { null }?.let { clampText(it, ActivityRecord.MAX_TITLE_GRAPHEMES).trimEnd() }

/** A description as published: trimmed, at most [ActivityRecord.MAX_DESCRIPTION_GRAPHEMES] graphemes, null when blank. */
fun ActivityRecord.Companion.publishedDescription(description: String?): String? =
    description?.trim()?.ifEmpty { null }?.let { clampText(it, ActivityRecord.MAX_DESCRIPTION_GRAPHEMES).trimEnd() }

/** The ranking for [channel], or null when none is stored. */
fun CombinedActivity.sourcesOf(channel: String): List<AtUri>? = sources.firstOrNull { it.channel == channel }?.members

/** The fewest members a combined activity has: the lexicon's `minLength` for [CombinedActivity.members]. */
val CombinedActivity.Companion.MIN_MEMBERS: Int
    get() = 2

val ActivityStreamsRecord.Companion.MIME_TYPE: String
    get() = "application/json"

/** The record's blob field, for [ActivityTrackRecord.track]. */
val ActivityTrackRecord.Companion.TRACK_FIELD: String
    get() = "track"

/** The record's blob field, for [ActivitySourceRecord.file]. */
val ActivitySourceRecord.Companion.FILE_FIELD: String
    get() = "file"

val ActivitySourceRecord.Companion.MIME_TYPE: String
    get() = "application/gzip"

/** The lexicon's `maxLength` for [ActivityDevice.manufacturer], [ActivityDevice.model] and [ActivityDevicesRecord.activityProfile]. */
val ActivityDevice.Companion.MAX_NAME: Int
    get() = ActivityDevice.MAX_MANUFACTURER_LENGTH

/** The lexicon's `maxLength` for [ActivityDevice.serialNumber] and [ActivityDevice.softwareVersion]. */
val ActivityDevice.Companion.MAX_IDENTIFIER: Int
    get() = ActivityDevice.MAX_SERIAL_NUMBER_LENGTH

val ActivityDevice.Companion.MAX_PERCENT: Int
    get() = ActivityDevice.MAX_BATTERY_PERCENT

/** The lexicon's bounds for [ActivityDevice.antDeviceNumber]. */
val ActivityDevice.Companion.ANT_DEVICE_NUMBERS: IntRange
    get() = 1..ActivityDevice.MAX_ANT_DEVICE_NUMBER

/** The lexicon's bounds for [ActivityDevice.antTransmissionType]. */
val ActivityDevice.Companion.ANT_TRANSMISSION_TYPES: IntRange
    get() = 0..ActivityDevice.MAX_ANT_TRANSMISSION_TYPE

/** The most a gas's [ActivityDiveGas.oxygen] or [ActivityDiveGas.helium] may be, in whole percents. */
val ActivityDiveGas.Companion.MAX_PERCENT: Int
    get() = ActivityDiveGas.MAX_OXYGEN

/** Whether this holds nothing, so there's no load to store. */
val TrainingLoad.isEmpty: Boolean
    get() = this == TrainingLoad()

/** The lexicon's `maximum` for [TrainingLoad.staminaStart], [TrainingLoad.staminaEnd] and [TrainingLoad.staminaMin], in percent. */
val TrainingLoad.Companion.MAX_STAMINA: Int
    get() = TrainingLoad.MAX_STAMINA_START

/** The most zones a snapshot holds: the lexicon's `maxLength` for [ZoneSnapshot.lows]. */
val ZoneSnapshot.Companion.MAX_ZONES: Int
    get() = ZoneSnapshot.MAX_LOWS

/** The [StreamChannel]s this holds. */
val ActivityStreamData.channels: List<String>
    get() =
        ActivityStreamData.INT_CHANNELS.filter { it.read(this) != null }.map { it.token } +
            listOfNotNull(
                StreamChannel.GEARS.takeIf { gears != null },
                StreamChannel.GAS_SWITCHES.takeIf { gasSwitches != null },
                StreamChannel.DIVE_ALERTS.takeIf { diveAlerts != null },
                StreamChannel.TANK_PRESSURES.takeIf { tankPressures != null },
                StreamChannel.LAPS.takeIf { laps != null },
                StreamChannel.LENGTHS.takeIf { lengths != null },
                StreamChannel.SETS.takeIf { sets != null },
                StreamChannel.LEGS.takeIf { legs != null },
            )

/**
 * A per-sample integer channel of [ActivityStreamData], lined up with its `time`: its [token], how to read it from the data, and how to
 * replace it. Code that treats channels alike (merging, export) iterates [INT_CHANNELS] instead of listing fields.
 */
class IntChannel(
    val token: String,
    val read: (ActivityStreamData) -> List<Int?>?,
    val with: (ActivityStreamData, List<Int?>?) -> ActivityStreamData,
)

/** Every per-sample integer channel, in the order [channels] lists them. */
val ActivityStreamData.Companion.INT_CHANNELS: List<IntChannel>
    get() = INT_CHANNEL_LIST

private val INT_CHANNEL_LIST: List<IntChannel> =
    listOf(
        IntChannel(StreamChannel.DISTANCE, { it.distance }) { d, v -> d.copy(distance = v) },
        IntChannel(StreamChannel.ALTITUDE, { it.altitude }) { d, v -> d.copy(altitude = v) },
        IntChannel(StreamChannel.SPEED, { it.speed }) { d, v -> d.copy(speed = v) },
        IntChannel(StreamChannel.HEART_RATE, { it.heartRate }) { d, v -> d.copy(heartRate = v) },
        IntChannel(StreamChannel.POWER, { it.power }) { d, v -> d.copy(power = v) },
        IntChannel(StreamChannel.CADENCE, { it.cadence }) { d, v -> d.copy(cadence = v) },
        IntChannel(StreamChannel.TEMPERATURE, { it.temperature }) { d, v -> d.copy(temperature = v) },
        IntChannel(StreamChannel.DEPTH, { it.depth }) { d, v -> d.copy(depth = v) },
        IntChannel(StreamChannel.RESPIRATION_RATE, { it.respirationRate }) { d, v -> d.copy(respirationRate = v) },
        IntChannel(StreamChannel.VERTICAL_OSCILLATION, { it.verticalOscillation }) { d, v -> d.copy(verticalOscillation = v) },
        IntChannel(StreamChannel.STANCE_TIME, { it.stanceTime }) { d, v -> d.copy(stanceTime = v) },
        IntChannel(StreamChannel.STEP_LENGTH, { it.stepLength }) { d, v -> d.copy(stepLength = v) },
        IntChannel(StreamChannel.VERTICAL_RATIO, { it.verticalRatio }) { d, v -> d.copy(verticalRatio = v) },
        IntChannel(StreamChannel.STANCE_TIME_BALANCE, { it.stanceTimeBalance }) { d, v -> d.copy(stanceTimeBalance = v) },
        IntChannel(StreamChannel.LEFT_RIGHT_BALANCE, { it.leftRightBalance }) { d, v -> d.copy(leftRightBalance = v) },
        IntChannel(StreamChannel.PP_O2, { it.ppO2 }) { d, v -> d.copy(ppO2 = v) },
        IntChannel(StreamChannel.CNS, { it.cns }) { d, v -> d.copy(cns = v) },
        IntChannel(StreamChannel.N2_LOAD, { it.n2Load }) { d, v -> d.copy(n2Load = v) },
        IntChannel(StreamChannel.NDL, { it.ndl }) { d, v -> d.copy(ndl = v) },
        IntChannel(StreamChannel.DECO_STOP_DEPTH, { it.decoStopDepth }) { d, v -> d.copy(decoStopDepth = v) },
        IntChannel(StreamChannel.DECO_STOP_TIME, { it.decoStopTime }) { d, v -> d.copy(decoStopTime = v) },
        IntChannel(StreamChannel.TTS, { it.tts }) { d, v -> d.copy(tts = v) },
        IntChannel(StreamChannel.TORQUE_EFFECTIVENESS_LEFT, { it.torqueEffectivenessLeft }) { d, v ->
            d.copy(torqueEffectivenessLeft = v)
        },
        IntChannel(StreamChannel.TORQUE_EFFECTIVENESS_RIGHT, { it.torqueEffectivenessRight }) { d, v ->
            d.copy(torqueEffectivenessRight = v)
        },
        IntChannel(StreamChannel.PEDAL_SMOOTHNESS_LEFT, { it.pedalSmoothnessLeft }) { d, v -> d.copy(pedalSmoothnessLeft = v) },
        IntChannel(StreamChannel.PEDAL_SMOOTHNESS_RIGHT, { it.pedalSmoothnessRight }) { d, v -> d.copy(pedalSmoothnessRight = v) },
        IntChannel(StreamChannel.PCO_LEFT, { it.pcoLeft }) { d, v -> d.copy(pcoLeft = v) },
        IntChannel(StreamChannel.PCO_RIGHT, { it.pcoRight }) { d, v -> d.copy(pcoRight = v) },
        IntChannel(StreamChannel.CORE_TEMPERATURE, { it.coreTemperature }) { d, v -> d.copy(coreTemperature = v) },
        IntChannel(StreamChannel.SM_O2, { it.smO2 }) { d, v -> d.copy(smO2 = v) },
        IntChannel(StreamChannel.TOTAL_HEMOGLOBIN, { it.totalHemoglobin }) { d, v -> d.copy(totalHemoglobin = v) },
        IntChannel(StreamChannel.EBIKE_BATTERY, { it.ebikeBattery }) { d, v -> d.copy(ebikeBattery = v) },
        IntChannel(StreamChannel.EBIKE_ASSIST_MODE, { it.ebikeAssistMode }) { d, v -> d.copy(ebikeAssistMode = v) },
        IntChannel(StreamChannel.EBIKE_ASSIST_LEVEL, { it.ebikeAssistLevel }) { d, v -> d.copy(ebikeAssistLevel = v) },
        IntChannel(StreamChannel.FORM_POWER, { it.formPower }) { d, v -> d.copy(formPower = v) },
        IntChannel(StreamChannel.LEG_SPRING_STIFFNESS, { it.legSpringStiffness }) { d, v -> d.copy(legSpringStiffness = v) },
    )

/** The most invitees an activity has; the AppView ignores invites past the first [MAX] by creation time. */
val ActivityInviteRecord.Companion.MAX: Int
    get() = 20

/** The rkey of [invitee]'s invite to the activity with [activityRkey]. */
fun ActivityInviteRecord.Companion.rkey(activityRkey: String, invitee: Did): String = "$activityRkey:${invitee.value}"
