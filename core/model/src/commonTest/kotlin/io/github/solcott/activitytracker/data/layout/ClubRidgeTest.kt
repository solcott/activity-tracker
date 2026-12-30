package io.github.solcott.activitytracker.data.layout

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A club's skyline (clubs/club-page): the same for a DID for good, one of its own, sharp, and unbroken past its run's end. */
class ClubRidgeTest {
    private val dids = (0 until 200).map { "did:plc:club$it" } + listOf("did:plc:lonepeak", "did:plc:dirt", "did:web:clubs.example.com")

    private fun ranges(did: String, width: Float = ClubRidge.SPAN): List<List<Pair<Float, Float>>> {
        val ridge = ClubRidge.of(did)
        return listOf(ridge.far(width), ridge.middle(width), ridge.front(width)).map { run -> run.chunked(2) { (x, y) -> x to y } }
    }

    /** Points 0, 8, 13 and 40 of each range, worked out apart from this code. A change here gives every club a new skyline. */
    @Test
    fun aDidsSkylineNeverChanges() {
        val expected =
            mapOf(
                "did:plc:lonepeak" to
                    listOf(
                        listOf(0f to .4906f, 42.09f to .2665f, 80.35f to .4416f, 263.17f to .0680f),
                        listOf(0f to .6442f, 61.20f to .3956f, 101.57f to .5701f, 335.85f to .4805f),
                        listOf(0f to .9066f, 77.92f to .6380f, 152.83f to .8374f, 518.37f to .7294f),
                    ),
                "did:plc:dirt" to
                    listOf(
                        listOf(0f to .4363f, 54.79f to .2621f, 99.90f to .4085f, 313.16f to .0859f),
                        listOf(0f to .7281f, 71.29f to .3443f, 120.74f to .6464f, 390.82f to .3630f),
                        listOf(0f to .9210f, 101.54f to .6743f, 155.29f to .8762f, 523.31f to .6463f),
                    ),
                "did:plc:sandy" to
                    listOf(
                        listOf(0f to .5344f, 57.46f to .2569f, 83.76f to .4207f, 252.49f to .2476f),
                        listOf(0f to .6316f, 84.87f to .4241f, 136.41f to .5943f, 426.03f to .3675f),
                        listOf(0f to .8588f, 96.58f to .6377f, 177.21f to .8557f, 529.30f to .6779f),
                    ),
            )
        expected.forEach { (did, wanted) ->
            ranges(did).zip(wanted).forEach { (points, some) ->
                listOf(0, 8, 13, 40).zip(some).forEach { (index, point) ->
                    assertEquals(point.first, points[index].first, 0.05f, "$did x $index")
                    assertEquals(point.second, points[index].second, 0.001f, "$did y $index")
                }
            }
        }
    }

    @Test fun noTwoClubsShareASkyline() = assertEquals(dids.size, dids.map { ranges(it) }.toSet().size)

    @Test
    fun everyPointIsInsideTheRidgeAndTheRangesFillTheRun() {
        dids.forEach { did ->
            ranges(did).forEach { points ->
                assertTrue(points.all { (_, y) -> y > 0f && y < 1f }, did)
                assertEquals(0f, points.first().first)
                assertEquals(ClubRidge.SPAN, points.last().first, 0.01f)
                assertTrue(points.zipWithNext().all { (a, b) -> a.first < b.first }, did)
            }
        }
    }

    /** A slope is eight facets, so every sixteenth point from the eighth is a summit: higher than all of both its slopes. */
    @Test
    fun summitsAreCorners() {
        dids.forEach { did ->
            ranges(did).forEach { points ->
                (8 until points.size step 16).forEach { summit ->
                    val slopes = (summit - 8..summit + 8).filter { it != summit }
                    assertTrue(slopes.all { points[it].second > points[summit].second }, "$did at $summit")
                }
            }
        }
    }

    @Test
    fun aWiderWindowGoesOnMirroredWithoutAStep() {
        val (run) = ranges("did:plc:lonepeak")
        val (wide) = ranges("did:plc:lonepeak", width = 3_000f)
        assertEquals(run, wide.take(run.size))
        assertEquals(ClubRidge.SPAN * 3, wide.last().first, 0.01f)
        assertTrue(wide.zipWithNext().all { (a, b) -> a.first < b.first })
        // The point after the seam is as high as the one before it.
        assertEquals(wide[run.size - 2].second, wide[run.size].second)
    }

    @Test
    fun theSunStandsInTheWindowAndShowsOverTheFarRange() {
        dids.forEach { did ->
            listOf(320f, 393f, 1_440f).forEach { width ->
                val ridge = ClubRidge.of(did)
                val x = ridge.sunX(width)
                val y = ridge.sunY(width, 156f)
                assertTrue(x > ClubRidge.SUN_SIZE / 2 && x < width - ClubRidge.SUN_SIZE / 2, "$did at $width: $x")
                assertTrue(y >= ClubRidge.SUN_SIZE / 2, "$did at $width: $y")
                // The range under the sun's middle is lower than its middle.
                val under = ridge.far(width).chunked(2).minBy { kotlin.math.abs(it[0] - x) }[1] * 156f
                assertTrue(under > y, "$did at $width: the range at $under covers the sun at $y")
            }
        }
    }
}
