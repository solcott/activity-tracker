package io.github.solcott.activitytracker.data.layout

import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * The three mountain ranges at the foot of a club's header when it has no cover photo (clubs/club-page): a skyline of the club's own, drawn
 * from its DID alone, so it is the same at every visit, on every platform and after a new name. Both UIs draw what this places.
 *
 * Each range is a run of points as `x, y` pairs over [SPAN]: `x` in dp, `y` a fraction of the height from the top. Summits and saddles are
 * joined by straight, broken facets, never curves. Changing anything here gives every club a new skyline, which `ClubRidgeTest` guards.
 */
@Immutable
class ClubRidge private constructor(private val runs: List<List<Float>>) {
    /** The range behind, highest, across a window [width] dp wide. */
    fun far(width: Float): List<Float> = across(runs[0], width)

    /** The range between, across a window [width] dp wide. */
    fun middle(width: Float): List<Float> = across(runs[1], width)

    /** The range in front, lowest and calmest, across a window [width] dp wide. */
    fun front(width: Float): List<Float> = across(runs[2], width)

    /**
     * Where the sun stands across a window [width] dp wide, on a day with a club event: over the far range's highest saddle that has room
     * for it, so some of it always shows between two summits.
     */
    fun sunX(width: Float): Float = sunSaddle(width).first

    /** How far down the ridge the sun's middle is, in a ridge [height] dp tall, in a window [width] dp wide. */
    fun sunY(width: Float, height: Float): Float = (sunSaddle(width).second * height - SUN_LIFT).coerceAtLeast(SUN_SIZE / 2)

    private fun sunSaddle(width: Float): Pair<Float, Float> {
        val points = far(width).chunked(2) { (x, y) -> x to y }
        val saddles =
            points.indices.filter { index ->
                val (x, y) = points[index]
                x in SUN_SIZE..(width - SUN_SIZE) && isSaddle(points, index, x, y)
            }
        return saddles.map { points[it] }.minByOrNull { it.second } ?: points.minBy { abs(it.first - width / 2) }
    }

    /** Whether the point at [index] is the lowest within half the nearest two summits can stand apart, so a facet's notch isn't one. */
    private fun isSaddle(points: List<Pair<Float, Float>>, index: Int, x: Float, y: Float): Boolean {
        val reach = FAR.apart.start / 2
        val before = points.subList(0, index).asReversed().takeWhile { x - it.first <= reach }
        val after = points.subList(index + 1, points.size).takeWhile { it.first - x <= reach }
        return before.isNotEmpty() && after.isNotEmpty() && (before + after).all { it.second <= y }
    }

    /** One range's shape: how far apart its summits stand in dp, how high they and its saddles are, and how broken its slopes are. */
    private class Range(
        val apart: ClosedFloatingPointRange<Float>,
        val summits: ClosedFloatingPointRange<Float>,
        val saddles: ClosedFloatingPointRange<Float>,
        val roughness: Float,
    )

