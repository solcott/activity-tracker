package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.lexicon.app.Threshold

/** What a training threshold is called wherever one shows: the zones pages, its history, and an import that changes it. */
object ThresholdTexts {
    /** [threshold]'s name, by its token: "Threshold power"; a threshold this client doesn't know reads as its token. */
    fun name(threshold: String): AppText =
        when (threshold) {
            Threshold.FUNCTIONAL_THRESHOLD_POWER -> AppText.named("threshold_ftp")
            Threshold.MAX_HEART_RATE -> AppText.named("threshold_max_heart_rate")
            Threshold.THRESHOLD_HEART_RATE -> AppText.named("threshold_threshold_heart_rate")
            Threshold.RESTING_HEART_RATE -> AppText.named("threshold_resting_heart_rate")
            Threshold.THRESHOLD_SPEED -> AppText.named("threshold_pace")
            else -> AppText.written(threshold)
        }
}
