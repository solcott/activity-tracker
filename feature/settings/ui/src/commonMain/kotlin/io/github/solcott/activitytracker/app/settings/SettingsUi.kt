package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.gear.GearListScreen
import io.github.solcott.activitytracker.app.profile.BlockListKind
import io.github.solcott.activitytracker.app.profile.BlockListScreen
import io.github.solcott.activitytracker.app.sensors.SensorsScreen
import io.github.solcott.activitytracker.app.sensors.SensorsTexts
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.SearchField
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.settings_activity_defaults
import io.github.solcott.activitytracker.composeApp.resources.settings_blocked_accounts
import io.github.solcott.activitytracker.composeApp.resources.settings_gear
import io.github.solcott.activitytracker.composeApp.resources.settings_moderation
import io.github.solcott.activitytracker.composeApp.resources.settings_muted_accounts
import io.github.solcott.activitytracker.composeApp.resources.settings_privacy_zones
import io.github.solcott.activitytracker.composeApp.resources.settings_search_clear
import io.github.solcott.activitytracker.composeApp.resources.settings_search_hint
import io.github.solcott.activitytracker.composeApp.resources.settings_section_account
import io.github.solcott.activitytracker.composeApp.resources.settings_section_general
import io.github.solcott.activitytracker.composeApp.resources.settings_section_privacy
import io.github.solcott.activitytracker.composeApp.resources.settings_section_safety
import io.github.solcott.activitytracker.composeApp.resources.settings_section_training
import io.github.solcott.activitytracker.composeApp.resources.settings_segments_and_groups
import io.github.solcott.activitytracker.composeApp.resources.settings_title
import io.github.solcott.activitytracker.composeApp.resources.settings_units_heading
import io.github.solcott.activitytracker.composeApp.resources.settings_zones
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Settings' list (ui/settings-layout): Search settings over cards of rows under plain headings. The account card first, the units chosen in
 * place, then a row per page summarising it. While something is typed, the matches show in place of the list, each drawn as the setting
 * itself and changed there (ui/settings-search). On a wide window the shell shows the chosen page beside it, and the list marks its row.
 */
@CircuitInject(SettingsScreen::class, SessionScope::class)
@Composable
fun SettingsUi(state: SettingsState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    // The index in the shown words, which the presenter matches what's typed against.
    val words = SettingsIndex.searchTexts().map { it.string() }
    val sink by rememberUpdatedState(state.eventSink)
    DisposableEffect(words) {
        sink(SettingsEvent.SearchWords(words))
        onDispose {}
    }
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.settings_title),
                onBack = { state.eventSink(SettingsEvent.Back) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SearchField(state.search, stringResource(Res.string.settings_search_hint), Modifier.fillMaxWidth())
            val results = state.results
            if (results == null) SettingsList(state) else SearchResults(state, results)
            state.error?.let { ErrorText(it) }
        }
    }
}

/** The list as it shows with nothing typed: the sections in order, each a card of rows. */
@Composable
private fun SettingsList(state: SettingsState) {
    val pane = LocalSettingsPane.current
    val open = { page: SettingsPage -> state.eventSink(SettingsEvent.Open(page)) }
    SettingsGroup(stringResource(Res.string.settings_section_account)) {
        AccountCard(state, pane.marks(AccountScreen)) { open(AccountScreen) }
    }
    SettingsGroup(stringResource(Res.string.settings_section_general)) {
        SegmentedSetting(
            stringResource(Res.string.settings_units_heading),
            SettingsTexts.unitsOptions.toImmutableList(),
            state.units.name,
            enabled = !state.saving,
            onSelect = { key -> state.eventSink(SettingsEvent.UnitsChanged(enumValueOf<UnitSystem>(key))) },
            note = SettingsTexts.unitsNote(state.units, state.saving).takeIf { state.saving },
        )
    }
    SettingsGroup(stringResource(Res.string.settings_section_privacy)) {
        PageRow(
            stringResource(Res.string.settings_activity_defaults),
            SettingsTexts.defaultVisibility(state.defaultActivityVisibility)?.string(),
            { open(ActivityDefaultsScreen) },
            selected = pane.marks(ActivityDefaultsScreen),
        )
        AppStripDivider()
        PageRow(
            stringResource(Res.string.settings_privacy_zones),
            SettingsTexts.privacyZones(state.privacyZoneCount, state.hidesRouteEnds)?.string(),
            { open(PrivacyZonesScreen) },
            selected = pane.marks(PrivacyZonesScreen),
        )
        // In place of the two choices below, which are left out until they're read.
        state.readError?.let {
            AppStripDivider()
            ErrorRetryRow(it, { state.eventSink(SettingsEvent.Retry) })
        }
        // Whether a link opens Public activities and posts without an account (profile/signed-out-visibility); once it's read.
        state.signedOutShown?.let { shown ->
            AppStripDivider()
            SettingSwitch(
                SettingsTexts.signedOut.string(),
                shown,
                enabled = !state.savingSignedOut,
                { state.eventSink(SettingsEvent.SignedOutShownChanged(it)) },
                SettingsTexts.signedOutExplanation,
                SettingsTexts.signedOutStatus(state),
            )
        }
        // Who can mention the athlete (graph/mention-policy), opening in place; once it's read.
        state.mentions?.let { mentions ->
            var choosing by rememberSaveable { mutableStateOf(false) }
            AppStripDivider()
            MatchRow(mentions, choosing, { choosing = !choosing }, state.eventSink)
        }
        // This device's choice to search Bluesky at sign-in, the login offer's (auth/handle-typeahead); once it's read.
        state.blueskySearch?.let { on ->
            AppStripDivider()
            SettingSwitch(
                SettingsTexts.blueskySearch.string(),
                on,
                enabled = true,
                { state.eventSink(SettingsEvent.BlueskySearchChanged(it)) },
                SettingsTexts.blueskySearchExplanation,
                null,
            )
        }
        AppStripDivider()
        PageRow(
            stringResource(Res.string.settings_segments_and_groups),
            SettingsTexts.segmentMatching(state.segmentMatching)?.string(),
            { open(SegmentsAndGroupsScreen) },
            selected = pane.marks(SegmentsAndGroupsScreen),
        )
        AppStripDivider()
        PageRow(
            ClubsSettingsTexts.title.string(),
            ClubsSettingsTexts.summary(state.clubsShownByDefault)?.string(),
            { open(ClubsSettingsScreen) },
            selected = pane.marks(ClubsSettingsScreen),
        )
        AppStripDivider()
        PageRow(
            AiUseTexts.title.string(),
            state.aiUse?.string(),
            { open(AiUseScreen) },
            selected = pane.marks(AiUseScreen),
        )
        AppStripDivider()
        PageRow(
            OrganizationSettingsTexts.title.string(),
            state.organization?.string(),
            { open(OrganizationSettingsScreen) },
            selected = pane.marks(OrganizationSettingsScreen),
        )
    }
    SettingsGroup(stringResource(Res.string.settings_section_training)) {
        PageRow(stringResource(Res.string.settings_zones), null, { open(TrainingZonesScreen) }, selected = pane.marks(TrainingZonesScreen))
        AppStripDivider()
        PageRow(stringResource(Res.string.settings_gear), null, { open(GearListScreen) }, selected = pane.marks(GearListScreen))
        state.sensors?.let { summary ->
            AppStripDivider()
            PageRow(SensorsTexts.title.string(), summary.string(), { open(SensorsScreen) }, selected = pane.marks(SensorsScreen))
        }
    }
    SettingsGroup(stringResource(Res.string.settings_section_safety)) {
        val blocked = BlockListScreen(BlockListKind.Blocked)
        val muted = BlockListScreen(BlockListKind.Muted)
        PageRow(stringResource(Res.string.settings_blocked_accounts), null, { open(blocked) }, selected = pane.marks(blocked))
        AppStripDivider()
        PageRow(stringResource(Res.string.settings_muted_accounts), null, { open(muted) }, selected = pane.marks(muted))
    }
    // Moderators review on desktop and web, where the labeler's queue is; it opens full width.
    if (state.canModerate && !LocalUiPlatform.current.isMobile) {
        SettingsGroup(null) {
            PageRow(stringResource(Res.string.settings_moderation), null, { state.eventSink(SettingsEvent.OpenModeration) })
        }
    }
}

