package io.github.solcott.activitytracker.lexicon.app

import kotlin.time.Instant

/*
 * A training's thresholds as values and the times they took effect, read from the defaults or one sport's override. Clients edit them
 * (`TrainingHistory`, `ThresholdUpdates` in :core-model) and the AppView reads the FTP entries a mark goal counts (goals/goal-marks), so
 * both read them here.
 */

/** A value a threshold had, and when it took effect. */
data class ThresholdValue(val value: Long, val setAt: Instant)

/** [sport]'s override among the training's sports, or null when it has none (or [sport] is null). */
fun TrainingDetails.sportOverride(sport: String?): SportTraining? = sport?.let { s -> sports.find { it.sport == s } }

/**
 * The value of [threshold] (a [Threshold] value) in the defaults when [sport] is null, else in [sport]'s override; null when unset, when
 * [sport] has no override or inherits the default, and for a threshold this version doesn't know. Threshold speed is per sport only.
 */
fun TrainingDetails.thresholdValue(threshold: String, sport: String? = null): Long? =
    if (sport == null) {
        when (threshold) {
            Threshold.FUNCTIONAL_THRESHOLD_POWER -> functionalThresholdPower
            Threshold.MAX_HEART_RATE -> maxHeartRate
            Threshold.THRESHOLD_HEART_RATE -> thresholdHeartRate
            Threshold.RESTING_HEART_RATE -> restingHeartRate
            else -> null
        }
    } else {
        sportOverride(sport)?.thresholdValue(threshold)
    }

/** This sport's value of [threshold] (a [Threshold] value); null when it inherits the default. Resting heart rate isn't per sport. */
fun SportTraining.thresholdValue(threshold: String): Long? =
    when (threshold) {
        Threshold.FUNCTIONAL_THRESHOLD_POWER -> functionalThresholdPower
        Threshold.MAX_HEART_RATE -> maxHeartRate
        Threshold.THRESHOLD_HEART_RATE -> thresholdHeartRate
        Threshold.THRESHOLD_SPEED -> thresholdSpeed
        else -> null
    }

/** When [threshold] (a [Threshold] value) of the defaults, or of [sport]'s override, took effect; null when unknown. */
fun TrainingDetails.thresholdSetAt(threshold: String, sport: String? = null): Instant? =
    (if (sport == null) setAt else sportOverride(sport)?.setAt)?.of(threshold)

/** When [threshold] (a [Threshold] value) took effect, by these times; null when unknown. */
fun TrainingSetAt.of(threshold: String): Instant? =
    when (threshold) {
        Threshold.FUNCTIONAL_THRESHOLD_POWER -> functionalThresholdPower
        Threshold.MAX_HEART_RATE -> maxHeartRate
        Threshold.THRESHOLD_HEART_RATE -> thresholdHeartRate
        Threshold.RESTING_HEART_RATE -> restingHeartRate
        Threshold.THRESHOLD_SPEED -> thresholdSpeed
        else -> null
    }

/**
 * Every value [threshold] (a [Threshold] value) has had in the defaults when [sport] is null, else in [sport]'s override, each when it took
 * effect: its history entries and its current value, oldest first, once each. Entries and a current value with no time are left out. Values
 * are as written: a reader keeps those in its own range.
 */
fun TrainingDetails.thresholdValues(threshold: String, sport: String? = null): List<ThresholdValue> {
    val history =
        history
            .filter { it.threshold == threshold && it.sport == sport }
            .mapNotNull { entry -> entry.setAt?.let { ThresholdValue(entry.value, it) } }
    val current = thresholdValue(threshold, sport)?.let { value -> thresholdSetAt(threshold, sport)?.let { ThresholdValue(value, it) } }
    return (history + listOfNotNull(current)).distinct().sortedBy { it.setAt }
}
