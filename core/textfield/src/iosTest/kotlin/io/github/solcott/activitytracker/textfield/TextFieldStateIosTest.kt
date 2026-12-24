package io.github.solcott.activitytracker.textfield

import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.runtime.snapshots.Snapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class TextFieldStateIosTest {
    @Test
    fun `setting value changes the text`() {
        val state = textFieldStateOf("a")

        state.value = "alice.test"

        assertEquals("alice.test", state.text.toString())
        assertEquals("alice.test", state.value)
    }

    @Test
    fun `clearing empties value`() {
        val state = textFieldStateOf("a comment")

        state.clearText()

        assertEquals("", state.value)
    }

    @Test
    fun `text the presenter sets is the value Swift reads`() {
        val state = textFieldStateOf()

        state.setTextAndPlaceCursorAtEnd("Morning ride")

        assertEquals("Morning ride", state.value)
    }

    @Test
    fun `a saved field comes back with its text`() {
        val state = textFieldStateOf("Morning ride")

        val saved = with(TextFieldStateSaver) { SaverScope { true }.save(state) }
        val restored = TextFieldStateSaver.restore(checkNotNull(saved))

        assertEquals("Morning ride", restored?.value)
    }

    @Test
    fun `values follows every change and says nothing when the text is set to itself`() = runTest {
        val state = textFieldStateOf("a")
        val seen = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { state.values.collect { seen += it } }

        // Each write is applied as the app's running composition applies it.
        state.value = "b"
        Snapshot.sendApplyNotifications()
        state.clearText()
        Snapshot.sendApplyNotifications()
        state.setTextAndPlaceCursorAtEnd("c")
        Snapshot.sendApplyNotifications()
        state.value = "c"
        Snapshot.sendApplyNotifications()

        assertEquals(listOf("a", "b", "", "c"), seen)
    }

    @Test
    fun `the cursor a field reports is what the presenter reads`() {
        val state = textFieldStateOf()

        state.edit("Très 🚵 @bo", position = 11)

        assertEquals(11, state.cursor)
        assertEquals("Très 🚵 @bo", state.text.toString())
    }

    @Test
    fun `a field that writes only its text reports no cursor`() {
        val state = textFieldStateOf()
        state.edit("abc", position = 1)

        state.value = "abcd"

        assertEquals(null, state.cursor)
    }

    @Test
    fun `replacing a part puts the cursor after it and counts as the presenter's`() {
        val state = textFieldStateOf()
        state.edit("Très 🚵 @bo, nice", position = 11)
        val placements = state.placements

        state.replaceText(8, 11, "@bob.test")

        assertEquals("Très 🚵 @bob.test, nice", state.value)
        assertEquals(17, state.position)
        assertEquals(placements + 1, state.placements)
    }

    @Test
    fun `a cursor the presenter moves over the same text is told to the field`() = runTest {
        val state = textFieldStateOf()
        state.edit("@bob nice", position = 4)
        val seen = mutableListOf<Int?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { state.values.collect { seen += state.position } }

        state.replaceText(0, 4, "@bob", cursorAt = 5)
        Snapshot.sendApplyNotifications()

        assertEquals(listOf<Int?>(4, 5), seen)
    }

    @Test
    fun `a saved field comes back with its cursor`() {
        val state = textFieldStateOf()
        state.edit("Morning ride", position = 3)

        val saved = with(TextFieldStateSaver) { SaverScope { true }.save(state) }

        assertEquals(3, TextFieldStateSaver.restore(checkNotNull(saved))?.position)
    }
}
