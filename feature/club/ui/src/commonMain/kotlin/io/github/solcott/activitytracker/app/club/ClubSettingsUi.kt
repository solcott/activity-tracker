package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.VouchTexts
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppSegmentedControl
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.club_delete
import io.github.solcott.activitytracker.composeApp.resources.club_settings_access
import io.github.solcott.activitytracker.composeApp.resources.club_settings_app_access
import io.github.solcott.activitytracker.composeApp.resources.club_settings_app_access_help
import io.github.solcott.activitytracker.composeApp.resources.club_settings_discussions
import io.github.solcott.activitytracker.composeApp.resources.club_settings_features
import io.github.solcott.activitytracker.composeApp.resources.club_settings_ownership
import io.github.solcott.activitytracker.composeApp.resources.club_settings_profile
import io.github.solcott.activitytracker.composeApp.resources.club_settings_rules
import io.github.solcott.activitytracker.composeApp.resources.club_settings_visibility
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Manage club (clubs/club-page, redesign-club-management D1–D4): People (requests, invites, members) and Club (profile, access, rules,
 * features, ownership), switched by a segmented control under the title; a moderator gets People with no control. Each part shows only to
 * the roles that can change it, every choice saves at once, and a failed save says why under the part it was made in.
 */
@CircuitInject(ClubSettingsScreen::class, SessionScope::class)
@Composable
fun ClubSettingsUi(state: ClubSettingsState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(ClubSettingsEvent.Retry) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val toggle = { strip: String -> open = if (open == strip) null else strip }
    // Edge to edge: every item pads itself to the 16dp gutter, as the club page's do, so a card isn't inset twice.
    ListScreen(
        title = ClubSettingsTexts.title(state.view).string(),
        onBack = { state.eventSink(ClubSettingsEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadClub,
        onRetry = retry,
        modifier = modifier,
        edgeToEdge = true,
    ) { _ ->
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadClub, retry, Modifier.padding(horizontal = 16.dp)) }
        if (state.offersParts) {
            item(key = "parts") {
                AppSegmentedControl(
                    state.parts.map { ClubSettingsTexts.part(it.part).string() }.toImmutableList(),
                    selected = state.shownPart.ordinal,
                    onSelect = { state.eventSink(ClubSettingsEvent.ViewChosen(ClubSettingsPart.entries[it])) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        if (!state.canAct) {
            item(key = "session") { ClubSignInNote(state.signingIn, { state.eventSink(ClubSettingsEvent.SignInAsClub) }) }
        }
        errorItem(state.pageError)
        if (state.onlyOwner) {
            item(key = "oneOwner") {
                AppNotice(
                    ClubSettingsTexts.oneOwnerTitle.string(),
                    ClubSettingsTexts.oneOwnerLine.string(),
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
        }
        when (state.shownPart) {
            ClubSettingsPart.People -> {
                requests(state)
                invites(state)
                members(state)
            }
            ClubSettingsPart.Club -> {
                if (state.canEditClub) profile(state)
                if (state.offersVerifiedOrganizations) verifiedOrganizations(state)
                if (state.canEditAccess) access(state, open, toggle)
                if (state.canEditClub) rules(state, open, toggle)
                if (state.canEditClub) features(state)
                stewardship(state)
                if (state.isOwner) ownership(state)
            }
        }
    }
    ClubSettingsDialogs(state)
    state.stewardship?.setup?.let { DomainSetupSheet(it, state.eventSink) }
}

/** A strip's key in [ClubSettingsUi]'s one open strip. */
internal const val VISIBILITY = "visibility"
internal const val JOIN = "join"
internal const val RULES = "rules"

/** Profile: one row naming the club, its sports and home, opening Edit club profile (design D3, D5). */
private fun LazyListScope.profile(state: ClubSettingsState) {
    val club = state.view ?: return
    item(key = "profile") {
        ClubSection(stringResource(Res.string.club_settings_profile)) {
            AppStripCard {
                AppListRow(
                    club.basic.displayName,
                    summary = ClubSettingsTexts.profileLine(club)?.string(),
                    onClick = { state.eventSink(ClubSettingsEvent.EditProfile) },
                    enabled = state.canAct,
                    placement = HighlightPlacement.Fill,
                    trailing = { PlatformIcon(AppIcon.Chevron, null) },
                )
            }
        }
    }
}

/** The organizations the club verifies (clubs/delegated-verification): one row saying what its scope covers, for owners and admins. */
private fun LazyListScope.verifiedOrganizations(state: ClubSettingsState) {
    item(key = "verified") {
        ClubSection(VouchTexts.title.string()) {
            AppStripCard {
                // The section heading names the page, so the row says what the club verifies rather than repeating it.
                AppListRow(
                    state.verifiedOrganizationsLine?.string() ?: VouchTexts.title.string(),
                    onClick = { state.eventSink(ClubSettingsEvent.OpenVerifiedOrganizations) },
                    placement = HighlightPlacement.Fill,
                    trailing = { PlatformIcon(AppIcon.Chevron, null) },
                )
            }
        }
    }
}

/**
 * Who can find it and who can join, each a strip naming the choice that opens to every choice and its meaning, then, for a Public or
 * Unlisted club, Show members to anyone, and Show this club in Activity Tracker (design D3). Owners only.
 */
private fun LazyListScope.access(state: ClubSettingsState, open: String?, toggle: (String) -> Unit) {
    item(key = "access") {
        val enabled = state.canAct && !state.saving
        ClubSection(stringResource(Res.string.club_settings_access)) {
            AppStripCard {
                ClubAccessStrips(
                    stringResource(Res.string.club_settings_visibility),
                    state.visibility,
                    state.visibilityOptions,
                    state.joinPolicy,
                    state.membersShown.takeIf { state.offersMembersShown },
                    open,
                    toggle,
                    onVisibilityChange = { state.eventSink(ClubSettingsEvent.VisibilityChanged(it)) },
                    onJoinPolicyChange = { state.eventSink(ClubSettingsEvent.JoinPolicyChanged(it)) },
                    onMembersShownChange = { state.eventSink(ClubSettingsEvent.MembersShownChanged(it)) },
                    enabled = enabled,
                )
                AppStripDivider()
                AppSwitchRow(
                    stringResource(Res.string.club_settings_app_access),
                    state.appAccess,
                    { state.eventSink(ClubSettingsEvent.AppAccessChanged(it)) },
                    summary = stringResource(Res.string.club_settings_app_access_help),
                    enabled = enabled,
                    placement = HighlightPlacement.Fill,
                )
            }
            AreaError(state, ClubSettingsArea.Access)
        }
    }
}

/** Rules: a strip saying how many and where they show, opening to the rules, each opening its sheet, and Add rule (design D3). */
private fun LazyListScope.rules(state: ClubSettingsState, open: String?, toggle: (String) -> Unit) {
    item(key = "rules") {
        ClubSection(stringResource(Res.string.club_settings_rules)) {
            AppStripCard {
                AppSummaryStrip(
                    ClubSettingsTexts.rulesTitle(state.rules.size).string(),
                    ClubSettingsTexts.rulesLine.string(),
                    open == RULES,
                    { toggle(RULES) },
                ) {
                    RuleRows(state)
                }
            }
            AreaError(state, ClubSettingsArea.Rules)
        }
    }
}

/** Features: Discussions as a switch saying whether it's on, which turns it on for a club made before it (design D3). */
private fun LazyListScope.features(state: ClubSettingsState) {
    val on = state.discussionsOn ?: return
    item(key = "features") {
        ClubSection(stringResource(Res.string.club_settings_features)) {
            AppStripCard {
                AppSwitchRow(
                    stringResource(Res.string.club_settings_discussions),
                    on,
                    { if (it) state.eventSink(ClubSettingsEvent.TurnOnDiscussions) },
                    summary = ClubSettingsTexts.discussionsLine(on)?.string(),
                    enabled = state.canTurnOnDiscussions,
                    placement = HighlightPlacement.Fill,
                )
            }
            AreaError(state, ClubSettingsArea.Features)
        }
    }
}

/** Ownership, for owners: Hand over, opening its picker, and Delete club in the error colour, opening its confirmation (design D3). */
private fun LazyListScope.ownership(state: ClubSettingsState) {
    item(key = "ownership") {
        ClubSection(stringResource(Res.string.club_settings_ownership)) {
            AppStripCard {
                AppListRow(
                    ClubSettingsTexts.handOver.string(),
                    summary = ClubSettingsTexts.handOverLine.string(),
                    onClick = { state.eventSink(ClubSettingsEvent.AskHandOver) },
                    enabled = state.canHandOver,
                    placement = HighlightPlacement.Fill,
                    trailing = { PlatformIcon(AppIcon.Chevron, null) },
                )
                AppStripDivider()
                AppListRow(
                    stringResource(Res.string.club_delete),
                    summary = ClubSettingsTexts.deleteLine.string(),
                    onClick = { state.eventSink(ClubSettingsEvent.AskDelete) },
                    enabled = state.canDelete && !state.saving,
                    placement = HighlightPlacement.Fill,
                    destructive = true,
                )
            }
            AreaError(state, ClubSettingsArea.Ownership)
        }
    }
}

/** What failed under [area], when a save there did (design D4). */
@Composable
internal fun AreaError(state: ClubSettingsState, area: ClubSettingsArea) {
    state.errorIn(area)?.let { ErrorText(it, Modifier.padding(horizontal = 16.dp).padding(top = 8.dp)) }
}
