package io.github.solcott.activitytracker.lexicon

import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.random.Random
import kotlin.time.Clock

/**
 * Timestamp identifier used as a record key. Generating rkeys client-side makes repo writes idempotent: a retried `putRecord` with the same
 * TID overwrites instead of duplicating.
 */
object Tid {
    private const val ALPHABET = "234567abcdefghijklmnopqrstuvwxyz"

    // 64-bit layout: 53 bits of microseconds, then a 10-bit clock id; base32-sortable as 13 chars of 5 bits.
    private const val CLOCK_ID_BITS = 10
    private const val LENGTH = 13
    private const val BITS_PER_CHAR = 5
    private const val CHAR_MASK = (1L shl BITS_PER_CHAR) - 1
    private const val MICROS_PER_SECOND = 1_000_000L
    private const val NANOS_PER_MICRO = 1_000
    private const val CLOCK_ID_MASK = (1 shl CLOCK_ID_BITS) - 1
    private const val MAX_MICROS = (1L shl 53) - 1

    private val clockId = Random.nextInt(0, 1 shl CLOCK_ID_BITS)

    // Advanced only by compare-and-set, so threads asking in the same microsecond, or after the clock went back, still get distinct TIDs.
    @OptIn(ExperimentalAtomicApi::class) private val last = AtomicLong(0L)

    @OptIn(ExperimentalAtomicApi::class)
    fun next(clock: Clock = Clock.System): String {
        val now = clock.now()
        val nowMicros = now.epochSeconds * MICROS_PER_SECOND + now.nanosecondsOfSecond / NANOS_PER_MICRO
        while (true) {
            val prev = last.load()
            val micros = maxOf(nowMicros, prev + 1)
            if (last.compareAndSet(prev, micros)) return encode((micros shl CLOCK_ID_BITS) or clockId.toLong())
        }
    }

    /**
     * The TID of [micros] (microseconds since the epoch, at most 53 bits) and [clockId] (its low 10 bits): a key chosen ahead from what it
     * names, such as one occurrence of a club event series, so writing it again is idempotent.
     */
    fun of(micros: Long, clockId: Int): String {
        require(micros in 0..MAX_MICROS) { "TID time out of range: $micros" }
        return encode((micros shl CLOCK_ID_BITS) or (clockId and CLOCK_ID_MASK).toLong())
    }

    /** Whether [value] is a TID as the lexicon's `tid` format defines it: 13 base32-sortable chars, the first with its top bit clear. */
    fun isValid(value: String): Boolean =
        value.length == LENGTH && value.all { it in ALPHABET } && value[0] in ALPHABET.substring(0, ALPHABET.length / 2)

    internal fun encode(value: Long): String {
        val chars = CharArray(LENGTH)
        var v = value
        for (i in LENGTH - 1 downTo 0) {
            chars[i] = ALPHABET[(v and CHAR_MASK).toInt()]
            v = v ushr BITS_PER_CHAR
        }
        return chars.concatToString()
    }
}
