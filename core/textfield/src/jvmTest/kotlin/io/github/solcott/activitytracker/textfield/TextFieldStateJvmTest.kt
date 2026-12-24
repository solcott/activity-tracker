package io.github.solcott.activitytracker.textfield

import androidx.compose.foundation.text.input.TextFieldState as ComposeTextFieldState
import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class TextFieldStateJvmTest {
    @Test
    fun `off iOS the state is Compose's own`() {
        val state: Any = textFieldStateOf("a")

        assertIs<ComposeTextFieldState>(state)
        assertEquals("a", state.text.toString())
    }

    @Test
    fun `the app's functions and Compose's edit act on one text`() {
        val state = textFieldStateOf("a")

        state.setTextAndPlaceCursorAtEnd("alice")
        assertEquals("alice", state.text.toString())
        assertEquals(5, state.selection.start)

        state.edit { append(".test") }
        assertEquals("alice.test", state.text.toString())

        state.clearText()
        assertEquals("", state.text.toString())
    }

    @Test
    fun `a state made with no text is empty`() {
        assertEquals("", textFieldStateOf().text.toString())
    }

    @Test
    fun `the cursor is read and a part replaced over emoji and accents`() {
        val state = textFieldStateOf("Très 🚵 @bo, nice")
        state.edit { placeCursorBeforeCharAt(11) }
        assertEquals(11, state.cursor)

        state.replaceText(8, 11, "@bob.test")

        assertEquals("Très 🚵 @bob.test, nice", state.text.toString())
        assertEquals(17, state.cursor)

        state.replaceText(8, 17, "@bob.test", cursorAt = 18)
        assertEquals(18, state.cursor)
    }

    @Test
    fun `selected text has no cursor`() {
        val state = textFieldStateOf("alice")

        state.edit { selection = TextRange(0, 3) }

        assertEquals(null, state.cursor)
    }
}
