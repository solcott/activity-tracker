package io.github.solcott.activitytracker.app.text

import androidx.compose.runtime.Immutable

/**
 * One option of a choice that opens as a list in its strip (DESIGN.md "Choices in a strip"), as both UIs draw it: [key], what choosing it
 * sends, its [title] and a [line] saying what it means. An option that can't be chosen now says why in [unavailable]. Compose draws a list
 * of them with `AppChoiceList`, iOS with `ChoiceList`.
 */
@Immutable data class ChoiceOption(val key: String, val title: AppText, val line: AppText? = null, val unavailable: AppText? = null)

/**
 * A setting's or consent's explanation (DESIGN.md "Explanations"): [line], one sentence of its own, and [more], the rest, which More opens
 * in place; null where the line is all there is. Compose draws it with `AppExplanation`, iOS with `Explanation`.
 */
@Immutable data class ExplanationText(val line: AppText, val more: AppText? = null)
