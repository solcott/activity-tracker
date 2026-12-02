package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.inbox.InboxSamples
import io.github.solcott.activitytracker.app.inbox.InboxState
import io.github.solcott.activitytracker.app.inbox.InboxUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun InboxLoaded() {
    ScreenPreview { InboxUi(InboxSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun InboxStates(@PreviewParameter(InboxStates::class) state: InboxState) {
    ScreenPreview { InboxUi(state) }
}

/** Invites only, nothing waiting, a failed section, signing in again and an answer in flight (graph/people-inbox). */
@PreviewTest
@PreviewPhoneSize
@Composable
private fun InboxVariants(@PreviewParameter(InboxVariantStates::class) state: InboxState) {
    ScreenPreview { InboxUi(state) }
}

class InboxStates : OtherSamples<InboxState>(InboxSamples.all)

class InboxVariantStates : OtherSamples<InboxState>(InboxSamples.variants)
