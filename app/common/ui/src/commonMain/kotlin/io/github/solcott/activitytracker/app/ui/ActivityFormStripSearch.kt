package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.textfield.TextFieldState

/** An activity form strip's one-line search over every place or route by name: [query] under its [label], [hint] while blank. */
@Composable
internal fun StripSearch(query: TextFieldState, label: AppText, hint: AppText, enabled: Boolean, modifier: Modifier = Modifier) {
    AppTextField(
        state = query,
        label = label.string(),
        placeholder = hint.string(),
        enabled = enabled,
        lineLimits = TextFieldLineLimits.SingleLine,
        modifier = modifier.fillMaxWidth(),
    )
}

/** A quiet line in the muted colour under a form's strip or sheet: a search that found nothing, why a list is missing, a route's line. */
@Composable
internal fun QuietLine(text: AppText, modifier: Modifier = Modifier) {
    Text(text.string(), modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
