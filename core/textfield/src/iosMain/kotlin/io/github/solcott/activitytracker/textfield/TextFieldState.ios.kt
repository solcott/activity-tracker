package io.github.solcott.activitytracker.textfield

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * A text field's text and cursor as snapshot state, behind members Swift export can carry. Only native fields edit it: most write [value]
 * alone and keep the cursor to themselves, and one whose presenter needs the cursor writes both with [edit].
 */
@Stable
actual class TextFieldState internal constructor(initialText: String, initialPosition: Int? = null) {
    /** The text, the cursor in it, and how many times a presenter has set them, together so no reader sees one without the others. */
    private data class Held(val text: String, val position: Int?, val placements: Int)

    private var held by mutableStateOf(Held(initialText, initialPosition, placements = 0))

    actual val text: CharSequence
        get() = held.text

    /** The field's text, for Swift to read and set. Setting the text it already holds changes nothing. */
    var value: String
        get() = held.text
        set(value) {
            if (held.text != value) held = held.copy(text = value, position = null)
        }

    /** The cursor in UTF-16 units, as an `NSRange` counts them; null while text is selected or when the field doesn't report it. */
    val position: Int?
        get() = held.position

    /** Moves each time a presenter sets the text or the cursor, so a field can tell that from what it wrote itself. */
    val placements: Int
        get() = held.placements

    /** What a field that reports its cursor holds after the athlete typed or moved the cursor: [value], with the cursor at [position]. */
    fun edit(value: String, position: Int?) {
        val edited = held.copy(text = value, position = position)
        if (edited != held) held = edited
    }

    /** What a presenter sets: [text] with the cursor at [position]. */
    internal fun place(text: String, position: Int) {
        held = Held(text, position, held.placements + 1)
    }

    /**
     * [value] now and each time it changes, whoever changed it: a presenter that seeds, clears or restores the field, or Swift itself, and
     * each time a presenter places the cursor. A Swift field shows what it emits (dev/ios-swift-interop). Setting [value] to the text it
     * holds emits nothing, so text a Swift field wrote doesn't come back to it as a change.
     */
    val values: Flow<String>
        get() = snapshotFlow { held.text to held.placements }.map { (text, _) -> text }
}

/** Saves a field's text and cursor and restores a field holding them. */
internal val TextFieldStateSaver: Saver<TextFieldState, Any> =
    listSaver(
        save = { listOf(it.value, it.position) },
        restore = { (text, position) -> TextFieldState(text as String, position as Int?) },
    )

actual fun textFieldStateOf(initialText: String): TextFieldState = TextFieldState(initialText)

@Composable
actual fun rememberTextFieldState(initialText: String): TextFieldState =
    rememberSaveable(saver = TextFieldStateSaver) { TextFieldState(initialText) }

actual fun TextFieldState.setTextAndPlaceCursorAtEnd(text: String) = place(text, text.length)

actual fun TextFieldState.clearText() = place("", 0)

actual val TextFieldState.cursor: Int?
    get() = position

actual fun TextFieldState.replaceText(start: Int, end: Int, text: String, cursorAt: Int) =
    place(value.replaceRange(start, end, text), cursorAt)