    companion object {
        /** How wide one run is in dp; a wider window goes on with the run mirrored, then the run again. */
        const val SPAN: Float = 1200f

        /** The sun's width in dp. */
        const val SUN_SIZE: Float = 50f

        /** How far over its saddle the sun's middle is, in dp. */
        private const val SUN_LIFT = 12f

        /** The height the facets are broken at, in dp: a phone's ridge. */
        private const val HEIGHT = 156f

        /** How many times each slope is halved: eight facets a slope. */
        private const val ROUNDS = 3

        private val FAR = Range(apart = 80f..140f, summits = 0.05f..0.28f, saddles = 0.42f..0.56f, roughness = 0.20f)
        private val MIDDLE = Range(apart = 110f..180f, summits = 0.34f..0.50f, saddles = 0.62f..0.74f, roughness = 0.16f)
        private val FRONT = Range(apart = 140f..230f, summits = 0.60f..0.73f, saddles = 0.84f..0.93f, roughness = 0.12f)

        /** The skyline of the club whose DID is [did]. */
        fun of(did: String): ClubRidge {
            val random = Mulberry32(fnv1a(did))
            return ClubRidge(listOf(FAR, MIDDLE, FRONT).map { run(it, random) })
        }

        /** [run] from the window's leading edge to at least [width], every other time mirrored, so the runs meet without a step. */
        private fun across(run: List<Float>, width: Float): List<Float> = buildList {
            val points = run.chunked(2) { (x, y) -> x to y }
            var start = 0f
            var mirrored = false
            do {
                val placed = if (mirrored) points.asReversed().map { (x, y) -> SPAN - x to y } else points
                placed.drop(if (start == 0f) 0 else 1).forEach { (x, y) ->
                    add(start + x)
                    add(y)
                }
                start += SPAN
                mirrored = !mirrored
            } while (start < width)
        }

        private fun run(range: Range, random: Mulberry32): List<Float> {
            val corners = corners(range, random)
            return buildList {
                corners.zipWithNext().forEach { (from, to) ->
                    val slope = broken(from, to, range.roughness, random)
                    slope.dropLast(1).forEach { addAll(listOf(it.x, it.y / HEIGHT)) }
                }
                addAll(listOf(corners.last().x, corners.last().y / HEIGHT))
            }
        }

        /** The run's saddles and summits in turn, in dp, from one saddle at its start to another at its end. */
        private fun corners(range: Range, random: Mulberry32): List<Corner> {
            // The gaps drawn at random, then stretched together so the last ends on the run's end.
            val gaps = mutableListOf<Float>()
            while (gaps.sum() + range.apart.start <= SPAN) gaps += random.within(range.apart)
            val stretch = SPAN / gaps.sum()
            var x = 0f
            return buildList {
                add(Corner(0f, random.within(range.saddles) * HEIGHT))
                gaps.forEachIndexed { index, drawn ->
                    val gap = drawn * stretch
                    // A summit leans one way or the other, never past the middle third.
                    add(Corner(x + gap * random.within(LEAN), random.within(range.summits) * HEIGHT))
                    x = if (index == gaps.lastIndex) SPAN else x + gap
                    add(Corner(x, random.within(range.saddles) * HEIGHT))
                }
            }
        }

        private val LEAN = 0.36f..0.64f

        /**
         * The slope between two corners as straight facets: each halved [ROUNDS] times, its middle moved by up to [roughness] of the
         * facet's length, more often down than up so the slope sags and its summit stays sharp, but never past the slope's own ends, so a
         * summit stays the highest point and a saddle the lowest.
         */
        private fun broken(from: Corner, to: Corner, roughness: Float, random: Mulberry32): List<Corner> {
            val top = minOf(from.y, to.y) + EDGE
            val foot = maxOf(from.y, to.y) - EDGE
            var points = listOf(from, to)
            repeat(ROUNDS) {
                points =
                    points.zipWithNext().flatMap { (a, b) ->
                        val length = sqrt((b.x - a.x) * (b.x - a.x) + (b.y - a.y) * (b.y - a.y))
                        val moved = random.within(BREAK) * roughness * length
                        listOf(a, Corner((a.x + b.x) / 2, ((a.y + b.y) / 2 + moved).coerceIn(top, foot)))
                    } + to
            }
            return points
        }

        /** How far a facet's middle moves, as a share of its roughness: down is more. */
        private val BREAK = -0.4f..1f

        /** How far inside a slope's ends its broken points stay, in dp. */
        private const val EDGE = 1f

        /** A 32-bit FNV-1a hash of [text]'s characters. */
        private fun fnv1a(text: String): Int = text.fold(FNV_OFFSET) { hash, c -> (hash xor c.code) * FNV_PRIME }

        private const val FNV_OFFSET = -2128831035 // 0x811C9DC5
        private const val FNV_PRIME = 16777619
    }

    private class Corner(val x: Float, val y: Float)
}

/**
 * The mulberry32 generator, written out so a seed gives the same numbers on every platform and in every version, which `kotlin.random` and
 * the platforms' own don't promise.
 */
@Suppress("MagicNumber") // The generator's own constants.
private class Mulberry32(private var state: Int) {
    /** The next number from 0 up to 1. */
    fun next(): Float {
        state += 0x6D2B79F5
        var t = (state xor (state ushr 15)) * (1 or state)
        t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
        // 24 bits, as many as a Float holds, so it never rounds up to 1.
        return ((t xor (t ushr 14)) ushr 8) / 16777216f
    }

    fun within(range: ClosedFloatingPointRange<Float>): Float = range.start + next() * (range.endInclusive - range.start)
}
