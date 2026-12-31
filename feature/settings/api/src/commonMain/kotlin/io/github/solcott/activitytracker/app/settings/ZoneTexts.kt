package io.github.solcott.activitytracker.app.settings

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ZoneNameText
import io.github.solcott.activitytracker.data.training.PaceText
import io.github.solcott.activitytracker.data.training.PaceUnit
import io.github.solcott.activitytracker.data.training.Zone
import io.github.solcott.activitytracker.data.training.ZoneBasis
import io.github.solcott.activitytracker.data.training.ZoneKind
import io.github.solcott.activitytracker.data.training.ZoneModel
import io.github.solcott.activitytracker.lexicon.app.MAX_HEART_RATE
import io.github.solcott.activitytracker.lexicon.app.MIN_HEART_RATE
import io.github.solcott.activitytracker.lexicon.app.PrivacyZone
import io.github.solcott.activitytracker.lexicon.app.TrainingDetails

/**
 * What a zone's row says that follows a rule, chosen here for the shared and the native UI (dev/shared-display-text).
 *
 * Their signatures are also what gives [Zone] and [PrivacyZone] a Swift type: each appears in the contracts only as an immutable list's
 * element, whose type Swift export erases, and a native view reads those lists' elements as these classes (dev/ios-swift-interop).
 */
@Suppress("TooManyFunctions") // One per thing the zones pages say, as the shared and the native pages ask them.
object ZoneTexts {
    /** A computed zone's label: "Zone 2", "Zone 5a". */
    fun label(zone: Zone): AppText = AppText.named("zones_label", AppText.written(zone.label))

    /** What a computed zone is called: "Aerobic". */
    fun name(zone: Zone): AppText = ZoneNameText.of(zone.name)

    /**
     * A computed zone's bounds with their unit: "143–150 bpm" and "180+ bpm" for the last heart rate zone, watts for power, and for speed
     * the paces per [paceUnit], slowest first and open at either end ("Slower than 6:15 /km", "5:10–4:50 /km", "4:15 /km or faster"). A
     * speed zone's `high` is the last mm/s inside it, so the faster pace shown is the next one's.
     */
    fun range(zone: Zone, kind: ZoneKind, paceUnit: PaceUnit): AppText {
        val high = zone.high
        return when (kind) {
            ZoneKind.HeartRate -> AppText.named("zones_summary_value_bpm", bounds(zone))
            ZoneKind.Power -> AppText.named("zones_summary_value_watts", bounds(zone))
            ZoneKind.Speed ->
                when {
                    zone.low == 0 && high != null -> AppText.named("zones_pace_slower", pace(high + 1L, paceUnit), paceUnit(paceUnit))
                    high == null -> AppText.named("zones_pace_faster", pace(zone.low.toLong(), paceUnit), paceUnit(paceUnit))
                    else ->
                        AppText.named("zones_pace_range", pace(zone.low.toLong(), paceUnit), pace(high + 1L, paceUnit), paceUnit(paceUnit))
                }
        }
    }

    /**
     * A zone's whole range as its block holds it ([ZoneBand]), without the unit the set's line of thresholds has: "117–142", "0–116",
     * "180+", and for speed the paces, "5:48–5:08", "5:48+" for the slowest and "<4:27" for the fastest.
     */
    fun bandRange(zone: Zone, kind: ZoneKind, paceUnit: PaceUnit): AppText {
        if (kind != ZoneKind.Speed) return bounds(zone)
        val high = zone.high
        return when {
            zone.low == 0 && high != null -> AppText.named("zones_range_open", pace(high + 1L, paceUnit))
            high == null -> AppText.named("zones_band_pace_faster", pace(zone.low.toLong(), paceUnit))
            else -> AppText.named("zones_range", pace(zone.low.toLong(), paceUnit), pace(high + 1L, paceUnit))
        }
    }

    /** What a pace is per: "/km", "/mi", "/100 m", "/100 yd". */
    fun paceUnit(unit: PaceUnit): AppText =
        AppText.named(
            when (unit) {
                PaceUnit.PerKilometer -> "zones_pace_unit_km"
                PaceUnit.PerMile -> "zones_pace_unit_mi"
                PaceUnit.Per100Meters -> "zones_pace_unit_100m"
                PaceUnit.Per100Yards -> "zones_pace_unit_100yd"
            },
        )

    /** A kind of zone's heading: "Heart rate zones", "Power zones", "Pace zones". */
    fun heading(kind: ZoneKind): AppText =
        AppText.named(
            when (kind) {
                ZoneKind.HeartRate -> "zones_heart_rate_heading"
                ZoneKind.Power -> "zones_power_heading"
                ZoneKind.Speed -> "zones_speed_heading"
            },
        )

    /** A threshold's name in a change line, with no unit: "Max heart rate". */
    fun thresholdName(threshold: ZoneThreshold): AppText =
        AppText.named(
            when (threshold) {
                ZoneThreshold.ThresholdHeartRate -> "zones_summary_threshold_heart_rate"
                ZoneThreshold.MaxHeartRate -> "zones_summary_max_heart_rate"
                ZoneThreshold.RestingHeartRate -> "zones_summary_resting_heart_rate"
                ZoneThreshold.Power -> "zones_summary_threshold_power"
                ZoneThreshold.Pace -> "zones_summary_threshold_pace"
            },
        )

