package io.github.solcott.activitytracker.app.mentions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.staysAboveFoot
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.textfield.TextFieldState

/**
 * A form's field of several lines that takes [mentions] (feed/mentions): coloured as they're written, with the line about someone mentioned
 * who can't read the text under it. The list an @ opens is over the page's foot on a phone, drawn by its [MentionHost], which keeps the
 * line being written above it; with a pointer it hangs from the field, and takes its keys while it's open.
 */
@Suppress("ModifierNotUsedAtRoot") // It is the field's, as AppTextField's is: its tag and focus belong on what is typed in.
@Composable
fun MentionTextField(
    state: TextFieldState,
    mentions: MentionPickerState,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 6),
) {
    val highlight = rememberMentionHighlight(mentions)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box {
            AppTextField(
                state,
                modifier.fillMaxWidth().mentionKeys(mentions, highlight).staysAboveFoot(),
                label = label,
                placeholder = placeholder,
                enabled = enabled,
                isError = isError,
                supportingText = supportingText,
                lineLimits = lineLimits,
                outputTransformation = rememberMentionColoring(mentions.draft),
            )
            if (LocalUiPlatform.current.hasPointer) HangingMentionList(mentions, highlight, Modifier.matchParentSize())
        }
        mentions.unseen?.let { UnseenLine(it.string()) }
    }
}

/** [mentions]' list hanging from the field this is laid out over: under it, or over it where there is more room there. */
@Composable
private fun HangingMentionList(mentions: MentionPickerState, highlight: MentionHighlight, modifier: Modifier = Modifier) {
    var field by remember { mutableStateOf(IntRect.Zero) }
    Box(modifier.onGloballyPositioned { field = it.boundsInWindow().roundToIntRect() }) {
        val gap = with(LocalDensity.current) { LIST_GAP.roundToPx() }
        val window = LocalWindowInfo.current.containerSize
        val under = remember(gap) { UnderOrOver(gap) }
        val room = under.room(field, window)
        val size = with(LocalDensity.current) { Modifier.width(field.width.toDp()).heightIn(max = minOf(room.toDp(), LIST_MAX)) }
        // Announced from the page, not the popup, which comes and goes with the list.
        AnnouncedList(mentions, highlight) { list -> Popup(under) { Box(size) { list() } } }
    }
}

/** Where a list goes that hangs from a field, [gap] from it. */
private class UnderOrOver(private val gap: Int) : PopupPositionProvider {
    private fun below(field: IntRect, window: IntSize) = window.height - field.bottom - gap * 2

    private fun above(field: IntRect) = field.top - gap * 2

    /** How tall the list may be by [field]. */
    fun room(field: IntRect, window: IntSize): Int = maxOf(below(field, window), above(field), 0)

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val fits = popupContentSize.height <= below(anchorBounds, windowSize) || below(anchorBounds, windowSize) >= above(anchorBounds)
        val top = if (fits) anchorBounds.bottom + gap else anchorBounds.top - gap - popupContentSize.height
        return IntOffset(anchorBounds.left, top)
    }
}

/** Who mentioned in a text won't see it, muted: it's worth knowing, and nothing is wrong (feed/mentions). */
@Composable
internal fun UnseenLine(text: String, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val style = MaterialTheme.typography.labelMedium
        // Beside the first line, however many there are.
        Box(Modifier.height(with(LocalDensity.current) { style.lineHeight.toDp() }), contentAlignment = Alignment.Center) {
            PlatformIcon(AppIcon.Hide, null, size = 16.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(text, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
