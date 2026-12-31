package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.training.PaceText
import io.github.solcott.activitytracker.data.training.ZoneKind

/**
 * One threshold as Training zones lists it: "Threshold heart rate" and "170 bpm". [muted] when it has no value ("Not set") or is the
 * default's, which a UI shows in its secondary colour.
 */
@Immutable data class ZoneThresholdLine(val label: AppText, val value: AppText, val muted: Boolean)

/** What Training zones says about each set of zones, chosen here for the shared and the native UI (dev/shared-display-text). */
object TrainingZonesTexts {
    /** "Default zones", or "Run zones". */
    fun heading(summary: ZoneSummary): AppText =
        summary.sport?.let { AppText.named("zones_overview_heading", LabelText.sport(it)) } ?: AppText.named("zones_default_title")

    /** What the set applies to. */
    fun help(summary: ZoneSummary): AppText =
        summary.sport?.let { AppText.named("zones_overview_sport_help", LabelText.sport(it)) } ?: AppText.named("zones_default_help")

    /**
     * The thresholds [summary]'s zones use, in the order they show: threshold pace where it offers pace zones, the heart rates (resting
     * only for the defaults, since it is never per sport), then threshold power where it offers power zones. For a sport, a heart rate or
     * power it doesn't set itself is the default's and says so; pace is only ever a sport's own.
     */
    fun thresholds(summary: ZoneSummary): List<ZoneThresholdLine> {
        val training = summary.training
        val own = summary.override
        val isSport = summary.sport != null
        val unit = summary.paceUnit
        return buildList {
            if (summary.offers(ZoneKind.Speed)) {
                val pace =
                    training.thresholdSpeed?.let {
                        AppText.named("zones_summary_value_pace", AppText.written(PaceText.format(it, unit)), ZoneTexts.paceUnit(unit))
                    }
                add(line("zones_summary_threshold_pace", pace, inherited = false))
            }
            add(line("zones_summary_threshold_heart_rate", bpm(training.thresholdHeartRate), isSport && own?.thresholdHeartRate == null))
            add(line("zones_summary_max_heart_rate", bpm(training.maxHeartRate), isSport && own?.maxHeartRate == null))
            if (!isSport) add(line("zones_summary_resting_heart_rate", bpm(training.restingHeartRate), inherited = false))
            if (summary.offers(ZoneKind.Power)) {
                val watts =
                    training.functionalThresholdPower?.let { AppText.named("zones_summary_value_watts", AppText.written(it.toString())) }
                add(line("zones_summary_threshold_power", watts, isSport && own?.functionalThresholdPower == null))
            }
        }
    }

    /**
     * A set's strip folded: the thresholds its zones come from, joined ("4:30 /km · 172 bpm · 265 W"). Threshold heart rate stands for the
     * heart rates, or max heart rate without one; a sport shows only what it sets itself, and says it uses the defaults when it sets none
     * of them. "No thresholds yet" when nothing is set.
     */
    fun summary(summary: ZoneSummary): AppText {
        val training = summary.training
        val own = summary.override
        val isSport = summary.sport != null
        val unit = summary.paceUnit
        fun <T> mine(value: T?, ownValue: T?): T? = if (isSport) ownValue else value
        val values = buildList {
            if (summary.offers(ZoneKind.Speed)) {
                training.thresholdSpeed?.let {
                    add(AppText.named("zones_summary_value_pace", AppText.written(PaceText.format(it, unit)), ZoneTexts.paceUnit(unit)))
                }
            }
            val threshold = mine(training.thresholdHeartRate, own?.thresholdHeartRate)
            val max = mine(training.maxHeartRate, own?.maxHeartRate)
            when {
                threshold != null -> add(AppText.named("zones_summary_value_bpm", AppText.written(threshold.toString())))
                max != null -> add(AppText.named("zones_strip_max", AppText.written(max.toString())))
            }
            if (summary.offers(ZoneKind.Power)) {
                mine(training.functionalThresholdPower, own?.functionalThresholdPower)?.let {
                    add(AppText.named("zones_summary_value_watts", AppText.written(it.toString())))
                }
            }
        }
        return values.let(AppText::dotted) ?: AppText.named(if (isSport) "zones_strip_uses_default" else "zones_strip_none")
    }

    /**
     * What a closed set with no zones yet shows in place of its blocks: the threshold to enter for the kind its sport is trained by. Null
     * once [ZoneSummary.bandKind] has zones to show.
     */
    fun bandMissing(summary: ZoneSummary): AppText? {
        if (summary.bandKind != null) return null
        val kind = summary.trainedBy.takeIf(summary::offers) ?: ZoneKind.HeartRate
        return ZoneTexts.missing(summary.model(kind).basis)
    }

    private fun bpm(value: Long?): AppText? = value?.let { AppText.named("zones_summary_value_bpm", AppText.written(it.toString())) }

    /** "Not set" without a value, and "170 bpm (default)" for one taken from the defaults. */
    private fun line(label: String, value: AppText?, inherited: Boolean): ZoneThresholdLine =
        ZoneThresholdLine(
            label = AppText.named(label),
            value =
                when {
                    value == null -> AppText.named("zones_summary_unset")
                    inherited -> AppText.named("zones_overview_from_default", value)
                    else -> value
                },
            muted = value == null || inherited,
        )
}
