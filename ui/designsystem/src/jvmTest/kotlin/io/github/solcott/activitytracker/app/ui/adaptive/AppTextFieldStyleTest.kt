package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import io.github.solcott.activitytracker.textfield.cursor
import io.github.solcott.activitytracker.textfield.replaceText
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** A field colours a part of its text, a mention being written (feed/mentions), without touching the text or the cursor. */
@OptIn(ExperimentalTestApi::class)
class AppTextFieldStyleTest {
    @Test
    fun `a styled range keeps the text and the cursor`() = runComposeUiTest {
        val state = textFieldStateOf("Hey @bo")
        val mention = OutputTransformation {
            val start = asCharSequence().indexOf('@')
            if (start >= 0) addStyle(SpanStyle(color = Color.Magenta), start, start + "@bob".length.coerceAtMost(length - start))
        }
        setContent { AppTheme { AppTextField(state, Modifier.testTag("field"), outputTransformation = mention) } }

        onNodeWithTag("field").requestFocus()
        runOnIdle { state.replaceText(4, 7, "@bob") }
        onNodeWithTag("field").performTextInput(" hi")

        runOnIdle {
            assertEquals("Hey @bob hi", state.text.toString())
            assertEquals(11, state.cursor)
        }
        val layouts = mutableListOf<TextLayoutResult>()
        val _ = onNodeWithTag("field").fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val styled = layouts.single().layoutInput.text.spanStyles.filter { it.item.color == Color.Magenta }
        assertEquals(listOf(4 to 8), styled.map { it.start to it.end })
    }
}
