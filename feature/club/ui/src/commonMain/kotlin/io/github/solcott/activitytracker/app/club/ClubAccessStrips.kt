package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.ui.ChoiceOptions
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.club_settings_join
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Who can find the club and who can join, each a strip naming the choice that opens to every choice and what it means, then, when offered
 * ([membersShown] not null), Show members to anyone (redesign-club-management D3): Create club's Access group and Manage club's. Strips
 * open one at a time, [open] naming the open one ([VISIBILITY] or [JOIN]); [enabled] false greys the choices while a save runs.
 */
@Composable
@Suppress("LongParameterList") // The three choices, each with its value and its change, and the strips' one open state.
internal fun ClubAccessStrips(
    visibilityLabel: String,
    visibility: String,
    visibilityOptions: ImmutableList<ChoiceOption>,
    joinPolicy: String,
    membersShown: Boolean?,
    open: String?,
    toggle: (String) -> Unit,
    onVisibilityChange: (String) -> Unit,
    onJoinPolicyChange: (String) -> Unit,
    onMembersShownChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    AppSummaryStrip(visibilityLabel, CreateClubTexts.visibility(visibility).string(), open == VISIBILITY, { toggle(VISIBILITY) }) {
        ChoiceOptions(visibilityOptions, visibility, enabled = enabled, onSelect = onVisibilityChange)
    }
    AppStripDivider()
    AppSummaryStrip(
        stringResource(Res.string.club_settings_join),
        ClubSettingsTexts.joinPolicy(joinPolicy).string(),
        open == JOIN,
        { toggle(JOIN) },
    ) {
        ChoiceOptions(ClubSettingsTexts.joinOptions, joinPolicy, enabled = enabled, onSelect = onJoinPolicyChange)
    }
    if (membersShown != null) {
        AppStripDivider()
        AppSwitchRow(
            CreateClubTexts.membersShown.string(),
            membersShown,
            onMembersShownChange,
            summary = CreateClubTexts.membersShownLine.string(),
            enabled = enabled,
            placement = HighlightPlacement.Fill,
        )
    }
}