    /**
     * What [threshold]'s field takes, under it while its text isn't a value it takes: "Enter a whole number from 30 to 250" for a heart
     * rate, "Enter a whole number up to 2500" for power, "Enter minutes and seconds, like 4:30" for a pace.
     */
    fun invalid(threshold: ZoneThreshold): AppText =
        when (threshold) {
            ZoneThreshold.ThresholdHeartRate,
            ZoneThreshold.MaxHeartRate,
            ZoneThreshold.RestingHeartRate ->
                AppText.named(
                    "zones_invalid_heart_rate",
                    AppText.written(TrainingDetails.MIN_HEART_RATE.toString()),
                    AppText.written(TrainingDetails.MAX_HEART_RATE.toString()),
                )
            ZoneThreshold.Power ->
                AppText.named("zones_invalid_power", AppText.written(TrainingDetails.MAX_FUNCTIONAL_THRESHOLD_POWER.toString()))
            ZoneThreshold.Pace -> AppText.named("zones_invalid_pace")
        }

    /** The save bar's line while [threshold] holds Save back (DESIGN.md "Save bar"): "Fix Threshold pace to save". */
    fun fixToSave(threshold: ZoneThreshold): AppText = AppText.named("zones_fix_to_save", thresholdName(threshold))

    /**
     * The "Update from imported activities" switch under [threshold]'s field as a screen reader names it: "Update Max heart rate from
     * imported activities", so the four switches on the default zones tell apart.
     */
    fun autoUpdateName(threshold: ZoneThreshold): AppText = AppText.named("zones_auto_update_named", thresholdName(threshold))

    /** A zone model's name, by its token; one another client saved that the app has no name for shows as its token. */
    fun model(model: ZoneModel): AppText = modelChoice(model.token)

    /** One choice of a model picker, which names its options by token: the model's name, else the token as it is. */
    fun modelChoice(token: String): AppText = AppText.Named("zone_model_$token", fallback = AppText.written(token))

    /** What a model's zones are a share of: "Lactate threshold". */
    fun basis(basis: ZoneBasis): AppText =
        AppText.named(
            when (basis) {
                ZoneBasis.ThresholdHeartRate -> "zones_basis_threshold_heart_rate"
                ZoneBasis.MaxHeartRate -> "zones_basis_max_heart_rate"
                ZoneBasis.HeartRateReserve -> "zones_basis_reserve"
                ZoneBasis.FunctionalThresholdPower -> "zones_basis_ftp"
                ZoneBasis.ThresholdPace -> "zones_basis_threshold_pace"
            },
        )

    /** What a model needs before it has zones: "Enter your threshold power to see these zones." */
    fun missing(basis: ZoneBasis): AppText =
        AppText.named(
            when (basis) {
                ZoneBasis.ThresholdHeartRate -> "zones_needs_threshold_heart_rate"
                ZoneBasis.MaxHeartRate -> "zones_needs_max_heart_rate"
                ZoneBasis.HeartRateReserve -> "zones_needs_reserve"
                ZoneBasis.FunctionalThresholdPower -> "zones_needs_ftp"
                ZoneBasis.ThresholdPace -> "zones_needs_threshold_pace"
            },
        )

    /**
     * A kind of zone's strip: the model it comes from ("Andy Coggan (5)"), and, folded, what it still needs when it has no zones yet ("Andy
     * Coggan (5) · Needs threshold power"). Open, it names the model alone, since the zones under it say what's missing ([missing]).
     */
    fun kindSummary(model: ZoneModel, zones: List<Zone>?, open: Boolean): AppText =
        if (zones != null || open) model(model) else AppText.dotted(model(model), needs(model.basis))

    /** What a model still needs, in brief: "Needs threshold power". */
    fun needs(basis: ZoneBasis): AppText =
        AppText.named(
            when (basis) {
                ZoneBasis.ThresholdHeartRate -> "zones_short_needs_threshold_heart_rate"
                ZoneBasis.MaxHeartRate -> "zones_short_needs_max_heart_rate"
                ZoneBasis.HeartRateReserve -> "zones_short_needs_reserve"
                ZoneBasis.FunctionalThresholdPower -> "zones_short_needs_ftp"
                ZoneBasis.ThresholdPace -> "zones_short_needs_threshold_pace"
            },
        )

    /** A privacy zone's name: its label, or "Zone 2" for the second in the list when it has none. [index] is its place, from 0. */
    fun privacyZoneName(zone: PrivacyZone, index: Int): AppText =
        zone.label?.let(AppText::written) ?: AppText.named("privacy_zones_unnamed", AppText.whole(index + 1))

    /** "143–150", or "180+" for an open-ended zone, the bounds as plain whole numbers. */
    private fun bounds(zone: Zone): AppText {
        val low = AppText.written(zone.low.toString())
        return zone.high?.let { AppText.named("zones_range", low, AppText.written(it.toString())) }
            ?: AppText.named("zones_range_open", low)
    }

    private fun pace(mmPerSecond: Long, unit: PaceUnit): AppText = AppText.written(PaceText.format(mmPerSecond, unit))
}
