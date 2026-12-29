package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.popUntil
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.moderation.ModerationScreen
import io.github.solcott.activitytracker.app.rememberRetainedExtra
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.sensors.SensorsTexts
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.auth.GrantStatus
import io.github.solcott.activitytracker.data.clubs.ClubPrefsRepository
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.moderation.ModerationRepository
import io.github.solcott.activitytracker.data.profile.AiPreferenceRepository
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.sensors.PairedSensors
import io.github.solcott.activitytracker.sensors.SensorHub
import io.github.solcott.activitytracker.textfield.clearText
import io.github.solcott.activitytracker.textfield.rememberTextFieldState

@CircuitInject(SettingsScreen::class, SessionScope::class)
@Composable
fun SettingsPresenter(
    navigator: Navigator,
    clients: SessionClients,
    sources: SettingsSources,
    moderation: ModerationRepository,
    profiles: ProfileRepository,
    clubPrefs: ClubPrefsRepository,
    aiPreferences: AiPreferenceRepository,
    sensorHub: SensorHub,
    pairedSensors: PairedSensors,
): SettingsState {
    var error by remember { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    val units = rememberUnitsSetting(sources.units, flights) { error = it }
    // The rows' summaries, each left out while unread: a failed read leaves it out, and the page says why.
    val defaultVisibility by sources.defaults.current.collectAsState()
    LaunchedEffect(Unit) { runSuspendCatching { sources.defaults.load() } }
    val privacySettings by sources.privacy.current.collectAsState()
    LaunchedEffect(Unit) { sources.privacy.refresh() }
    val segments by sources.segmentPrefs.current.collectAsState()
    LaunchedEffect(Unit) { runSuspendCatching { sources.segmentPrefs.refresh() } }
    val clubChoices by clubPrefs.current.collectAsState()
    LaunchedEffect(Unit) { runSuspendCatching { clubPrefs.refresh() } }
    val aiUse by aiPreferences.current.collectAsState()
    LaunchedEffect(Unit) { runSuspendCatching { aiPreferences.preferences() } }
    val paired by remember(pairedSensors) { pairedSensors.paired }.collectAsState(emptyList())
    // Asked once a session; an AppView that can't say leaves the entry out.
    val canModerate = rememberRetainedExtra(clearOnFailure = true) { runSuspendCatching { moderation.canModerate() }.getOrNull() } ?: false
    // The account card's name and picture; the handle alone until the profile is read, or if it can't be.
    val profile = rememberRetainedExtra(clearOnFailure = true) { runSuspendCatching { profiles.profile(clients.did.value) }.getOrNull() }

    // The PDS's answer about Spaces can land after Settings opens, and changes whether signing in again would help.
    val support by clients.spacesSupport.collectAsState()
    val needsSignIn = remember(support) { clients.grantStatus is GrantStatus.Outdated }

    // Search (ui/settings-search): the pages' holders are read only while something is typed.
    val search = rememberTextFieldState()
    var words by remember { mutableStateOf<List<String>>(emptyList()) }
    val query = search.text.toString()
    // The signed-out switch on the list itself, which search's result shares (profile/signed-out-visibility).
    val signedOut = rememberSignedOutSetting(profiles, flights) { error = it }
    val blueskySearch = rememberBlueskySearchToggle(sources.blueskySearch, flights)
    val mentions = rememberMentionSetting(profiles, sources.organizations, flights) { error = it }
    val read = rememberSettingsRead(signedOut::read, mentions::read)
    val holders = if (query.isBlank()) null else rememberSearchHolders(sources, flights, signedOut, mentions) { error = it }

    val state =
        SettingsState(
            clients.handle.value,
            needsSignIn,
            units.units,
            units.saving,
            error,
            defaultActivityVisibility = defaultVisibility?.activity,
            privacyZoneCount = privacySettings?.zones?.size,
            hidesRouteEnds = (privacySettings?.hideEndsMeters ?: 0) > 0,
            segmentMatching = segments?.isOn,
            clubsShownByDefault = clubChoices?.let { !it.hideByDefault },
            aiUse = AiUseTexts.summary(aiUse),
            organization = profile?.let { OrganizationSettingsTexts.summary(it.organization?.kind, known = true) },
            sensors = if (sensorHub.isSupported) SensorsTexts.summary(paired) else null,
            canModerate = canModerate,
            signedOutShown = signedOut.shown,
            bskyHidesSignedOut = profile?.signedOutLabel == true,
            savingSignedOut = signedOut.saving,
            mentions = mentions.choice,
            readError = read.error,
            blueskySearch = blueskySearch.on,
            displayName = profile?.displayName,
            avatar = profile?.avatar,
            search = search,
        ) {}
    return state.copy(results = holders?.let { searchResults(query, words, it, state) }) { event ->
        when (event) {
            // Settings' own back leaves it: on a wide window that also closes the page shown beside the list.
            SettingsEvent.Back -> {
                navigator.popUntil { it is SettingsScreen }
                navigator.pop()
            }

            SettingsEvent.Retry -> read.retry()

            is SettingsEvent.UnitsChanged -> units.set(event.units)

            is SettingsEvent.Open -> navigator.openFromSettings(event.page)

            SettingsEvent.OpenModeration -> if (canModerate) navigator.openFromSettings(ModerationScreen)

            is SettingsEvent.SignedOutShownChanged -> signedOut.set(event.shown)

            is SettingsEvent.BlueskySearchChanged -> blueskySearch.set(event.on)

            is SettingsEvent.SearchWords -> words = event.words

            is SettingsEvent.OpenMatch -> pageOf(event.key)?.let { navigator.openFromSettings(it) }

            is SettingsEvent.Toggle -> holders?.toggle(event.key, event.on)

            is SettingsEvent.Choose ->
                if (event.key == SettingsIndex.Keys.MENTIONS) mentions.set(event.choice) else holders?.choose(event.key, event.choice)

            SettingsEvent.ClearSearch -> search.clearText()
        }
    }
}

/**
 * Opens [screen] in place of whichever page Settings has open. On a phone Settings is on top, so nothing pops; on a wide window this swaps
 * the detail pane's page rather than stacking a second one on it.
 */
private fun Navigator.openFromSettings(screen: Screen) {
    popUntil { it is SettingsScreen }
    goTo(screen)
}
