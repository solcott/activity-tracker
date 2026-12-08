package io.github.solcott.activitytracker.app.settings

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.training.ZoneKind
import io.github.solcott.activitytracker.lexicon.app.SportTraining
import io.github.solcott.activitytracker.lexicon.app.TrainingDetails
import kotlinx.collections.immutable.persistentListOf

/**
 * What a zones form changed, by the names its save bar lists (DESIGN.md "Save bar"): each threshold whose value or "Update from imported
 * activities" switch changed, under the threshold's name, then each kind of zone whose model changed, under its heading.
 */
object ZoneChanges {
    /** The default zones' changes from [before], as saved, to [after], as the form would save it. */
    fun of(before: TrainingDetails, after: TrainingDetails): List<AppText> {
        val thresholds = DEFAULT_THRESHOLDS.filter { threshold ->
            value(before, threshold) != value(after, threshold) ||
                (threshold.token in before.autoUpdate) != (threshold.token in after.autoUpdate)
        }
        val kinds = buildList {
            if (before.heartRateZoneModel != after.heartRateZoneModel) add(ZoneKind.HeartRate)
            if (before.powerZoneModel != after.powerZoneModel) add(ZoneKind.Power)
        }
        return names(thresholds, kinds)
    }

    /** A sport's changes from [before], as saved (null while it has no zones of its own), to [after], as the form would save it. */
    fun of(before: SportTraining?, after: SportTraining): List<AppText> {
        val thresholds = SPORT_THRESHOLDS.filter { threshold -> before?.let { value(it, threshold) } != value(after, threshold) }
        val kinds = buildList {
            if (before?.heartRateZoneModel != after.heartRateZoneModel) add(ZoneKind.HeartRate)
            if (before?.powerZoneModel != after.powerZoneModel) add(ZoneKind.Power)
            if (before?.speedZoneModel != after.speedZoneModel) add(ZoneKind.Speed)
        }
        return names(thresholds, kinds)
    }

    private fun names(thresholds: List<ZoneThreshold>, kinds: List<ZoneKind>): List<AppText> =
        thresholds.map(ZoneTexts::thresholdName) + kinds.map(ZoneTexts::heading)

    private fun value(training: TrainingDetails, threshold: ZoneThreshold): Long? =
        when (threshold) {
            ZoneThreshold.ThresholdHeartRate -> training.thresholdHeartRate
            ZoneThreshold.MaxHeartRate -> training.maxHeartRate
            ZoneThreshold.RestingHeartRate -> training.restingHeartRate
            ZoneThreshold.Power -> training.functionalThresholdPower
            ZoneThreshold.Pace -> null
        }

    private fun value(training: SportTraining, threshold: ZoneThreshold): Long? =
        when (threshold) {
            ZoneThreshold.ThresholdHeartRate -> training.thresholdHeartRate
            ZoneThreshold.MaxHeartRate -> training.maxHeartRate
            ZoneThreshold.RestingHeartRate -> null
            ZoneThreshold.Power -> training.functionalThresholdPower
            ZoneThreshold.Pace -> training.thresholdSpeed
        }

    /** The default form's fields, in the order it shows them. */
    private val DEFAULT_THRESHOLDS =
        persistentListOf(ZoneThreshold.ThresholdHeartRate, ZoneThreshold.MaxHeartRate, ZoneThreshold.RestingHeartRate, ZoneThreshold.Power)

    /** A sport's form's fields, in the order it shows them. */
    private val SPORT_THRESHOLDS =
        persistentListOf(ZoneThreshold.Pace, ZoneThreshold.ThresholdHeartRate, ZoneThreshold.MaxHeartRate, ZoneThreshold.Power)
}
