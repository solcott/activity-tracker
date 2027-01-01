package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.RouteShape
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.toImmutableList

/**
 * Starred segments (segments/segment-favorites): rows led by the segment's line, with the athlete's own best and the filled star, and a
 * gone segment.
 */
@OptIn(ExperimentalTestApi::class)
class StarredSegmentsUiTest {
    @Test
    fun eachRowOpensItsSegmentAndItsStarUnstarsIt() = runComposeUiTest {
        val events = mutableListOf<StarredSegmentsEvent>()
        val state = StarredSegmentsSamples.all.getValue(SampleKind.LOADED)
        setContent { AppPreview { StarredSegmentsUi(state.copy(eventSink = { events += it })) } }
        onNodeWithText("Flagstaff Climb").assertExists()
        onNodeWithContentDescription("Unstar Flagstaff Climb").performClick()
        assertEquals(StarredSegmentsEvent.Unstar(StarredSegmentsSamples.segments[1].uri), events.last())
        onNodeWithText("Flagstaff Climb").performClick()
        assertEquals(StarredSegmentsEvent.Open(StarredSegmentsSamples.segments[1].uri), events.last())
    }

    @Test
    fun aGoneSegmentSaysSoAndStillUnstars() = runComposeUiTest {
        setContent { AppPreview { StarredSegmentsUi(StarredSegmentsSamples.variants.getValue("unavailable")) } }
        onNodeWithText("This segment is no longer available").assertExists()
        onNodeWithContentDescription("Unstar segment").assertExists()
    }

    @Test
    fun aRowReadsItsRatingWordsAndOwnBestOnce() = runComposeUiTest {
        setContent { AppPreview { StarredSegmentsUi(StarredSegmentsSamples.variants.getValue("ratings")) } }
        val row = onNode(hasText("Ridge Trail") and hasClickAction()).fetchSemanticsNode().config
        assertEquals(listOf("Intermediate"), row[SemanticsProperties.ContentDescription])
        assertEquals(listOf("Ridge Trail", "Ride", "1.60 km", "4:05", "Your best"), row[SemanticsProperties.Text].map { it.text })
        val unrated = onNode(hasText("Flagstaff Climb") and hasClickAction()).fetchSemanticsNode().config
        assertNull(unrated.getOrNull(SemanticsProperties.ContentDescription), "an unrated line isn't read out")
    }

    @Test
    fun onlyRankedSegmentsSayWhetherTheyHaveATime() = runComposeUiTest {
        setContent { AppPreview { StarredSegmentsUi(StarredSegmentsSamples.variants.getValue("bests")) } }
        fun words(name: String) =
            onNode(hasText(name) and hasClickAction()).fetchSemanticsNode().config[SemanticsProperties.Text].drop(3).map { it.text }
        assertEquals(listOf("No time yet"), words("Notch Road Climb"))
        assertEquals(listOf("56.2", "Your best lap"), words("Boulder Cycle Circuit"))
        assertEquals(emptyList(), words("Valley Velodrome"))
    }

    @Test
    fun theTimeStandsBesideTheNameUntilThereIsNoRoom() = runComposeUiTest {
        var scale by mutableFloatStateOf(1f)
        setContent {
            AppPreview {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = scale)) {
                    Box(Modifier.size(400.dp, 2_000.dp)) { StarredSegmentsUi(StarredSegmentsSamples.variants.getValue("ratings")) }
                }
            }
        }
        fun bounds(text: String) = onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val tile = onAllNodesWithTag(TestTags.SEGMENT_TILE, useUnmergedTree = true)
        assertTrue(bounds("4:05").left >= bounds("Ridge Trail").left + LEAST_NAME, "4:05 is beside its name")
        // Beside its time this name would take three lines or more.
        val long = bounds("Mount Sanitas to Lion's Lair Full Traverse")
        assertTrue(bounds("1:02:45").top >= long.bottom, "the time goes under the long name")
        assertEquals(long.left, bounds("1:02:45").left)
        assertTrue(bounds("Ridge Trail").left > tile[0].fetchSemanticsNode().boundsInRoot.right)

        scale = 2f
        waitForIdle()
        assertTrue(bounds("Ridge Trail").top >= tile[0].fetchSemanticsNode().boundsInRoot.bottom, "the words go under the tile")
        assertTrue(bounds("4:05").top >= bounds("1.60 km").bottom, "the time goes under the length")
        assertEquals(bounds("Ridge Trail").left, bounds("4:05").left)
        val star = onNodeWithContentDescription("Unstar Ridge Trail").fetchSemanticsNode().boundsInRoot
        assertTrue(star.top < tile[0].fetchSemanticsNode().boundsInRoot.bottom, "the star stays level with the tile")
    }

    @Test
    fun noWordOfANameBreaksApart() = runComposeUiTest {
        var width by mutableFloatStateOf(0f)
        var scale by mutableFloatStateOf(1f)
        setContent {
            AppPreview {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = scale)) {
                    // A new page for each size, so every text's layout is its own.
                    key(width, scale) {
                        Box(Modifier.size(width.dp, 3_000.dp)) {
                            StarredSegmentsUi(StarredSegmentsSamples.variants.getValue("bests"))
                        }
                    }
                }
            }
        }
        val name = "Breckenridge Switchbacks"
        for (dp in listOf(360f, 380f, 400f, 412f)) {
            for (size in listOf(1f, 1.15f, 1.29f, 1.3f, 2f)) {
                width = dp
                scale = size
                waitForIdle()
                onNode(hasScrollToIndexAction()).performScrollToNode(hasText(name))
                val layouts = mutableListOf<TextLayoutResult>()
                onNodeWithText(name, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                val layout = layouts.single()
                val ends = (0 until layout.lineCount - 1).map { layout.getLineEnd(it) }
                assertTrue(ends.all { name[it - 1] == ' ' }, "$name breaks at $ends, $dp dp wide at $size")
            }
        }
    }

    @Test
    fun scrollingLongLinesWorksEachOutOnce() = runComposeUiTest {
        val drawn = mutableListOf<String>()
        val shapes = SegmentTileShapes { line, side, pad -> RouteShape.ofSegment(line, side, side, pad).also { drawn += line } }
        val stars =
            List(ROWS) { row ->
                val line =
                    SegmentGeometry.encodePolyline(List(POINTS) { GeoPoint(40.0 + it * 1e-5, -105.0 + row * 1e-3 + sin(it / 50.0) * 1e-3) })
                val star = StarredSegmentsSamples.segments.first()
                val segment = checkNotNull(star.segment)
                star.copy(
                    uri = AtUri("at://did:plc:alice/app.activitytracker.feed.segment/3klong$row"),
                    segment = segment.copy(record = segment.record.copy(line = line)),
                )
            }
        val state = StarredSegmentsState(PagedStates.end(stars.toImmutableList(), Unit), eventSink = {})
        setContent { AppPreview { Box(Modifier.size(400.dp, 700.dp)) { StarredSegmentsList(state, shapes) } } }
        val list = onNode(hasScrollToIndexAction())
        repeat(2) {
            for (row in 0 until ROWS) list.performScrollToIndex(row)
            for (row in ROWS - 1 downTo 0) list.performScrollToIndex(row)
        }
        assertEquals(ROWS, drawn.size)
        assertEquals(ROWS, drawn.toSet().size)
    }

    private companion object {
        const val LEAST_NAME = 100f
        const val ROWS = 30
        const val POINTS = 3_000
    }
}
