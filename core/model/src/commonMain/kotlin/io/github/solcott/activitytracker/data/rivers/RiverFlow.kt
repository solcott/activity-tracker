package io.github.solcott.activitytracker.data.rivers

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.app.RiverTrend
import io.github.solcott.activitytracker.lexicon.app.RiverView
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** What a fresh reading in its runnable range says about a section (segments/whitewater-sections): below it, in it, or above it. */
enum class RiverVerdict {
    Low,
    Runnable,
    High,
}

/** Which way a gauge's flow is going over the six hours before its latest reading, as the AppView serves it (`feed.defs#riverTrend`). */
enum class FlowTrend(val value: String) {
    Rising(RiverTrend.RISING),
    Falling(RiverTrend.FALLING),
    Steady(RiverTrend.STEADY);

    companion object {
        /** The trend [value] names, or null for none or one this build doesn't know. */
        fun of(value: String?): FlowTrend? = entries.firstOrNull { it.value == value }
    }
}

/** A section's runnable range in whole litres per second, [fromLps] below [toLps]. */
@Immutable
data class FlowRange(val fromLps: Int, val toLps: Int) {
    companion object {
        /** The range [from] to [to], or null when either is missing or [from] isn't below [to]. */
        fun of(from: Int?, to: Int?): FlowRange? = if (from != null && to != null && from < to) FlowRange(from, to) else null
    }
}

/**
 * A section's latest gauge reading (segments/whitewater-sections): its flow in whole litres per second, when USGS observed it, the
 * section's runnable [range] when the mapping gives one, and the AppView's [trend]. The rule both UIs and browse rows ask is [verdict].
 */
@Immutable
data class RiverFlow(val flowLps: Int, val observedAt: Instant, val range: FlowRange? = null, val trend: FlowTrend? = null) {
    /** How old the reading is at [now]; never negative, for a reading stamped a little ahead of the device's clock. */
    fun age(now: Instant): Duration = (now - observedAt).coerceAtLeast(Duration.ZERO)

    /** Whether the reading is too old at [now] to judge the river by: [STALE_AFTER] or more. */
    fun isStale(now: Instant): Boolean = age(now) >= STALE_AFTER

    /**
     * Low below the range, High above it, Runnable in it (its ends included); null without a range or once the reading is [STALE_AFTER] old
     * at [now].
     */
    fun verdict(now: Instant): RiverVerdict? =
        range
            ?.takeUnless { isStale(now) }
            ?.let { range ->
                when {
                    flowLps < range.fromLps -> RiverVerdict.Low
                    flowLps > range.toLps -> RiverVerdict.High
                    else -> RiverVerdict.Runnable
                }
            }

    /** Where the reading sits on a bar running from none to [scaleTopLps], from 0 to 1. */
    fun share(scaleTopLps: Int): Float = (flowLps.toFloat() / scaleTopLps).coerceIn(0f, 1f)

    companion object {
        /** A reading this old or older says neither low, runnable nor high. */
        val STALE_AFTER: Duration = 3.hours

        /** [view]'s latest reading, or null when the section has no gauge or it hasn't been read in the last day. */
        fun of(view: RiverView?): RiverFlow? {
            val gauged = view?.takeUnless { it.usgsSite.isNullOrBlank() } ?: return null
            val flow = gauged.flowLps
            val at = gauged.observedAt
            return if (flow != null && at != null) {
                RiverFlow(flow, at, FlowRange.of(gauged.runnableFromLps, gauged.runnableToLps), FlowTrend.of(gauged.trend))
            } else {
                null
            }
        }
    }
}

/**
 * Flow units (segments/whitewater-sections): the lexicon's whole litres per second, cubic feet per second (US) and cubic metres per second.
 */
object FlowUnits {
    /** Litres in a cubic foot: one cfs is this many litres per second. */
    const val LITRES_PER_CUBIC_FOOT: Double = 28.316846592

    /** Litres in a cubic metre. */
    const val LITRES_PER_CUBIC_METRE: Double = 1_000.0

    fun lpsToCfs(lps: Double): Double = lps / LITRES_PER_CUBIC_FOOT

    fun cfsToLps(cfs: Double): Double = cfs * LITRES_PER_CUBIC_FOOT

    fun lpsToCubicMetres(lps: Double): Double = lps / LITRES_PER_CUBIC_METRE

    fun cubicMetresToLps(cubicMetres: Double): Double = cubicMetres * LITRES_PER_CUBIC_METRE
}

/**
 * A whitewater class on the international scale (segments/trail-attributes), written in Roman numerals wherever the app shows it: "III",
 * and with a harder rapid "III (IV)".
 */
object WhitewaterClass {
    private val NUMERALS = listOf("I", "II", "III", "IV", "V", "VI")

    /** The lowest and highest class. */
    const val MIN: Int = 1
    const val MAX: Int = 6

    /** [value] in Roman numerals ("IV"), or null outside 1 to 6. */
    fun roman(value: Int?): String? = value?.takeIf { it in MIN..MAX }?.let { NUMERALS[it - 1] }

    /** The hardest rapid's class when it is above [value]'s; null otherwise, as the lexicon gives it only then. */
    fun harder(value: Int?, hardest: Int?): Int? = hardest?.takeIf { roman(it) != null && (value == null || it > value) }

    /** The class as written: "III", "III (IV)" with a harder rapid; null without a class. */
    fun written(value: Int?, hardest: Int?): String? {
        val shown = roman(value) ?: return null
        return roman(harder(value, hardest))?.let { "$shown ($it)" } ?: shown
    }
}
