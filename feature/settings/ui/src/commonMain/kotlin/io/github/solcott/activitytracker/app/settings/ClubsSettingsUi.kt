package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.CLUB_AVATAR
import io.github.solcott.activitytracker.app.ui.ClubAvatar
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppExplanationGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope

/**
 * Settings → Clubs (clubs/club-feed, clubs/club-stats): the default new activities start from and whether club stats list the athlete at
 * all, as switches with their one line and More, then a card of the athlete's clubs, each a strip naming both choices that opens to its
 * Feed and Stats switches, and what turning one off does under it.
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
        if (state.saveWaiting) item(key = "saveWaiting") { SaveWaitingNote(Modifier.padding(bottom = 12.dp)) }
        state.readError?.let { error ->
            item(key = "readError") { ErrorRetryRow(error, { state.eventSink(ClubsSettingsEvent.RetryChoices) }) }
        }
        errorItem(state.error)
        item(key = "default") {
            // One More for both switches (ui/card-pages).
            SettingsGroup(null, Modifier.padding(bottom = SettingsGap), first = true) {
                AppExplanationGroup {
                    SettingSwitch(
                        ClubsSettingsTexts.defaultTitle.string(),
                        state.defaultSwitchOn,
                        state.canChangeDefault,
                        { state.eventSink(ClubsSettingsEvent.ShowByDefaultChanged(it)) },
                        ClubsSettingsTexts.defaultExplanation,
                        ClubsSettingsTexts.status(state),
                    )
                    AppStripDivider()
                    SettingSwitch(
                        ClubsSettingsTexts.statsTitle.string(),
                        state.listedInStats != false,
                        state.canChangeStatsDefault,
                        { state.eventSink(ClubsSettingsEvent.ListedInStatsChanged(it)) },
                        ClubsSettingsTexts.statsExplanation,
                        null,
                    )
                }
            }
        }
        if (clubs.isEmpty()) {
            item(key = "empty") {
                EmptyListText(ClubsSettingsTexts.noClubs.string(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            item(key = "clubs") {
                var open by rememberSaveable { mutableStateOf<String?>(null) }
                SettingsGroup(ClubsSettingsTexts.clubsHeading.string()) {
                    AppStripRows(clubs) { _, club ->
                        ClubStrip(state, club, open == club.did) { open = if (open == club.did) null else club.did }
                    }
                }
                AppSectionFooter(ClubsSettingsTexts.clubsNote.string(), Modifier.padding(top = 8.dp), inset = 0.dp)
            }
        }
    }
}

/**
 * One club: its name over both choices, opening to its Feed switch and its Stats switch, dimmed with why while stats list no one, and, for
 * a club that shows its members, Show me to non-members.
 */
@Composable
private fun ClubStrip(state: ClubsSettingsState, club: ClubFeedChoiceRow, isOpen: Boolean, onToggle: () -> Unit) {
    AppSummaryStrip(
        club.name,
        ClubsSettingsTexts.clubSummary(state, club).string(),
        isOpen,
        onToggle,
        // The club's avatar leads its strip, as it leads the club's row on Clubs (redesign-club-management D7).
        leading = club.club?.let { basic -> { ClubAvatar(basic, CLUB_AVATAR) } },
    ) {
        AppSwitchRow(
            ClubsSettingsTexts.feedSwitch.string(),
            club.shown,
            { state.eventSink(ClubsSettingsEvent.ClubShownChanged(club.did, it)) },
            enabled = state.canChangeClubs,
            placement = HighlightPlacement.Row,
        )
        AppSwitchRow(
            ClubsSettingsTexts.statsSwitch.string(),
            state.listedIn(club),
            { state.eventSink(ClubsSettingsEvent.ClubListedChanged(club.did, it)) },
            summary = ClubsSettingsTexts.statsOffEverywhere.string().takeIf { state.listedInStats == false },
            enabled = state.canChangeClubStats,
            placement = HighlightPlacement.Row,
        )
        if (state.offersNonMembers(club)) {
            AppSwitchRow(
                ClubsSettingsTexts.nonMembersSwitch.string(),
                club.toNonMembers,
                { state.eventSink(ClubsSettingsEvent.ClubNonMembersChanged(club.did, it)) },
                enabled = state.canChangeClubs,
                placement = HighlightPlacement.Row,
            )
        }
        CalendarFeedRow(state.calendarFeeds, club.did)
    }
}
