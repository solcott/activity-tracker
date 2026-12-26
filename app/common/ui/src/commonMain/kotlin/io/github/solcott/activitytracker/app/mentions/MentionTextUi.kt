package io.github.solcott.activitytracker.app.mentions

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import io.github.solcott.activitytracker.app.ui.adaptive.SelectableText

/**
 * [text] with its mentions in semibold violet (feed/mentions, DESIGN.md "Mention"). Each is a link that calls [onOpen] with its target;
 * without [onOpen] they are only coloured, for text inside something that already opens as a whole.
 */
@Composable
fun mentionString(text: MentionText, onOpen: ((String) -> Unit)? = null): AnnotatedString {
    val style = mentionStyle(MaterialTheme.colorScheme.primary)
    val behind = MaterialTheme.colorScheme.surfaceContainerHigh
    val open by rememberUpdatedState(onOpen)
    val links = onOpen != null
    return remember(text, style, behind, links) {
        val lit = style.copy(background = behind)
        val styles = TextLinkStyles(style, focusedStyle = lit, hoveredStyle = lit, pressedStyle = lit)
        buildAnnotatedString {
            append(text.text)
            text.links.forEach { link ->
                if (links) addLink(LinkAnnotation.Clickable(link.target, styles) { open?.invoke(link.target) }, link.start, link.end)
                else addStyle(style, link.start, link.end)
            }
        }
    }
}

/**
 * [text] in full, each mention in it a link that calls [onOpen] with its target, and selectable ([SelectableText]): what someone wrote,
 * where it's read rather than previewed. Not for text inside something that opens as a whole. A long press on a mention doesn't open it, as
 * Compose's own links would when the finger lifts.
 */
@Composable
fun LinkedText(
    text: MentionText,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    val press = remember { TouchPress() }
    val words = mentionString(text) { target -> if (!press.held) onOpen(target) }
    // Compose widens a link's touch area by its bounding box, so a mention that wraps onto a second line would take every press on the
    // words beside it, opening instead of selecting (b/522377028). An inline link needs no wider area.
    val configuration = LocalViewConfiguration.current
    val exactLinks =
        remember(configuration) {
            object : ViewConfiguration by configuration {
                override val minimumTouchTargetSize = DpSize.Zero
            }
        }
    SelectableText {
        CompositionLocalProvider(LocalViewConfiguration provides exactLinks) {
            Text(words, modifier.noticeHeldTouch(press), style = style)
        }
    }
}

/** Whether the touch now ending was held for a long press. */
private class TouchPress {
    var held = false
}

/**
 * Tells [press] while a finger is held down past a long press, until after its lift has been handled. It only watches, taking nothing from
 * the selection or the links. A mouse has no long press: however slow, its click is a click.
 */
private fun Modifier.noticeHeldTouch(press: TouchPress) =
    pointerInput(press) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.type == PointerType.Mouse) return@awaitEachGesture
            try {
                val lifted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { awaitLift(PointerEventPass.Initial) } != null
                if (!lifted) {
                    press.held = true
                    awaitLift(PointerEventPass.Final)
                }
            } finally {
                press.held = false
            }
        }
    }

private suspend fun AwaitPointerEventScope.awaitLift(pass: PointerEventPass) {
    do {
        val event = awaitPointerEvent(pass)
    } while (event.changes.any { it.pressed })
}

/**
 * [text] cut to [maxLines] with its mentions coloured ([mentionString]), for something that opens as a whole. One the cut runs through is
 * plain, since what is left of it names nobody. That is decided on a copy with every mention styled, measured in the same space and never
 * placed: a plain mention is narrower than a styled one, so deciding from the text as drawn could go back and forth.
 */
@Composable
fun MentionedText(
    text: MentionText,
    maxLines: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    val styled = mentionString(text)
    if (text.links.isEmpty()) {
        Text(styled, modifier, style = style, maxLines = maxLines, overflow = overflow)
        return
    }
    var end by remember(text) { mutableStateOf<Int?>(null) }
    val shown = end?.let { mentionString(text.withoutCutMention(it)) } ?: styled
    Layout(
        content = {
            Text(shown, style = style, maxLines = maxLines, overflow = overflow)
            Text(
                styled,
                Modifier.clearAndSetSemantics {},
                style = style,
                maxLines = maxLines,
                overflow = overflow,
                onTextLayout = {
                    end = if (it.hasVisualOverflow) it.getLineEnd(it.lineCount - 1, visibleEnd = true) else null
                },
            )
        },
        modifier = modifier,
    ) { (drawn, copy), constraints ->
        copy.measure(constraints)
        val placed = drawn.measure(constraints)
        layout(placed.width, placed.height, mapOf(FirstBaseline to placed[FirstBaseline], LastBaseline to placed[LastBaseline])) {
            placed.place(0, 0)
        }
    }
}

/**
 * Colours the mentions of a field while they're written, as [mentionString] does once they're sent. The field draws a change before its
 * presenter has heard of it, so where they are is asked of the text it draws ([MentionText.editedTo]).
 */
@Composable
fun rememberMentionColoring(draft: MentionText): OutputTransformation {
    val style = mentionStyle(MaterialTheme.colorScheme.primary)
    // One transformation for the field's life, reading the draft as it changes: a new one would start the field's input again.
    val current by rememberUpdatedState(draft)
    return remember(style) {
        OutputTransformation {
            current.editedTo(asCharSequence().toString(), selection.end).links.forEach { addStyle(style, it.start, it.end) }
        }
    }
}

private fun mentionStyle(color: Color) = SpanStyle(color = color, fontWeight = FontWeight.SemiBold)
