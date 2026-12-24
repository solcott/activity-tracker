package io.github.solcott.activitytracker.app

import androidx.compose.ui.text.TextRange
import app.cash.turbine.ReceiveTurbine
import io.github.solcott.activitytracker.app.mentions.MentionEvent
import io.github.solcott.activitytracker.app.mentions.MentionPickerState
import io.github.solcott.activitytracker.textfield.TextFieldState

/**
 * Types [text] at the end of [field], picks [key] from the list the @ at its end opens, and waits until the text holds the mention: the
 * state then. [mentions] reads the field's from a state.
 */
suspend fun <S> ReceiveTurbine<S>.typeMention(
    field: TextFieldState,
    text: String,
    key: String,
    mentions: (S) -> MentionPickerState?,
): S {
    field.edit {
        append(text)
        selection = TextRange(length)
    }
    checkNotNull(mentions(awaitUntil { mentions(it)?.open == true })).eventSink(MentionEvent.Pick(key))
    return awaitUntil { state -> mentions(state)?.let { !it.open && it.draft.links.any { link -> link.target == key } } == true }
}
