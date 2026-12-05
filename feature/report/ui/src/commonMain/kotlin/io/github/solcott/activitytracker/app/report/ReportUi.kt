package io.github.solcott.activitytracker.app.report

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.slack.circuit.subcircuit.SubCircuitInject
import io.github.solcott.activitytracker.app.ui.ChoiceOptions
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppDestructiveButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppNumeral
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSegmentedControl
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * The report sheet's content: the reasons as a choice list, each with what it covers, the note (required for Other), and what moderators
 * may see, kept in view. Once sent: thanks, what happens next as numbered steps, then, when offered, a card naming the author and what
 * blocking does, with Block outlined in the error colour. Its words and conditions are Kotlin's (`ReportTexts`, `ReportState`), shared with
 * the native sheet.
 */
@SubCircuitInject(ReportScreen::class, SessionScope::class)
@Composable
fun ReportUi(state: ReportState, modifier: Modifier = Modifier) {
    if (state.sent) {
        Sent(state, modifier)
        return
    }
    Column(modifier.fillMaxWidth()) {
        AppSheetHeader(
            title = ReportTexts.title(state.authorName).string(),
            cancelLabel = stringResource(Res.string.action_cancel),
            onCancel = { state.eventSink(ReportEvent.Close) },
            confirmLabel = ReportTexts.send.string(),
            onConfirm = { if (state.canSend) state.eventSink(ReportEvent.Send) },
            confirmEnabled = state.canSend,
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Under Send, which failed: in view at any height, above the reasons the athlete keeps.
            state.error?.let { ErrorText(it, style = MaterialTheme.typography.bodyMedium) }
            if (state.destination != null) {
                // Inside a club: who it goes to, the club's moderators first (clubs/club-moderation).
                AppSectionHeader(ReportTexts.sendTo.string(), inset = 0.dp)
                val destinations = ReportDestination.entries
                AppSegmentedControl(
                    labels = destinations.map { ReportTexts.destination(it).string() }.toImmutableList(),
                    selected = destinations.indexOf(state.destination),
                    onSelect = { state.eventSink(ReportEvent.PickDestination(destinations[it])) },
                    enabled = !state.sending,
                )
            }
            AppSectionHeader(ReportTexts.reasonPrompt.string(), inset = 0.dp)
            ChoiceOptions(
                state.reasonOptions.toImmutableList(),
                selected = state.chosenReasonKey,
                onSelect = { key -> state.pick(key)?.let(state.eventSink) },
                enabled = !state.sending,
            )
            AppTextField(
                state = state.note,
                modifier = Modifier.fillMaxWidth(),
                label = ReportTexts.note(state).string(),
                enabled = !state.sending,
                inputTransformation = { if (length > ReportTexts.noteLimit) revertAllChanges() },
            )
            if (!state.toClub)
                Text(
                    ReportTexts.privateNote.string(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
        }
    }
}

/** The sent sheet: thanks, the numbered next steps, the Block offer as a card, and Done. */
@Composable
private fun Sent(state: ReportState, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(ReportTexts.thanksTitle.string(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        AppSectionHeader(ReportTexts.nextTitle.string(), inset = 0.dp)
        AppCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val steps = ReportTexts.nextSteps(state)
                steps.forEachIndexed { index, step ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        // A single step is a sentence, not a list.
                        if (steps.size > 1) AppNumeral(index + 1)
                        Text(step.string(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        if (state.offerBlock) {
            AppCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        ReportTexts.blockTitle(state.authorName).string(),
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(ReportTexts.blockEffect.string(), style = MaterialTheme.typography.bodyMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        AppSecondaryButton(onClick = { state.eventSink(ReportEvent.Close) }) { Text(ReportTexts.done.string()) }
                        AppDestructiveButton(onClick = { state.eventSink(ReportEvent.Block) }) {
                            Text(ReportTexts.blockOffer(state.authorName).string())
                        }
                    }
                }
            }
        } else {
            AppButton(onClick = { state.eventSink(ReportEvent.Close) }, modifier = Modifier.fillMaxWidth()) {
                Text(ReportTexts.done.string())
            }
        }
    }
}
