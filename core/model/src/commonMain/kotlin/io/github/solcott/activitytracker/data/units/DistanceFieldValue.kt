package io.github.solcott.activitytracker.data.units

/**
 * A distance in a text field the athlete edits, in their unit (km or mi): written ungrouped, so [parse] reads back what [format] wrote, and
 * read with either decimal separator ([parseDecimal]).
 */
object DistanceFieldValue {
    /** [meters] in [units]' distance unit, rounded to [decimals], with [separator] and, when [trimZeros], no trailing zeros. */
    fun format(meters: Double, units: UnitSystem, decimals: Int, trimZeros: Boolean = false, separator: Char = decimalSeparator()): String =
        formatDecimal(UnitConversions.toDistanceUnit(meters, units), decimals, trimZeros, separator, grouping = null)

    /** Typed [text] in [units]' distance unit as meters; null when it isn't a number. Negative text reads as a negative distance. */
    fun parse(text: String, units: UnitSystem): Double? = parseDecimal(text)?.let { UnitConversions.fromDistanceUnit(it, units) }
}
