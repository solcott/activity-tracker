package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ChoiceOptions
import io.github.solcott.activitytracker.app.ui.Explanation
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope

/**
 * Settings → AI use (profile/ai-preference): another app's account-wide preference as a notice when there is one, the intro, the three
 * choices as described rows, and an Advanced strip opening to a segmented Allow / Don't allow per use. Each choice saves at once.
 */
@CircuitInject(AiUseScreen::class, SessionScope::class)
@Composable
fun AiUseUi(state: AiUseState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(AiUseEvent.Retry) }
    ListScreen(
        title = AiUseTexts.title.string(),
        onBack = { state.eventSink(AiUseEvent.Back) },
        content = state.preferences,
        errorKind = UiError.Kind.LoadAiUse,
        onRetry = retry,
        modifier = modifier,
    ) { _ ->
        item(key = "refresh") { RefreshStatus(state.preferences, UiError.Kind.LoadAiUse, onRetry = retry) }
        errorItem(state.error)
        if (state.offersNotice) {
            item(key = "notice") {
                AppNotice(
                    AiUseTexts.noticeTitle.string(),
                    AiUseTexts.noticeLine(state)?.string().orEmpty(),
                    Modifier.padding(bottom = 12.dp),
                    more = AiUseTexts.noticeMore.string(),
                )
            }
        }
        item(key = "choices") {
            Explanation(AiUseTexts.intro, Modifier.padding(bottom = 12.dp))
            SettingsCard(null, Modifier.padding(bottom = 12.dp)) {
                ChoiceOptions(state.choices, state.chosenKey, { state.eventSink(AiUseEvent.Chosen(it)) }, enabled = state.canChange)
                AiUseTexts.status(state)?.let { SettingNote(null, it) }
            }
        }
        item(key = "advanced") {
            var open by rememberSaveable { mutableStateOf(false) }
            SettingsCard(null) {
                AppSummaryStrip(AiUseTexts.advanced.string(), AiUseTexts.summary(state.shown)?.string(), open, { open = !open }) {
                    state.uses.forEachIndexed { index, option ->
                        if (index > 0) AppStripDivider()
                        SegmentedSetting(
                            option.title.string(),
                            AiUseTexts.segments,
                            state.segmentKey(option),
                            state.canChange,
                            { state.eventSink(AiUseEvent.UseChanged(option.use, it == AiUseTexts.ALLOW)) },
                            option.line,
                            Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }
    }
}
