package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A field in a page's scrolling column, over whose foot a save bar and the keyboard lie ([staysClearOfBars]). */
@OptIn(ExperimentalTestApi::class)
class StaysClearOfBarsTest {
    private var foot by mutableStateOf(BAR)

    private fun ComposeUiTest.show() = setContent {
        Box(Modifier.size(390.dp, PAGE).testTag("page")) {
            ReadableScrollColumn(PaddingValues(top = TOP, bottom = foot)) {
                Spacer(Modifier.height(560.dp))
                BasicTextField(rememberTextFieldState(), Modifier.height(40.dp).testTag(FIELD))
                Spacer(Modifier.height(900.dp))
            }
        }
    }

    private fun ComposeUiTest.fieldBottom(): Float = onNodeWithTag(FIELD).fetchSemanticsNode().let { it.positionInRoot.y + it.size.height }

    @Test
    fun theFieldBeingWrittenInRisesWithTheKeyboard() = runComposeUiTest {
        show()
        onNodeWithTag(FIELD).performClick()
        waitForIdle()
        val before = fieldBottom()
        assertTrue(before > (PAGE - KEYBOARD).value, "$before is where the keyboard will be")

        foot = KEYBOARD
        waitForIdle()
        assertTrue(fieldBottom() <= (PAGE - KEYBOARD).value, "${fieldBottom()}")

        // Closing it moves nothing.
        val above = fieldBottom()
        foot = BAR
        waitForIdle()
        assertEquals(above, fieldBottom())
    }

    @Test
    fun writingBringsBackAFieldScrolledUnderTheKeyboard() = runComposeUiTest {
        show()
        onNodeWithTag(FIELD).performClick()
        foot = KEYBOARD
        waitForIdle()
        onNodeWithTag("page").performTouchInput { swipeDown(startY = 100f, endY = 390f) }
        waitForIdle()
        assertTrue(fieldBottom() > (PAGE - KEYBOARD).value, "${fieldBottom()} is under the keyboard")

        onNodeWithTag(FIELD).performTextInput("Great lap")
        waitForIdle()
        assertTrue(fieldBottom() <= (PAGE - KEYBOARD).value + 40, "${fieldBottom()}")
    }

    @Test
    fun nothingMovesWithNoFieldChosen() = runComposeUiTest {
        show()
        val before = fieldBottom()
        foot = KEYBOARD
        waitForIdle()
        assertEquals(before, fieldBottom())
    }

    /** What scrolls asks where the line is on every frame, by when its field may have gone: its section closed, or its page left. */
    @Test
    fun aFieldGoneWhileItScrollsIntoViewIsLetGo() = runComposeUiTest {
        var shown by mutableStateOf(true)
        setContent {
            CompositionLocalProvider(LocalFootCover provides remember { FootCover() }) {
                Box(Modifier.size(390.dp, PAGE)) {
                    ReadableScrollColumn(PaddingValues(top = TOP, bottom = foot)) {
                        Spacer(Modifier.height(560.dp))
                        if (shown) BasicTextField(rememberTextFieldState(), Modifier.staysAboveFoot().height(40.dp).testTag(FIELD))
                        Spacer(Modifier.height(900.dp))
                    }
                }
            }
        }
        onNodeWithTag(FIELD).performClick()
        waitForIdle()
        val before = fieldBottom()

        mainClock.autoAdvance = false
        foot = KEYBOARD
        repeat(5) { mainClock.advanceTimeByFrame() }
        assertTrue(fieldBottom() < before, "it is on its way up")
        shown = false
        mainClock.autoAdvance = true
        waitForIdle()
        onNodeWithTag(FIELD).assertDoesNotExist()
    }

    private companion object {
        const val FIELD = "field"
        val PAGE: Dp = 844.dp
        val TOP = 60.dp
        val BAR = 80.dp
        val KEYBOARD = 400.dp
    }
}
