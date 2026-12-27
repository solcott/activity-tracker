package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.LocalReducedMotion
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import io.github.solcott.activitytracker.app.ui.theme.WebChromeLight
import io.github.solcott.activitytracker.data.layout.SkyRanges
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.toImmutableList

/** The web sky's ranges drawn from the athlete's weeks (ui/web-shell): their peaks, their label, their words and their grow-in. */
@OptIn(ExperimentalTestApi::class)
class SkyWeekTest {
    private val names = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    private fun days(minutes: List<Int>, today: Int = 6) =
        minutes
            .mapIndexed { i, m ->
                val hours = if (m >= 60) "${m / 60} h ${m % 60} m" else "$m m"
                SkyDay(names[i], m, "${names[i]} · $hours", toCome = i > today)
            }
            .toImmutableList()

    /** Friday's ride: 45, 72, nothing, 50 and a 95-minute ride today, Friday; last week's busiest day an hour. */
    private val fridaysRide =
        SkyWeek(
            thisWeek = days(listOf(45, 72, 0, 50, 95, 0, 0), today = 4),
            lastWeek = days(listOf(30, 0, 60, 0, 40, 20, 0)),
            description = "This week: 4 activities, 4 h 22 m. Last week: 4 activities, 2 h 30 m",
        )

    private val onePx = Density(1f)

    @Test
    fun fridaysRideIsTheTallestPeakAndTheDaysToComeAreGround() {
        val shares = skyShares(fridaysRide)
        val span = SkySpan.of(1440f, compact = false, onePx)
        val height = 120f
        val ground = height * GROUND
        val near = weekRange(shares.thisWeek, NEAR_TOP, span, height, ground)
        // Ground at each day's edge, a summit at each day's middle.
        val summits = near.filterIndexed { i, _ -> i % 2 == 1 }
        assertEquals(7, summits.size)
        // The content's 1040dp, centred, lined up with the cards.
        assertEquals(200f, span.start)
        assertEquals(1240f, span.end)
        summits.forEachIndexed { day, summit -> assertEquals(200f + (day + 0.5f) * 1040f / 7, summit.x, 0.01f) }
        assertEquals(4, summits.indices.minBy { summits[it].y }, "Friday is the tallest")
        assertEquals(height * (1 - NEAR_TOP), summits[4].y, 0.01f)
        listOf(2, 5, 6).forEach { assertEquals(ground, summits[it].y, "day $it is flat") }
    }

    @Test
    fun aShortWeekIsMeasuredAgainstAnHour() {
        val week = SkyWeek(days(listOf(20, 0, 10, 0, 0, 0, 0)), days(List(7) { 0 }), "")
        val shares = skyShares(week)
        assertEquals(1f / 3, shares.thisWeek[0], 0.001f)
        val height = 120f
        val ground = height * GROUND
        val tallest = ground - SkyRanges.peakY(1f, NEAR_TOP, height, ground)
        assertEquals(tallest / 3, ground - SkyRanges.peakY(shares.thisWeek[0], NEAR_TOP, height, ground), 0.01f)
    }

    @Test
    fun onAPhoneTheWeekSpansTheWindowWithNoFoothills() {
        val span = SkySpan.of(390f, compact = true, onePx)
        assertEquals(0f, span.start)
        assertEquals(390f, span.end)
        val none = foothills(span, 390f, 72f, 64f, FoothillStyle.Near, 56f)
        assertTrue(none.left.isEmpty() && none.right.isEmpty())
    }

    @Test
    fun fromSixHundredDpLowFoothillsCarryTheRangesToTheEdges() {
        val span = SkySpan.of(1440f, compact = false, onePx)
        val height = 120f
        val ground = height * GROUND
        FoothillStyle.entries.forEach { style ->
            val hills = foothills(span, 1440f, height, ground, style, style.step.value)
            // Two or three peaks in each 200dp margin, reaching the window's edges, the first slope from the week's edge.
            val summits = hills.left.filter { it.y < ground }
            assertTrue(summits.size in 2..4, "$style: ${summits.size} foothills on the left")
            assertTrue(hills.left.first().x <= 0f && hills.right.last().x >= 1440f)
            // The innermost foothill's summit stands half a step out, so its slope starts at the week's edge.
            assertEquals(span.start - style.step.value / 2, hills.left.last().x, 0.01f)
            assertEquals(span.end + style.step.value / 2, hills.right.first().x, 0.01f)
            // Never taller than the style's share of the height, and lower towards the edge.
            assertTrue((hills.left + hills.right).all { it.y >= height * (1 - style.top) - 0.01f })
            val week = weekRange(List(7) { 0f }, NEAR_TOP, span, height, ground, hills)
            assertEquals(week.sortedBy { it.x }, week, "$style: in order across the window")
        }
        assertEquals(null, span.dayAt(100f), "the foothills select no day")
        assertEquals(4, span.dayAt(span.dayX(4)))
    }

