package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.search.BlueskySuggestionsSamples
import io.github.solcott.activitytracker.app.search.BlueskySuggestionsState
import io.github.solcott.activitytracker.app.search.BlueskySuggestionsUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun BlueskySuggestionsLoaded() {
    ScreenPreview { BlueskySuggestionsUi(BlueskySuggestionsSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun BlueskySuggestionsStates(@PreviewParameter(BlueskySuggestionsStates::class) state: BlueskySuggestionsState) {
    ScreenPreview { BlueskySuggestionsUi(state) }
}

class BlueskySuggestionsStates : OtherSamples<BlueskySuggestionsState>(BlueskySuggestionsSamples.all)
