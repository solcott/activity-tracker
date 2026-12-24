package io.github.solcott.activitytracker.app.mentions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import kotlinx.collections.immutable.ImmutableList

/**
 * The row of an open list the arrow keys are on (feed/mentions, "The list works by keyboard"): the first that can be picked each time the
 * list's rows change. Nothing is highlighted where there is no keyboard to move it, on a phone.
 */
@Stable
class MentionHighlight internal constructor(private val rows: ImmutableList<MentionRow>, private val shown: Boolean) {
    private val pickable = rows.filter { it.available }.map { it.key }
    private var at by mutableIntStateOf(0)

    /** The highlighted row's key; null for none. */
    val key: String?
        get() = if (shown) pickable.getOrNull(at) else null

    /** Whether the open list took [event], which the field then doesn't get. */
    internal fun onKey(event: KeyEvent, send: (MentionEvent) -> Unit): Boolean {
        if (!shown || rows.isEmpty() || event.type != KeyEventType.KeyDown) return false
        return when (event.key) {
            Key.DirectionDown -> true.also { at = (at + 1).coerceAtMost(pickable.lastIndex.coerceAtLeast(0)) }
            Key.DirectionUp -> true.also { at = (at - 1).coerceAtLeast(0) }
            // The list's even with no one to pick: Enter sends only once it's closed.
            Key.Enter,
            Key.NumPadEnter -> true.also { pick(send) }
            Key.Tab -> !event.isShiftPressed && pick(send)
            Key.Escape -> true.also { send(MentionEvent.Dismiss) }
            else -> false
        }
    }

    /** Picks the highlighted row; whether there is one. */
    private fun pick(send: (MentionEvent) -> Unit): Boolean = key?.also { send(MentionEvent.Pick(it)) } != null
}

/** The highlight of [mentions]' list. */
@Composable
fun rememberMentionHighlight(mentions: MentionPickerState?): MentionHighlight {
    val rows = mentions?.rows ?: MentionPickerState().rows
    val pointer = LocalUiPlatform.current.hasPointer
    return remember(rows, pointer) { MentionHighlight(rows, pointer) }
}

/** Gives the field [mentions]' list the keys it takes while it's open: Up and Down, Enter and Tab to pick, Escape to close it. */
fun Modifier.mentionKeys(mentions: MentionPickerState?, highlight: MentionHighlight): Modifier =
    if (mentions == null) this else onPreviewKeyEvent { highlight.onKey(it, mentions.eventSink) }

/**
 * While [open], keeps the browser from acting on the Up and Down the list takes. Compose edits text through a hidden element of the page
 * and lets the browser move that element's cursor on every key, ours too, so what's typed next would land at the text's start. Nothing off
 * the web.
 */
@Composable internal expect fun KeepArrowsFromBrowser(open: Boolean)
