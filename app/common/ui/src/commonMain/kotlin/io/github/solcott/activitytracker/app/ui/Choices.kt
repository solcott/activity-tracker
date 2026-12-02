package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.ExplanationText
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoice
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoiceList
import io.github.solcott.activitytracker.app.ui.adaptive.AppExplanation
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

/** [text], chosen in Kotlin for both UIs, as an [AppExplanation]: its line, and More opening the rest. */
@Composable
fun Explanation(text: ExplanationText, modifier: Modifier = Modifier) {
    AppExplanation(text.line.string(), modifier, more = text.more?.string())
}
