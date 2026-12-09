package io.github.solcott.activitytracker.lexicon.formy

/**
 * The value formats of `space.for-my.activity` (feed/formy-activities) that its JSON can't type: decimal strings for non-integer measures,
 * and the altitude stream beside the polyline. Another app writes these, so every reader here answers a malformed value with null rather
 * than failing the record.
 */
object FormyValues {
    // A decimal string as the lexicon gives it ('51214.6', '25'): no sign but a leading minus, no exponent, no spaces.
    private val DECIMAL = Regex("-?[0-9]+(\\.[0-9]+)?")

    /** [value] as a number, or null when it's absent or not a plain decimal string (`+1`, `1e4`, `NaN`, `.5`). */
    fun decimal(value: String?): Double? {
        if (value == null || value.length > MAX_DECIMAL_LENGTH || !DECIMAL.matches(value)) return null
        return value.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    /** [value] as a decimal string, as writers publish one: up to [decimals] places, trailing zeros dropped. */
    fun decimalString(value: Double, decimals: Int = 2): String {
        require(value.isFinite()) { "not a finite number: $value" }
        var scale = 1L
        repeat(decimals) { scale *= DECIMAL_BASE }
        val scaled = kotlin.math.round(value * scale).toLong()
        val negative = scaled < 0
        val abs = if (negative) -scaled else scaled
        val whole = abs / scale
        val fraction = (abs % scale).toString().padStart(decimals, '0').trimEnd('0')
        val text = if (fraction.isEmpty()) whole.toString() else "$whole.$fraction"
        return if (negative && abs != 0L) "-$text" else text
    }

    /**
     * The altitude stream [encoded] holds, in whole metres, when it decodes and has [points] values (the polyline's point count); else
     * null, as the lexicon tells readers to ignore one whose count differs.
     */
    fun altitude(encoded: String?, points: Int?): List<Int>? {
        if (encoded == null || points == null) return null
        return decodeSigned(encoded)?.takeIf { it.size == points }?.runningReduce(Int::plus)
    }

    /** [metres] as the lexicon's altitude stream: the first value, then deltas, each a polyline signed varint with no scaling. */
    fun encodeAltitude(metres: List<Int>): String = buildString {
        var previous = 0
        for ((i, value) in metres.withIndex()) {
            appendSigned(if (i == 0) value else value - previous)
            previous = value
        }
    }

    /** How many points the precision-5 polyline [encoded] holds, or null when it's malformed (a cut-off value, or an odd count). */
    fun polylinePoints(encoded: String?): Int? {
        val values = encoded?.let(::decodeSigned)?.size ?: return null
        return if (values % 2 == 0) values / 2 else null
    }

    // The polyline format: each value zigzag-encoded, in 5-bit chunks from the lowest, 0x20 meaning more follow, each chunk plus 63 ('?').
    // Written here rather than with spatialk's PolylineEncoding (core/location): that reads coordinate pairs only, and the altitude
    // stream is one value per point with no 1e5 scaling.
    private fun decodeSigned(encoded: String): List<Int>? {
        val values = ArrayList<Int>()
        var result = 0L
        var shift = 0
        var valid = true
        var i = 0
        while (valid && i < encoded.length) {
            val chunk = encoded[i++].code - CHUNK_OFFSET
            if (chunk !in 0..CHUNK_MAX || shift > MAX_SHIFT) {
                valid = false
            } else {
                result = result or ((chunk and CHUNK_MASK).toLong() shl shift)
                if (chunk and MORE_CHUNKS != 0) {
                    shift += CHUNK_BITS
                } else {
                    val value = if (result and 1L != 0L) (result shr 1).inv() else result shr 1
                    valid = value in Int.MIN_VALUE..Int.MAX_VALUE
                    if (valid) values += value.toInt()
                    result = 0
                    shift = 0
                }
            }
        }
        return values.takeIf { valid && shift == 0 && result == 0L }
    }

    private fun StringBuilder.appendSigned(value: Int) {
        var v = if (value < 0) (value.toLong() shl 1).inv() else value.toLong() shl 1
        while (v >= MORE_CHUNKS) {
            append(((MORE_CHUNKS or (v and CHUNK_MASK.toLong()).toInt()) + CHUNK_OFFSET).toChar())
            v = v shr CHUNK_BITS
        }
        append((v.toInt() + CHUNK_OFFSET).toChar())
    }

    private const val MAX_DECIMAL_LENGTH = 64
    private const val DECIMAL_BASE = 10L
    private const val CHUNK_OFFSET = 63
    private const val CHUNK_MAX = 63
    private const val CHUNK_MASK = 0x1f
    private const val MORE_CHUNKS = 0x20
    private const val CHUNK_BITS = 5
    private const val MAX_SHIFT = 30
}