/** The account card's one row: the avatar, the display name (or handle) over the handle, and that the sign-in needs renewing. */
@Composable
private fun AccountCard(state: SettingsState, selected: Boolean, onClick: () -> Unit) {
    AccountHeader(
        state.avatar,
        state.accountName,
        state.handle,
        Modifier.fillMaxWidth()
            .highlight(selected = selected, placement = HighlightPlacement.Row)
            .semantics(mergeDescendants = true) { this.selected = selected }
            .clickable(role = Role.Button, onClick = onClick)
            .highlightInset(placement = HighlightPlacement.Row),
        summary = SettingsTexts.accountSummary(state)?.string(),
    ) {
        PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** What a search found, grouped by page under its name, or that nothing matched, with a way back to the list. */
@Composable
private fun SearchResults(state: SettingsState, results: ImmutableList<SettingsResultGroup>) {
    if (results.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(SettingsTexts.searchNone(state.search.text.toString()).string(), style = MaterialTheme.typography.bodyLarge)
            AppSecondaryButton(onClick = { state.eventSink(SettingsEvent.ClearSearch) }) {
                Text(stringResource(Res.string.settings_search_clear))
            }
        }
        return
    }
    for (group in results) {
        // One strip open per card, as on the pages.
        var open by rememberSaveable(group.title.toString()) { mutableStateOf<String?>(null) }
        SettingsGroup(group.title.string()) {
            AppStripRows(group.matches) { _, match ->
                MatchRow(match, open == match.key, { open = if (open == match.key) null else match.key }, state.eventSink)
            }
        }
    }
}

/** One match, drawn as the setting itself: a page's row, a switch, or a choice. */
@Composable
private fun MatchRow(match: SettingsMatch, isOpen: Boolean, onToggle: () -> Unit, eventSink: (SettingsEvent) -> Unit) {
    when (match) {
        is SettingsMatch.Page -> PageRow(match.title.string(), match.summary?.string(), { eventSink(SettingsEvent.OpenMatch(match.key)) })
        is SettingsMatch.Toggle ->
            SettingSwitch(
                match.title.string(),
                match.checked,
                match.enabled,
                { eventSink(SettingsEvent.Toggle(match.key, it)) },
                match.explanation,
                match.note,
            )
        is SettingsMatch.Choice ->
            if (match.segmented) {
                SegmentedSetting(
                    match.title.string(),
                    match.options,
                    match.selected,
                    match.enabled,
                    { eventSink(SettingsEvent.Choose(match.key, it)) },
                    match.note,
                )
            } else {
                ChoiceStrip(
                    match.title.string(),
                    match.summary.string(),
                    match.options,
                    match.selected,
                    match.enabled,
                    isOpen,
                    onToggle,
                    { eventSink(SettingsEvent.Choose(match.key, it)) },
                    note = match.note,
                    about = match.explanation,
                )
            }
    }
}
