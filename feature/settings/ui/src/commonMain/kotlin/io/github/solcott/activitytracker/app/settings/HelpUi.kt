package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.ui.ScrollScreen
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope

/** Settings → Help (ui/help): the questions as strips in one card, each opening to its answer, one at a time. */
@CircuitInject(HelpScreen::class, SessionScope::class)
@Composable
fun HelpUi(state: HelpState, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    ScrollScreen(HelpTexts.title.string(), { state.eventSink(HelpEvent.Back) }, modifier) {
        SettingsGroup(null) {
            AppStripRows(HelpTexts.topics) { _, topic ->
                AppSummaryStrip(topic.question.string(), null, open == topic.key, { open = topic.key.takeIf { it != open } }) {
                    Text(
                        topic.answer.string(),
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
