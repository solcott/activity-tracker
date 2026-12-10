package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.explanation_less
import io.github.solcott.activitytracker.composeApp.resources.explanation_more
import io.github.solcott.activitytracker.composeApp.resources.explanation_more_all_label
import io.github.solcott.activitytracker.composeApp.resources.explanation_more_label
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A setting's or consent's explanation (DESIGN.md "Explanations"): [line], one sentence of its own, then More, which opens [more], the rest
 * of the explanation, in place on [StripMotion] and turns into Less. With no [more] it is the line alone. Inside an [AppExplanationGroup]
 * (a card of several settings) it draws no More of its own: the group's one More opens its rest. Never for what a destructive action
 * deletes or keeps, which stays in full. [color] is the line's (muted by default; a sign-in note keeps it), and [style] its type (a
 * notice's line reads at body size).
 */
@Composable
fun AppExplanation(
    line: String,
    modifier: Modifier = Modifier,
    more: String? = null,
    color: Color = Color.Unspecified,
    style: TextStyle = MaterialTheme.typography.bodySmall,
) {
    val group = LocalExplanationGroup.current
    var ownOpen by rememberSaveable { mutableStateOf(false) }
    val open = group?.open?.value ?: ownOpen
    if (group != null && more != null) {
        DisposableEffect(group) {
            group.rests++
            onDispose { group.rests-- }
        }
    }
    val muted = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else color
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(line, style = style, color = muted)
        if (more != null) {
            AnimatedVisibility(visible = open, enter = StripMotion.enter, exit = StripMotion.exit) {
                Text(more, style = style, color = muted)
            }
            if (group == null) MoreToggle(open, Res.string.explanation_more_label, onClick = { ownOpen = !ownOpen })
        }
    }
}

/**
 * A card of several settings' explanations (DESIGN.md "Explanations"): each [AppExplanation] in [content] keeps its line, and one More
 * after them, shown while any has a rest, opens every rest in place under its own line and turns into Less. A note standing in for an
 * explanation (Saving…) has no rest, so a group whose explanations all give way shows no More.
 */
@Composable
fun AppExplanationGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val open = rememberSaveable { mutableStateOf(false) }
    val group = remember(open) { ExplanationGroup(open) }
    Column(modifier) {
        CompositionLocalProvider(LocalExplanationGroup provides group) { content() }
        // A card's row inset (12dp) less the 8dp the link's own touch inset adds below it, as a lone explanation's More leaves.
        if (group.rests > 0) {
            MoreToggle(
                open.value,
                Res.string.explanation_more_all_label,
                onClick = { open.value = !open.value },
                Modifier.padding(bottom = 4.dp),
            )
        }
    }
}

/** Whether explanations here are inside an [AppExplanationGroup], so they draw no More of their own (and need no room for one). */
val inExplanationGroup: Boolean
    @Composable @ReadOnlyComposable get() = LocalExplanationGroup.current != null

/** More, or Less while [open]: a violet text action that says what it opens ([label]) to a screen reader. */
@Composable
private fun MoreToggle(open: Boolean, label: StringResource, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val spoken = stringResource(label)
    Text(
        stringResource(if (open) Res.string.explanation_less else Res.string.explanation_more),
        modifier
            .highlight(placement = HighlightPlacement.Bleed)
            .clickable(onClickLabel = if (open) null else spoken, role = Role.Button, onClick = onClick)
            .highlightInset(placement = HighlightPlacement.Bleed),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** One [AppExplanationGroup]'s shared [open] state, and how many of its explanations have a rest to open. */
@Stable
private class ExplanationGroup(val open: MutableState<Boolean>) {
    var rests by mutableIntStateOf(0)
}

private val LocalExplanationGroup = staticCompositionLocalOf<ExplanationGroup?> { null }
