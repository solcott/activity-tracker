package io.github.solcott.activitytracker.data.units

/**
 * The whole-number factors between the units records store (millimetres, centimetres, seconds) and the larger ones shown, declared once so
 * no file keeps its own copy. They are `Int`s, so whole-number arithmetic stays whole: divide a `Double` by one (or call `toDouble()` on a
 * whole operand first) for a fraction.
 */
object UnitFactors {
    const val MM_PER_CM = 10
    const val CM_PER_M = 100
    const val MM_PER_M = 1000
    const val SECONDS_PER_MINUTE = 60
    const val MINUTES_PER_HOUR = 60
    const val SECONDS_PER_HOUR = 3600
}
