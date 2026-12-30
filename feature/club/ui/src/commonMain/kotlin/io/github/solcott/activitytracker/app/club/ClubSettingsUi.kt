package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.VouchTexts
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppTabs
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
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
 * features, ownership), switched by tabs under the title; a moderator gets People with no control. Each part shows only to the roles that
 * can change it, every choice saves at once, and a failed save says why under the part it was made in.
 */
@CircuitInject(ClubSettingsScreen::class, SessionScope::class)
@Composable
fun ClubSettingsUi(state: ClubSettingsState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(ClubSettingsEvent.Retry) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val toggle = { strip: String -> open = if (open == strip) null else strip }
    // Edge to edge: every item pads itself to the 16dp gutter, as the club page's do, so a group isn't inset twice.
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
                AppTabs(
                    state.parts.map { ClubSettingsTexts.part(it.part).string() }.toImmutableList(),
                    selected = state.shownPart.ordinal,
                    onSelect = { state.eventSink(ClubSettingsEvent.ViewChosen(ClubSettingsPart.entries[it])) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        val opens = state.opens
        gapUnderTabs(opens)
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
                invites(state, first = opens == SettingsOpens.Heading)
                members(state)
            }
            ClubSettingsPart.Club -> {
                if (state.canEditClub) profile(state, first = opens == SettingsOpens.Heading)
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

/** What opens a part under the tabs, so that it is seen [PageRhythm.UnderTabs] under them. */
private sealed interface SettingsOpens {
    /** Something with [space] of its own over it. */
    data class With(val space: Dp) : SettingsOpens

    /** A group's heading, which takes its gap from the page. */
    data object Heading : SettingsOpens
}

/** What opens the shown part, in the order [ClubSettingsUi] lays it out; null with no tabs over it. */
private val ClubSettingsState.opens: SettingsOpens?
    get() {
        val people = shownPart == ClubSettingsPart.People
        val requestsFailed = people && (requestsError != null || errorIn(ClubSettingsArea.Requests) != null)
        return when {
            !offersParts -> null
            !canAct -> SettingsOpens.With(16.dp)
            pageError != null -> SettingsOpens.With(NOTE_SPACE)
            onlyOwner -> SettingsOpens.With(NOTICE_SPACE)
            people && showsReportsBanner -> SettingsOpens.With(BANNER_SPACE)
            people && showsNoRequests -> SettingsOpens.With(NOTE_SPACE)
            people && requests.isNotEmpty() -> SettingsOpens.With(BANNER_SPACE)
            requestsFailed -> SettingsOpens.With(NOTE_SPACE)
            else -> SettingsOpens.Heading
        }
    }

/** What is left of the gap under the tabs over something with some of its own. */
private fun LazyListScope.gapUnderTabs(opens: SettingsOpens?) {
    if (opens is SettingsOpens.With) item(key = "underTabs") { Spacer(Modifier.height(PageRhythm.UnderTabs - opens.space)) }
}

/** The space each has over it: a notice, a note or an error, and a waiting banner, whose tinted row keeps 8dp of its own. */
private val NOTICE_SPACE = 6.dp
private val NOTE_SPACE = 8.dp
private val BANNER_SPACE = 14.dp

/** A strip's key in [ClubSettingsUi]'s one open strip. */
internal const val VISIBILITY = "visibility"
internal const val JOIN = "join"
internal const val RULES = "rules"

/** Profile: one row naming the club, its sports and home, opening Edit club profile (design D3, D5). */
private fun LazyListScope.profile(state: ClubSettingsState, first: Boolean) {
    val club = state.view ?: return
    item(key = "profile") {
        AppGroup(
            title = stringResource(Res.string.club_settings_profile),
            top = if (first) PageRhythm.UnderTabs else PageRhythm.SectionGap,
        ) {
            AppListRow(
                club.basic.displayName,
                summary = ClubSettingsTexts.profileLine(club)?.string(),
                onClick = { state.eventSink(ClubSettingsEvent.EditProfile) },
                enabled = state.canAct,
                placement = HighlightPlacement.Row,
                trailing = { PlatformIcon(AppIcon.Chevron, null) },
            )
        }
    }
}

/** The organizations the club verifies (clubs/delegated-verification): one row saying what its scope covers, for owners and admins. */
private fun LazyListScope.verifiedOrganizations(state: ClubSettingsState) {
    item(key = "verified") {
        AppGroup(title = VouchTexts.title.string()) {
            // The section heading names the page, so the row says what the club verifies rather than repeating it.
            AppListRow(
                state.verifiedOrganizationsLine?.string() ?: VouchTexts.title.string(),
                onClick = { state.eventSink(ClubSettingsEvent.OpenVerifiedOrganizations) },
                placement = HighlightPlacement.Row,
                trailing = { PlatformIcon(AppIcon.Chevron, null) },
            )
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
        AppGroup(title = stringResource(Res.string.club_settings_access)) {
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
                placement = HighlightPlacement.Row,
            )
            AreaError(state, ClubSettingsArea.Access)
        }
    }
}

/** Rules: a strip saying how many and where they show, opening to the rules, each opening its sheet, and Add rule (design D3). */
private fun LazyListScope.rules(state: ClubSettingsState, open: String?, toggle: (String) -> Unit) {
    item(key = "rules") {
        AppGroup(title = stringResource(Res.string.club_settings_rules)) {
            AppSummaryStrip(
                ClubSettingsTexts.rulesTitle(state.rules.size).string(),
                ClubSettingsTexts.rulesLine.string(),
                open == RULES,
                { toggle(RULES) },
            ) {
                RuleRows(state)
            }
            AreaError(state, ClubSettingsArea.Rules)
        }
    }
}

/**
 * Features: Discussions as a switch saying whether it's on, which turns it on for a club made before it (design D3), or why that couldn't
 * be read, with Retry.
 */
private fun LazyListScope.features(state: ClubSettingsState) {
    val on = state.discussionsOn
    val error = state.discussionsError
    if (on == null && error == null) return
    item(key = "features") {
        AppGroup(title = stringResource(Res.string.club_settings_features)) {
            if (on != null) {
                AppSwitchRow(
                    stringResource(Res.string.club_settings_discussions),
                    on,
                    { if (it) state.eventSink(ClubSettingsEvent.TurnOnDiscussions) },
                    summary = ClubSettingsTexts.discussionsLine(on)?.string(),
                    enabled = state.canTurnOnDiscussions,
                    placement = HighlightPlacement.Row,
                )
            } else {
                error?.let { ErrorRetryRow(it, { state.eventSink(ClubSettingsEvent.Retry) }) }
            }
            AreaError(state, ClubSettingsArea.Features)
        }
    }
}

/** Ownership, for owners: Hand over, opening its picker, and Delete club in the error colour, opening its confirmation (design D3). */
private fun LazyListScope.ownership(state: ClubSettingsState) {
    item(key = "ownership") {
        AppGroup(title = stringResource(Res.string.club_settings_ownership)) {
            AppListRow(
                ClubSettingsTexts.handOver.string(),
                summary = ClubSettingsTexts.handOverLine.string(),
                onClick = { state.eventSink(ClubSettingsEvent.AskHandOver) },
                enabled = state.canHandOver,
                placement = HighlightPlacement.Row,
                trailing = { PlatformIcon(AppIcon.Chevron, null) },
            )
            AppStripDivider()
            AppListRow(
                stringResource(Res.string.club_delete),
                summary = ClubSettingsTexts.deleteLine.string(),
                onClick = { state.eventSink(ClubSettingsEvent.AskDelete) },
                enabled = state.canDelete && !state.saving,
                placement = HighlightPlacement.Row,
                destructive = true,
            )
            AreaError(state, ClubSettingsArea.Ownership)
        }
    }
}

/** What failed under [area], when a save there did (design D4). */
@Composable
internal fun AreaError(state: ClubSettingsState, area: ClubSettingsArea) {
    state.errorIn(area)?.let { ErrorText(it, Modifier.padding(top = 8.dp)) }
}
