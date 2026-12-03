package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope

/**
 * Settings → Clubs (clubs/club-feed): the default new activities start from, as a switch with its one line and More, then a card of the
 * athlete's clubs, each with its own switch, and what turning one off does under it.
 */
@CircuitInject(ClubsSettingsScreen::class, SessionScope::class)
@Composable
fun ClubsSettingsUi(state: ClubsSettingsState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(ClubsSettingsEvent.Retry) }
    ListScreen(
        title = ClubsSettingsTexts.title.string(),
        onBack = { state.eventSink(ClubsSettingsEvent.Back) },
        content = state.clubs,
        errorKind = UiError.Kind.LoadClubs,
        onRetry = retry,
        modifier = modifier,
    ) { clubs ->
        item(key = "refresh") { RefreshStatus(state.clubs, UiError.Kind.LoadClubs, onRetry = retry) }
        errorItem(state.error)
        item(key = "default") {
            SettingsCard(null, Modifier.padding(bottom = 12.dp)) {
                SettingSwitch(
                    ClubsSettingsTexts.defaultTitle.string(),
                    state.showByDefault != false,
                    state.canChangeDefault,
                    { state.eventSink(ClubsSettingsEvent.ShowByDefaultChanged(it)) },
                    ClubsSettingsTexts.defaultExplanation,
                    ClubsSettingsTexts.status(state),
                )
            }
        }
        if (clubs.isEmpty()) {
            item(key = "empty") {
                EmptyListText(ClubsSettingsTexts.noClubs.string(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            item(key = "clubs") {
                SettingsCard(ClubsSettingsTexts.clubsHeading.string()) {
                    clubs.forEachIndexed { index, club ->
                        if (index > 0) AppStripDivider()
                        AppSwitchRow(
                            club.name,
                            club.shown,
                            { state.eventSink(ClubsSettingsEvent.ClubShownChanged(club.did, it)) },
                            enabled = state.canChangeClubs,
                            placement = HighlightPlacement.Fill,
                        )
                    }
                }
                AppSectionFooter(ClubsSettingsTexts.clubsNote.string(), Modifier.padding(top = 8.dp))
            }
        }
    }
}
