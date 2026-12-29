package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.data.sport.RateKind
import io.github.solcott.activitytracker.data.sport.SportCatalog
import io.github.solcott.activitytracker.data.units.UnitFactors.CM_PER_M
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import kotlinx.collections.immutable.persistentSetOf

/**
 * An activity card's figures (feed/activity-stats, dev/shared-display-text), from its record alone, each a label over a value: a dive's
 * depth, dive time and water temperature; otherwise its distance where it means something, its time, and its rate while the viewer was
 * served the speed (the Pace/Speed category), or an indoor ride's average power in its place. A sport without a rate fills its row with
 * what else it was served: average heart rate, calories and sets. The activity page's dive figures start from the same three.
 */
object CardStatsText {
    fun of(record: ActivityRecord, units: UnitSystem): List<LabeledText> =
        if (record.sport == Sport.DIVE) {
            listOfNotNull(maxDepth(record.dive, null, units), diveTime(record), waterTemp(record, units))
        } else {
            (listOfNotNull(distance(record.sport, record.distance?.toDouble(), units)) + timeAndRate(record, units) + effort(record)).take(
                MAX_FIGURES,
            )
        }

    /** The time, then the rate or an indoor ride's power: what every sport but a dive shows after its distance. */
    fun timeAndRate(record: ActivityRecord, units: UnitSystem): List<LabeledText> =
        listOfNotNull(
            LabeledText(AppText.named("stat_time"), AppText.written(StatText.duration(record.movingTime ?: record.elapsedTime))),
            indoorPower(record) ?: rate(record, units),
        )

    private fun rate(record: ActivityRecord, units: UnitSystem): LabeledText? =
        record.avgSpeed?.let {
            StatText.rate(record.sport, record.distance?.toDouble(), record.movingTime ?: record.elapsedTime, units)
        }

    /** A trainer's speed is its own guess, so an indoor or virtual ride shows its power instead when the viewer was served it. */
    private fun indoorPower(record: ActivityRecord): LabeledText? =
        record.avgPower
            ?.takeIf { it > 0 && record.sport == Sport.RIDE && record.subSport in INDOOR_RIDES }
            ?.let { LabeledText(AppText.named("stat_avg_power"), AppText.named("unit_watts", AppText.whole(it))) }

    /** What a sport without a rate shows after its time, each only when the viewer was served it. */
    private fun effort(record: ActivityRecord): List<LabeledText> =
        if (SportCatalog.rate(record.sport) != RateKind.None) emptyList()
        else
            listOfNotNull(
                record.avgHeartRate?.takeIf { it > 0 }?.let { LabeledText(AppText.named("stat_heart_rate"), StatText.heartRate(it)) },
                record.calories
                    ?.takeIf { it > 0 }
                    ?.let {
                        LabeledText(AppText.named("stat_calories"), AppText.named("unit_kcal", AppText.whole(it)))
                    },
                record.setCount?.takeIf { it > 0 }?.let { LabeledText(AppText.named("detail_section_sets"), AppText.whole(it)) },
            )

    /** The most figures a card shows in its row. */
    const val MAX_FIGURES = 3

    private val INDOOR_RIDES = persistentSetOf(SubSport.INDOOR, SubSport.VIRTUAL)

    /** The distance, or null for a sport without a rate whose distance is absent or zero, like a strength workout's 0 m. */
    fun distance(sport: String, meters: Double?, units: UnitSystem): LabeledText? =
        if (showsLength(sport, meters)) LabeledText(AppText.named("stat_distance"), StatText.distance(meters, units)) else null

    /** Sports with a rate always show distance and elevation, a dash when absent; the others only when above zero. */
    fun showsLength(sport: String, meters: Double?): Boolean = SportCatalog.rate(sport) != RateKind.None || (meters != null && meters > 0)

    /** The deepest point: the dive's summary, else [streamMeters] from its depth chart when the viewer may see it. */
    fun maxDepth(dive: ActivityDive?, streamMeters: Double?, units: UnitSystem): LabeledText? =
        (dive?.maxDepth?.let { it.toDouble() / CM_PER_M } ?: streamMeters)?.let {
            LabeledText(AppText.named("stat_max_depth"), StatText.depth(it, units))
        }

    /** The whole dive, surface to surface: moving time means nothing underwater. */
    fun diveTime(record: ActivityRecord): LabeledText =
        LabeledText(AppText.named("stat_dive_time"), AppText.written(StatText.duration(record.elapsedTime)))

    /** The coldest water, which divers plan for, else the average. */
    fun waterTemp(record: ActivityRecord, units: UnitSystem): LabeledText? =
        (record.dive?.minTemperature ?: record.avgTemperature)?.let {
            LabeledText(AppText.named("stat_water_temp"), StatText.temperature(it, units))
        }
}
