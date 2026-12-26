package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import io.github.solcott.activitytracker.app.ui.LocalReducedMotion
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/** An Android tab's heading in the sky (ui/phone-sky): where it shows, how it scrolls away, and the days a finger reads. */
@OptIn(ExperimentalTestApi::class)
class TabSkyTest {
    private fun week(vararg minutes: Int) =
        SkyWeek(
            minutes
                .mapIndexed { i, m -> SkyDay("Day$i", m, "Day$i · $m m", toCome = i > 3, initial = "$i", today = i == 3) }
                .toImmutableList(),
            List(7) { SkyDay("Day$it", 30, "", toCome = false) }.toPersistentList(),
            "This week",
        )

    private val thursday = week(60, 0, 40, 20, 0, 0, 0)

    @Composable
    private fun Page(week: SkyWeek, root: Boolean = true, platform: UiPlatform = UiPlatform.Android) {
        CompositionLocalProvider(LocalUiPlatform provides platform, LocalIsNavRoot provides root, LocalReducedMotion provides true) {
            AppTheme {
                val behavior = rememberAppTopBarScrollBehavior(tabSky = true)
                AppScaffold(
                    topBar = { AppTopBar("Following", scrollBehavior = behavior, tabSky = TabSky(week, head = { Text("6 h 12") })) },
                    modifier = Modifier.requiredSize(400.dp, 700.dp).nestedScroll(behavior.nestedScrollConnection),
                ) { padding ->
                    LazyColumn(Modifier.testTag("list"), contentPadding = padding) {
                        items(List(40) { it }) { Text("Row $it", Modifier.fillMaxWidth().height(60.dp)) }
                    }
                }
            }
        }
    }

    private fun ComposeUiTest.skyHeight() = onNodeWithTag(TestTags.TAB_SKY).getBoundsInRoot().height

    private fun ComposeUiTest.label() = onNodeWithTag(TestTags.SKY_DAY_LABEL, useUnmergedTree = true)

    /** The label shows, and says [day] (the ranges' own state, since the label itself is out of the accessibility tree). */
    private fun ComposeUiTest.assertReads(day: String) {
        label().assertExists()
        onNodeWithTag(TestTags.SKY_WEEK).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, day))
    }

    @Test
    fun onlyATabsFirstPageOnAndroidOpensInTheSky() = runComposeUiTest {
        var root by mutableStateOf(true)
        var platform by mutableStateOf(UiPlatform.Android)
        setContent { Page(thursday, root, platform) }
        onNodeWithTag(TestTags.TAB_SKY).assertExists()
        root = false
        waitForIdle()
        onNodeWithTag(TestTags.TAB_SKY).assertDoesNotExist()
        root = true
        platform = UiPlatform.Desktop
        waitForIdle()
        onNodeWithTag(TestTags.TAB_SKY).assertDoesNotExist()
    }

    @Test
    fun scrollingLeavesTheTitlesBar() = runComposeUiTest {
        setContent { Page(thursday) }
        assertTrue(skyHeight() > 200.dp)
        onNodeWithTag("list").performTouchInput { swipeUp(startY = bottom - 10f, endY = bottom - 500f) }
        assertEquals(64f, skyHeight().value, 1f)
        onNodeWithText("Following").assertExists()
    }

    @Test
    fun aSidewaysSlideReadsTheDaysAndADayToComeKeepsTheLast() = runComposeUiTest {
        setContent { Page(thursday) }
        mainClock.autoAdvance = false
        val ranges = onNodeWithTag(TestTags.SKY_WEEK)
        ranges.performTouchInput {
            down(Offset(width / 14f, centerY))
            moveTo(Offset(width * 5 / 14f, centerY))
            moveTo(Offset(width * 5 / 14f + 1, centerY))
        }
        mainClock.advanceTimeByFrame()
        assertReads("Day2 · 40 m")
        ranges.performTouchInput { moveTo(Offset(width - 5f, centerY)) }
        mainClock.advanceTimeByFrame()
        assertReads("Day2 · 40 m")
        ranges.performTouchInput { up() }
        mainClock.advanceTimeBy(2_000)
        label().assertDoesNotExist()
    }

    @Test
    fun aTapReadsADayAndASlideUpIsThePagesScroll() = runComposeUiTest {
        setContent { Page(thursday) }
        mainClock.autoAdvance = false
        val ranges = onNodeWithTag(TestTags.SKY_WEEK)
        ranges.performTouchInput {
            down(Offset(width / 14f, height - 40f))
            moveBy(Offset(0f, -40f))
            moveBy(Offset(0f, -20f))
            up()
        }
        mainClock.advanceTimeByFrame()
        label().assertDoesNotExist()
        ranges.performTouchInput {
            down(Offset(width / 14f, height - 40f))
            up()
        }
        mainClock.advanceTimeByFrame()
        assertReads("Day0 · 60 m")
    }

    @Test
    fun comingBackToATallerTodayShowsItsLabel() = runComposeUiTest {
        var shown by mutableStateOf(true)
        var week by mutableStateOf(thursday)
        setContent {
            val pages = rememberSaveableStateHolder()
            if (shown) pages.SaveableStateProvider("feed") { Page(week) }
        }
        waitForIdle()
        shown = false
        waitForIdle()
        week = week(60, 0, 40, 55, 0, 0, 0)
        mainClock.autoAdvance = false
        shown = true
        mainClock.advanceTimeBy(1_000)
        assertReads("Day3 · 55 m")
        mainClock.advanceTimeBy(3_000)
        label().assertDoesNotExist()
    }
}
