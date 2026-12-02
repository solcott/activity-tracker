package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.explanation_less
import io.github.solcott.activitytracker.composeApp.resources.explanation_more
import io.github.solcott.activitytracker.composeApp.resources.explanation_more_label
import org.jetbrains.compose.resources.stringResource

/**
 * A setting's or consent's explanation (DESIGN.md "Explanations"): [line], one sentence of its own, then More, which opens [more], the rest
 * of the explanation, in place on [StripMotion] and turns into Less. With no [more] it is the line alone. Never for what a destructive
 * action deletes or keeps, which stays in full. [color] is the line's (muted by default; a sign-in note keeps it), and [style] its type (a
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
    var open by rememberSaveable { mutableStateOf(false) }
    val muted = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else color
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(line, style = style, color = muted)
        if (more != null) {
            AnimatedVisibility(visible = open, enter = StripMotion.enter, exit = StripMotion.exit) {
                Text(more, style = style, color = muted)
            }
            val label = stringResource(Res.string.explanation_more_label)
            Text(
                stringResource(if (open) Res.string.explanation_less else Res.string.explanation_more),
                Modifier.highlight(placement = HighlightPlacement.Bleed)
                    .clickable(onClickLabel = if (open) null else label, role = Role.Button) { open = !open }
                    .highlightInset(placement = HighlightPlacement.Bleed),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