    @Test
    fun theDotSitsOnTheDrawnSummit() {
        val height = 120f
        val ground = height * GROUND
        val peak = SkyRanges.peakY(1f, NEAR_TOP, height, ground)
        // The round's midpoint between two valleys: a quarter of the way to each neighbour from the control point, eased.
        val start = peak + (ground - peak) * EASE
        assertEquals(0.25f * start + 0.5f * peak + 0.25f * start, SkyRanges.summitY(1f, NEAR_TOP, height, ground), 0.01f)
    }

    /** The week the ranges show, which a test may change. */
    private var shownWeek by mutableStateOf(fridaysRide)

    /** Shows [week]'s ranges 1000dp wide, and gives where its days sit, in the test's pixels. */
    private fun ComposeUiTest.showRanges(week: SkyWeek): SkySpan {
        shownWeek = week
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    Box(Modifier.requiredSize(1000.dp, 120.dp)) {
                        WeekRanges(
                            shownWeek,
                            WebChromeLight,
                            compact = false,
                            grown = false,
                            onGrow = {},
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
        return SkySpan.of(with(density) { 1000.dp.toPx() }, compact = false, density)
    }

    private fun describes(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text)

    @Test
    fun pointingAtFridayShowsItsLabelAndLeavingHidesIt() = runComposeUiTest {
        val span = showRanges(fridaysRide)
        val node = onNodeWithTag(TestTags.SKY_WEEK)
        node.performMouseInput { moveTo(Offset(span.dayX(4), 60f)) }
        node.assert(describes("Fri · 1 h 35 m"))
        onAllNodesWithTag(TestTags.SKY_DAY_LABEL, useUnmergedTree = true).assertCountEquals(1)
        node.performMouseInput { moveTo(Offset(span.dayX(1), 60f)) }
        node.assert(describes("Tue · 1 h 12 m"))
        node.performMouseInput { exit() }
        onAllNodesWithTag(TestTags.SKY_DAY_LABEL, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun aDayToComeShowsNoLabel() = runComposeUiTest {
        val span = showRanges(fridaysRide)
        onNodeWithTag(TestTags.SKY_WEEK).performMouseInput { moveTo(Offset(span.dayX(5), 60f)) }
        onAllNodesWithTag(TestTags.SKY_DAY_LABEL, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun theKeyboardMovesAlongTheDaysUpToToday() = runComposeUiTest {
        showRanges(fridaysRide)
        val node = onNodeWithTag(TestTags.SKY_WEEK)
        node.requestFocus()
        node.assert(describes("Fri · 1 h 35 m"))
        node.performKeyInput {
            pressKey(Key.DirectionLeft)
            pressKey(Key.DirectionLeft)
        }
        node.assert(describes("Wed · 0 m"))
        // Never past today.
        node.performKeyInput { repeat(4) { pressKey(Key.DirectionRight) } }
        node.assert(describes("Fri · 1 h 35 m"))
    }

    @Test
    fun aChangedWeekKeepsTheLabelAndTheKeys() = runComposeUiTest {
        showRanges(fridaysRide)
        val node = onNodeWithTag(TestTags.SKY_WEEK)
        node.requestFocus()
        node.performKeyInput { pressKey(Key.DirectionLeft) }
        node.assert(describes("Thu · 50 m"))
        // A save lands: the same week with Thursday longer.
        shownWeek = fridaysRide.copy(thisWeek = days(listOf(45, 72, 0, 80, 95, 0, 0), today = 4))
        node.assert(describes("Thu · 1 h 20 m"))
        node.performKeyInput { pressKey(Key.DirectionRight) }
        node.assert(describes("Fri · 1 h 35 m"))
    }

    @Test
    fun aWeekStillLoadingIsGroundWithNothingToPointAtOrRead() = runComposeUiTest {
        showRanges(SkyWeek.Pending)
        onAllNodesWithTag(TestTags.SKY_WEEK).assertCountEquals(0)
        assertTrue(skyShares(SkyWeek.Pending).thisWeek.isEmpty())
        val span = SkySpan.of(1000f, compact = false, onePx)
        assertEquals(listOf(Offset(span.start, 90f), Offset(span.end, 90f)), weekRange(emptyList(), NEAR_TOP, span, 100f, 90f))
    }

    @Test
    fun theRangesDescribeTheWeekAndTheDefaultRangesStayDecorative() = runComposeUiTest {
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalWebChrome provides WebChrome(), LocalReducedMotion provides true) {
                    Column(Modifier.requiredSize(1000.dp, 800.dp)) {
                        AppTopBar(title = "Following", skyWeek = fridaysRide)
                        AppTopBar(title = "Clubs")
                    }
                }
            }
        }
        // Only the week's ranges are a node of their own: the default ranges draw nothing a screen reader reaches.
        onAllNodesWithTag(TestTags.SKY_WEEK).assertCountEquals(1)
        onNodeWithTag(TestTags.SKY_WEEK)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(fridaysRide.description)))
    }

    /** The days' heights for a [target] a test may change, grown in on the main clock. */
    private fun ComposeUiTest.grow(
        target: () -> SkyShares,
        reduced: Boolean,
        grown: MutableState<Boolean> = mutableStateOf(false),
    ): () -> SkyGrowth {
        mainClock.autoAdvance = false
        lateinit var growth: SkyGrowth
        setContent {
            CompositionLocalProvider(LocalReducedMotion provides reduced) {
                growth = rememberSkyGrowth(target(), grown.value) { grown.value = true }
            }
        }
        return { growth }
    }

    @Test
    fun theRangesGrowInOnceEasingOutAndEaseToANewWeek() = runComposeUiTest {
        var target by mutableStateOf(skyShares(fridaysRide))
        val growth = grow({ target }, reduced = false)
        val friday = target.thisWeek[4]
        mainClock.advanceTimeByFrame()
        assertEquals(0f, growth().shown.thisWeek[4], 0.05f)
        mainClock.advanceTimeBy(150)
        val early = growth().shown.thisWeek[4]
        assertTrue(early > friday * 0.5f, "easing out: past halfway by a quarter of the time, $early of $friday")
        mainClock.advanceTimeBy(150)
        val half = growth().shown.thisWeek[4]
        assertTrue(half > early && half < friday, "still rising at 300 ms, $half of $friday")
        mainClock.advanceTimeBy(GROW_MILLIS - 300L + 20)
        assertEquals(friday, growth().shown.thisWeek[4], 0.001f)

        // A new week eases from the old heights, with no second rise from the ground.
        target = skyShares(fridaysRide.copy(thisWeek = days(listOf(45, 72, 0, 50, 120, 0, 0), today = 4)))
        repeat(3) {
            mainClock.advanceTimeByFrame()
            assertTrue(growth().shown.thisWeek[4] >= friday - 0.001f, "no drop to the ground")
        }
        mainClock.advanceTimeBy(2_000)
        assertEquals(1f, growth().shown.thisWeek[4], 0.001f)
    }

    @Test
    fun aWeekLoadingAfterThePageRisesFromTheGroundOnce() = runComposeUiTest {
        var target by mutableStateOf(skyShares(SkyWeek.Pending))
        val grown = mutableStateOf(false)
        val growth = grow({ target }, reduced = false, grown)
        mainClock.advanceTimeBy(100)
        assertTrue(growth().shown.thisWeek.isEmpty(), "ground while loading")
        assertEquals(false, grown.value, "the rise waits for the week")
        target = skyShares(fridaysRide)
        mainClock.advanceTimeByFrame()
        assertEquals(0f, growth().shown.thisWeek[4], 0.05f)
        mainClock.advanceTimeBy(GROW_MILLIS + 20L)
        assertEquals(target, growth().shown)
        assertEquals(true, grown.value)
    }

    @Test
    fun aPageThatHasGrownShowsTheWeekAtItsHeights() = runComposeUiTest {
        val target = skyShares(fridaysRide)
        val growth = grow({ target }, reduced = false, mutableStateOf(true))
        mainClock.advanceTimeByFrame()
        assertEquals(target, growth().shown)
    }

    @Test
    fun withReducedMotionTheRangesShowAtTheirHeights() = runComposeUiTest {
        var target by mutableStateOf(skyShares(fridaysRide))
        val growth = grow({ target }, reduced = true)
        mainClock.advanceTimeByFrame()
        assertEquals(target, growth().shown)
        target = skyShares(fridaysRide.copy(thisWeek = days(listOf(45, 72, 0, 50, 120, 0, 0), today = 4)))
        mainClock.advanceTimeByFrame()
        assertEquals(target, growth().shown, "a new week shows at once too")
    }
}
