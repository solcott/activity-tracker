package io.github.solcott.activitytracker.sensors

/**
 * The Heart Rate Measurement characteristic (0x2A37) of the Bluetooth Heart Rate Service: flags, then the rate as 8 or 16 bits. Energy
 * expended and R-R intervals follow and aren't read.
 */
object HeartRateMeasurement {
    /** Readings outside this range are noise from a strap settling or slipping (record/gps-recording). */
    val plausible: IntRange = 25..250

    private const val FORMAT_16_BIT = 0x01
    private const val CONTACT_DETECTED = 0x02
    private const val CONTACT_SUPPORTED = 0x04
    private const val BYTE = 0xFF
    private const val BITS_PER_BYTE = 8

    /** The rate in beats per minute, or null for a malformed value, a strap reporting no skin contact, or an implausible rate. */
    fun bpm(value: ByteArray): Int? {
        val flags = value.firstOrNull()?.let { it.toInt() and BYTE } ?: return null
        val noContact = flags and CONTACT_SUPPORTED != 0 && flags and CONTACT_DETECTED == 0
        val wide = flags and FORMAT_16_BIT != 0
        val bpm =
            when {
                noContact -> null
                wide && value.size >= 3 -> (value[1].toInt() and BYTE) or ((value[2].toInt() and BYTE) shl BITS_PER_BYTE)
                !wide && value.size >= 2 -> value[1].toInt() and BYTE
                else -> null
            }
        return bpm?.takeIf { it in plausible }
    }
}
