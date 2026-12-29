package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** A short choice of values (ui/card-pages "Choosing a value in a row"). */
@OptIn(ExperimentalTestApi::class)
class AppChoiceRowTest {
    private val answers = persistentListOf("Going", "Maybe", "Not going")

    private fun ComposeUiTest.row(
        first: Int = 0,
        even: Boolean = false,
        fontScale: Float = 1f,
        direction: LayoutDirection = LayoutDirection.Ltr,
        width: Dp = 328.dp,
    ) = setContent {
        AppTheme {
            var chosen by remember { mutableIntStateOf(first) }
            CompositionLocalProvider(
                LocalDensity provides Density(LocalDensity.current.density, fontScale),
                LocalLayoutDirection provides direction,
            ) {
                Box { AppChoiceRow(answers, chosen, { chosen = it }, Modifier.width(width), even = even) }
            }
        }
    }

    private fun ComposeUiTest.bounds(label: String) = onNodeWithText(label).getUnclippedBoundsInRoot()

    @Test
    fun theLabelIsTheTarget() = runComposeUiTest {
        row()
        onNodeWithText("Maybe").performClick().assertIsSelected()
        onNodeWithText("Going").assertIsNotSelected()
        answers.forEach { assertTrue(bounds(it).height >= 48.dp, "$it is ${bounds(it).height} tall") }
    }

    @Test
    fun nothingChosenFillsNothing() = runComposeUiTest {
        row(first = -1)
        answers.forEach { onNodeWithText(it).assertIsNotSelected() }
    }

    @Test
    fun evenChoicesShareAWidePageEqually() = runComposeUiTest {
        row(even = true, width = 480.dp)
        val widths = answers.map { bounds(it).width.value }
        widths.forEach { assertEquals(widths.first(), it, 1f) }
        assertEquals(bounds("Going").top, bounds("Not going").top)
    }

    @Test
    fun evenChoicesStayInOneRowOnASmallPhone() = runComposeUiTest {
        // "Not going" needs more than a third of a 360dp phone, so it takes it from the shorter two.
        row(even = true)
        assertEquals(bounds("Going").top, bounds("Not going").top)
        assertTrue(bounds("Not going").width > bounds("Going").width)
    }

    @Test
    fun largeTextStacksThemAll() = runComposeUiTest {
        row(even = true, fontScale = 2f)
        assertTrue(bounds("Maybe").top >= bounds("Going").bottom)
        assertTrue(bounds("Not going").top >= bounds("Maybe").bottom)
        onNodeWithText("Going").requestFocus()
        onNodeWithText("Going").performKeyInput { pressKey(Key.DirectionDown) }
        onNodeWithText("Maybe").assertIsFocused().assertIsNotSelected()
    }

    @Test
    fun rightToLeftStartsAtTheRight() = runComposeUiTest {
        row(direction = LayoutDirection.Rtl)
        assertTrue(bounds("Going").left > bounds("Maybe").left)
        onNodeWithText("Going").requestFocus()
        onNodeWithText("Going").performKeyInput { pressKey(Key.DirectionLeft) }
        onNodeWithText("Maybe").assertIsFocused().assertIsNotSelected()
    }
}
