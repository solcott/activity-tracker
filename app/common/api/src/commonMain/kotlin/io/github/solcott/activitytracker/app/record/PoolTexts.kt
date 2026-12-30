package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitFactors.CM_PER_M
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatDecimal
import kotlin.math.ceil
import kotlin.math.floor

/** What the Pool strip says (record/manual-entry), for the shared and the native forms. */
@Suppress("TooManyFunctions") // One per line and field, so both UIs say each the same.
object PoolTexts {
    /** The strip's title, which the save bar names a change by too. */
    val title: AppText = AppText.named("pool_strip")
    val lengths: AppText = AppText.named("detail_section_lengths")
    val meters: AppText = AppText.named("pool_unit_m")
    val yards: AppText = AppText.named("pool_unit_yd")

    /** What a screen reader calls the choice between the two. */
    val unit: AppText = AppText.named("pool_unit")
    val clear: AppText = AppText.named("pool_clear")

    /** Under the pools, once there are lengths and no pool. */
    val choosePool: AppText = AppText.named("pool_choose")

    /** The closed strip: "64 × 25 yd", "25 yd pool" with no lengths, else "None". */
    fun summary(field: PoolField): AppText {
        val pool = field.pool
        return when {
            pool != null && field.count != null -> product(field.count, pool)
            pool != null -> AppText.named("pool_alone", size(pool))
            field.count != null -> AppText.count("picture_lengths", field.count)
            else -> AppText.named("dive_none")
        }
    }

    /** "64 × 25 yd = 1,600 yd (1.46 km)", or "40 × 25 m = 1,000 m" in a form in meters; null without both. */
    fun sum(field: PoolField): AppText? {
        val pool = field.pool ?: return null
        return field.count?.let { count ->
            val product = product(count, pool)
            val meters = pool.meters(count)
            val swum =
                if (pool.inYards) AppText.named(YARDS, number(count * pool.centimeters.toDouble() / CM_PER_YARD))
                else AppText.named(METERS, AppText.whole(meters))
            if (!pool.inYards && field.units == UnitSystem.Metric) AppText.named("pool_sum", product, swum)
            else AppText.named("pool_sum_distance", product, swum, StatText.distance(meters.toDouble(), field.units))
        }
    }

    /** Where the pool is from while none was picked: "From your last swim at Kearns Aquatic Center"; null once one was. */
    fun source(field: PoolField): AppText? {
        val from = field.suggested ?: return null
        val venue = from.venue?.takeIf { it.isNotBlank() }?.let { AppText.written(it) }
        return when (from.source) {
            PoolSource.LastSwimThere ->
                if (venue == null) AppText.named("pool_from_last_there") else AppText.named("pool_from_last_at", venue)
            PoolSource.Venue -> if (venue == null) AppText.named("pool_from_this_venue") else AppText.named("pool_from_venue", venue)
            PoolSource.LastSwim -> AppText.named("pool_from_last")
        }
    }

    fun name(kind: PoolKind): AppText = kind.centimeters?.let { size(PoolSize.of(it)) } ?: AppText.named("pool_other")

    /** What a screen reader calls [kind], its unit in full: "25 meters". */
    fun spokenName(kind: PoolKind): AppText {
        val size = kind.centimeters?.let { PoolSize.of(it) } ?: return AppText.named("pool_other")
        return AppText.named(if (size.inYards) "pool_spoken_yd" else "pool_spoken_m", number(size.shown))
    }

    /** Another pool's field: "Pool length (m)". */
    fun otherLabel(field: PoolField): AppText = AppText.named(if (field.otherInYards) "pool_length_yd" else "pool_length_m")

    fun otherSpoken(field: PoolField): AppText = AppText.named(if (field.otherInYards) "pool_spoken_length_yd" else "pool_spoken_length_m")

    /** Why each can't be saved as typed, with what it takes. */
    fun wrongOther(inYards: Boolean): AppText {
        val unit = if (inYards) YARDS else METERS
        // Rounded inwards, so the numbers shown are always taken.
        val per = if (inYards) CM_PER_YARD else CM_PER_M.toDouble()
        val least = ceil(PoolField.MIN_POOL / per * HUNDREDTHS) / HUNDREDTHS
        val most = floor(PoolField.MAX_POOL / per * HUNDREDTHS) / HUNDREDTHS
        return AppText.named("pool_wrong_length", number(least), AppText.named(unit, number(most)))
    }

    val wrongLengths: AppText = AppText.named("pool_wrong_lengths", AppText.whole(1), AppText.whole(PoolField.MAX_LENGTHS))

    /** What "Check the …" calls each that can't be saved. */
    internal fun problems(field: PoolField): List<String> =
        listOfNotNull(
            "pool_name_pool".takeIf { field.needsPool },
            "pool_name_length".takeIf { field.typesOther && field.other.problem != null },
            "pool_name_lengths".takeIf { field.lengths.problem != null },
        )

    private fun product(count: Int, pool: PoolSize) = AppText.named("pool_product", AppText.whole(count), size(pool))

    private fun size(pool: PoolSize): AppText = AppText.named(if (pool.inYards) YARDS else METERS, number(pool.shown))

    private val PoolSize.shown: Double
        get() = centimeters / if (inYards) CM_PER_YARD else CM_PER_M.toDouble()

    private fun number(value: Double) = AppText.written(formatDecimal(value, 2, trimZeros = true))

    private const val METERS = "unit_pool_m"
    private const val YARDS = "unit_pool_yd"
    private const val CM_PER_YARD = UnitConversions.METERS_PER_YARD * CM_PER_M
    private const val HUNDREDTHS = 100.0
}
