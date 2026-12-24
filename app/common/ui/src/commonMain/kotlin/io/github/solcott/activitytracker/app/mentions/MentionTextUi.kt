package io.github.solcott.activitytracker.app.mentions

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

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
