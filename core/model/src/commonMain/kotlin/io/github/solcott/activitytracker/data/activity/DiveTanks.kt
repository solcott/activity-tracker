package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.data.units.UnitFactors.CM_PER_M
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import kotlin.math.roundToLong

/**
 * A common tank a diver picks by name (feed/dive-editor), standing for the water volume a record stores. The volumes are the makers' own:
 * they vary by a percent or two, and Other takes an exact one.
 */
@Suppress("MagicNumber") // Each number is its tank's volume, named by the entry.
enum class CommonTank(val milliliters: Long) {
    AL80(11_100),
    AL63(9_000),
    AL40(5_700),
    HP100(12_900),
    TenLiters(10_000),
    TwelveLiters(12_000),
    FifteenLiters(15_000);

    companion object {
        /** The tank of exactly [milliliters], or null when it's no common one. */
        fun of(milliliters: Long?): CommonTank? = entries.firstOrNull { it.milliliters == milliliters }
    }
}

/** What a dive's typed tanks say of the dive itself (feed/dive-editor). */
object DiveTanks {
    private const val MBAR_PER_BAR = 1000.0
    private const val METERS_PER_BAR = 10.0

    /** The gases of [tanks], each once, in the tanks' order; null for none, as the record leaves it out. */
    fun gases(tanks: List<ActivityDiveTank>): List<ActivityDiveGas>? =
        tanks.mapNotNull { it.gas }.distinctBy { it.oxygen to it.helium }.take(ActivityDive.MAX_GASES).ifEmpty { null }

    /**
     * The gas breathed per minute at the surface (RMV), in milliliters, over a dive of [seconds] averaging [avgDepth] centimeters: null
     * without either, or while any of [tanks] lacks its size or a pressure, since the rest alone would read low. Water density, altitude
     * and how gas compresses are left out, a few percent.
     */
    fun airUse(tanks: List<ActivityDiveTank>, avgDepth: Long?, seconds: Long?): Long? {
        val used = tanks.map(::used).takeUnless { it.isEmpty() || null in it }?.sumOf { it ?: 0.0 }
        if (avgDepth == null || seconds == null || used == null) return null
        val pressure = avgDepth.toDouble() / CM_PER_M / METERS_PER_BAR + 1
        val minutes = seconds.toDouble() / SECONDS_PER_MINUTE
        return if (minutes > 0) (used / (minutes * pressure)).roundToLong().takeIf { it > 0 } else null
    }

    /** What was breathed from [tank], in milliliters at the surface; null when its size or a pressure isn't known. */
    private fun used(tank: ActivityDiveTank): Double? =
        tank.volume?.let { size ->
            tank.startPressure?.let { start -> tank.endPressure?.let { end -> size * (start - end) / MBAR_PER_BAR } }
        }
}
