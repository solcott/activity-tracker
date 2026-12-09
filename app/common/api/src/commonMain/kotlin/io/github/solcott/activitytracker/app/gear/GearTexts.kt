package io.github.solcott.activitytracker.app.gear

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.app.ui.StatusKind
import io.github.solcott.activitytracker.app.ui.StatusMark
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_HOUR
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.GearMainTotal
import io.github.solcott.activitytracker.lexicon.app.GearTotals
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.known
import kotlin.math.roundToLong

/**
 * What gear is called and how its usage reads, chosen here for the shared and the native UI (dev/shared-display-text, gear/gear-usage).
 * Numbers are formatted here (`formatWhole`), so ui/number-format holds wherever the text is shown.
 */
object GearTexts {
    /** "Retired" on a retired item's row and page, a state: a status badge, not a label. */
    val retired: StatusMark = StatusMark(AppText.named("gear_retired"), StatusKind.Retired)

    /** A `GearType` value's name (`gear_type_<token>`); Other for one this client doesn't know. */
    fun type(type: String): AppText = AppText.Named("gear_type_${GearType.known(type)}", fallback = AppText.named("gear_type_other"))

    /** [kind]'s name within [type] (`gear_kind_<type>_<kind>`); the type's name for a kind this client doesn't know. */
    fun kind(type: String, kind: String): AppText = AppText.Named("gear_kind_${type}_$kind", fallback = type(type))

    /**
     * The one total a list shows for an item ([GearType.mainTotal]): "3,200 km", "14 days · 41,000 m", "12 dives" or "120 h", in [units];
     * "No activities yet" while nothing counts and it has no starting usage.
     */
    fun mainTotal(main: GearMainTotal, totals: GearTotals, units: UnitSystem): AppText {
        if (totals.activities == 0L && totals.distance == 0L && totals.movingTime == 0L) return AppText.named("gear_total_none")
        return when (main) {
            GearMainTotal.DISTANCE -> distance(totals.distance, units)
            GearMainTotal.DAYS_AND_VERTICAL -> AppText.dotted(days(totals.days), StatText.elevation(totals.elevationLoss.toDouble(), units))
            GearMainTotal.DIVES -> dives(totals.dives ?: 0)
            GearMainTotal.TIME -> hours(totals.movingTime)
        }
    }

    /**
     * The sport whose icon stands for an item of [type] where it has no photo (a gear row's tile, the Type strip): a bike's ride, shoes'
     * run, dive gear's dive; a type with no sport of its own (a sensor, other) takes cardio's.
     */
    fun iconSport(type: String): String =
        when (GearType.known(type)) {
            GearType.BIKE,
            GearType.COMPONENT,
            GearType.HELMET,
            GearType.TRAINER -> Sport.RIDE
            GearType.SHOES,
            GearType.STROLLER -> Sport.RUN
            GearType.SKI,
            GearType.SKI_BOOTS -> Sport.SKI
            GearType.SNOWBOARD,
            GearType.SNOWBOARD_BOOTS -> Sport.SNOWBOARD
            GearType.XC_SKI -> Sport.XC_SKI
            GearType.SKATES -> Sport.INLINE_SKATE
            GearType.BOARD -> Sport.SUP
            GearType.BOAT,
            GearType.PADDLE -> Sport.KAYAK
            GearType.WETSUIT -> Sport.SURF
            GearType.DIVE_GEAR -> Sport.DIVE
            GearType.WHEELCHAIR -> Sport.WHEELCHAIR
            else -> Sport.CARDIO
        }

    /** [meters] in whole kilometers or miles: "3,200 km". */
    fun distance(meters: Long, units: UnitSystem): AppText {
        val value = AppText.whole(UnitConversions.toDistanceUnit(meters.toDouble(), units).roundToLong())
        return when (units) {
            UnitSystem.Metric -> AppText.named("unit_distance_km", value)
            UnitSystem.Imperial -> AppText.named("unit_distance_mi", value)
        }
    }

    /** "14 days". */
    fun days(days: Long): AppText = AppText.count("gear_total_days", days)

    /** "12 dives". */
    fun dives(dives: Long): AppText = AppText.count("gear_total_dives", dives)

    /** [seconds] as whole hours: "120 h". */
    fun hours(seconds: Long): AppText =
        AppText.named("gear_total_hours", AppText.whole((seconds.toDouble() / SECONDS_PER_HOUR).roundToLong()))
}

/**
 * A device as a file names it: "{maker} {model}", the model alone when it already names the maker ("Shearwater Perdix AI"). Plain text,
 * shared by the import's new devices and the gear pages' device rows (`LinkedSensorTexts`), in both UIs.
 */
fun deviceName(manufacturer: String?, model: String?): String =
    when {
        manufacturer != null && model != null && model.startsWith(manufacturer, ignoreCase = true) -> model
        else -> listOfNotNull(manufacturer, model).joinToString(" ")
    }
