package io.github.solcott.activitytracker.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.ExplanationText
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoice
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoiceList
import io.github.solcott.activitytracker.app.ui.adaptive.AppExplanation
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** [options], chosen in Kotlin for both UIs, as an [AppChoiceList]: the current one [selected] (an option's key). */
@Composable
fun ChoiceOptions(
    options: ImmutableList<ChoiceOption>,
    selected: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val choices = options.map { AppChoice(it.key, it.title.string(), it.line?.string(), it.unavailable?.string()) }.toImmutableList()
    AppChoiceList(choices, selected, onSelect, modifier, enabled)
}

/** [text], chosen in Kotlin for both UIs, as an [AppExplanation]: its line, and More opening the rest; muted unless given a [color]. */
@Composable
fun Explanation(text: ExplanationText, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    AppExplanation(text.line.string(), modifier, more = text.more?.string(), color = color)
}

/**
 * The ink line under an activity's audience choices when another app keeps a public copy of the workout (feed/formy-adoption): never the
 * error colour and no action, only More.
 */
@Composable
fun KeptPublicNote(fields: VisibilityFields, modifier: Modifier = Modifier) {
    VisibilityTexts.keptPublic(fields)?.let { Explanation(it, modifier, color = MaterialTheme.colorScheme.onSurface) }
}
