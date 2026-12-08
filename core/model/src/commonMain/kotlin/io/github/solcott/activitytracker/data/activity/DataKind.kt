package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.CombinedChannel
import io.github.solcott.activitytracker.lexicon.app.StreamChannel

/**
 * A kind of data the athlete chooses a combined activity's source for, or leaves out (`feed/combined-sources`): its [channels] (each a
 * [ChannelSource.channel]) always come from the same member, or are all left out. A channel in no kind keeps its default ranking.
 */
enum class DataKind(val channels: List<String>) {
    Map(listOf(CombinedChannel.POSITION)),
    DistanceSpeed(listOf(StreamChannel.DISTANCE, StreamChannel.SPEED)),
    Elevation(listOf(StreamChannel.ALTITUDE)),
    HeartRate(listOf(StreamChannel.HEART_RATE, StreamChannel.RESPIRATION_RATE)),
    Power(
        listOf(
            StreamChannel.POWER,
            StreamChannel.LEFT_RIGHT_BALANCE,
            StreamChannel.TORQUE_EFFECTIVENESS_LEFT,
            StreamChannel.TORQUE_EFFECTIVENESS_RIGHT,
            StreamChannel.PEDAL_SMOOTHNESS_LEFT,
            StreamChannel.PEDAL_SMOOTHNESS_RIGHT,
            StreamChannel.PCO_LEFT,
            StreamChannel.PCO_RIGHT,
        ),
    ),
    Cadence(listOf(StreamChannel.CADENCE)),
    Temperature(listOf(StreamChannel.TEMPERATURE, StreamChannel.CORE_TEMPERATURE)),
    RunningDynamics(
        listOf(
            StreamChannel.VERTICAL_OSCILLATION,
            StreamChannel.STANCE_TIME,
            StreamChannel.STEP_LENGTH,
            StreamChannel.VERTICAL_RATIO,
            StreamChannel.STANCE_TIME_BALANCE,
            StreamChannel.FORM_POWER,
            StreamChannel.LEG_SPRING_STIFFNESS,
        ),
    ),
    Laps(listOf(CombinedChannel.LAPS, CombinedChannel.SETS, CombinedChannel.LENGTHS)),
    Dive(
        listOf(
            StreamChannel.DEPTH,
            CombinedChannel.DIVE,
            StreamChannel.PP_O2,
            StreamChannel.CNS,
            StreamChannel.N2_LOAD,
            StreamChannel.NDL,
            StreamChannel.DECO_STOP_DEPTH,
            StreamChannel.DECO_STOP_TIME,
            StreamChannel.TTS,
        ),
    );

    companion object {
        /** The kind [channel] belongs to; null for one in no kind. */
        fun of(channel: String): DataKind? = entries.firstOrNull { channel in it.channels }
    }
}
