package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.gear.GearListScreen
import io.github.solcott.activitytracker.app.profile.BlockListKind
import io.github.solcott.activitytracker.app.profile.BlockListScreen
import io.github.solcott.activitytracker.app.sensors.SensorsScreen
import io.github.solcott.activitytracker.app.settings.SettingsIndex.Keys
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.data.activity.ActivityDefaults
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.auth.BlueskySearchSetting
import io.github.solcott.activitytracker.data.profile.OrganizationRepository
import io.github.solcott.activitytracker.data.segments.GroupChoice
import io.github.solcott.activitytracker.data.segments.GroupPrefsRepository
import io.github.solcott.activitytracker.data.segments.LeaderboardBracketsRepository
import io.github.solcott.activitytracker.data.segments.SegmentPrefsRepository
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** What Settings' search reads and changes its matches through: the repositories behind the pages' holders. */
@Inject
@Suppress("LongParameterList") // One repository per kind of setting the search reaches.
class SettingsSources(
    val units: UnitsRepository,
    val defaults: ActivityDefaults,
    val privacy: PrivacyZones,
    val segmentPrefs: SegmentPrefsRepository,
    val leaderboardBrackets: LeaderboardBracketsRepository,
    val groupPrefs: GroupPrefsRepository,
    val blueskySearch: BlueskySearchSetting,
    val organizations: OrganizationRepository,
)

/**
 * The pages' holders while something is typed in Search settings (ui/settings-search): the same holders the pages change their settings
 * through, so a change from the results saves, waits, caps and fails exactly as it does there.
 */
@Stable
@Suppress("TooManyFunctions", "LongParameterList") // A holder per setting kind; toggle, choose and match each, a builder per choice.
internal class SearchHolders(
    val units: UnitsSetting,
    val defaults: DefaultVisibilitySettings,
    val zones: PrivacyZoneSettings,
    val segments: SegmentMatchingSetting,
    val groups: GroupActivitiesSetting,
    val signedOut: SignedOutSetting,
    val mentions: MentionSetting,
    val blueskySearch: BlueskySearchToggle,
) {
    private val segmentsState: SegmentsAndGroupsState
        get() = segmentsAndGroupsState(segments, groups, null)

    /** Turns the switch with [key] [on] or off. */
    fun toggle(key: String, on: Boolean) {
        when (key) {
            Keys.MATCHING -> segments.onEvent(SegmentsAndGroupsEvent.SegmentMatchingChanged(on))
            Keys.LEADERBOARDS -> segments.onEvent(SegmentsAndGroupsEvent.LeaderboardsChanged(on))
            Keys.BRACKETS -> segments.onEvent(SegmentsAndGroupsEvent.BracketBoardsChanged(on))
            Keys.SIGNED_OUT -> signedOut.set(on)
            Keys.BLUESKY_SEARCH -> blueskySearch.set(on)
        }
    }

    /** Chooses [choice] for the choice with [key]; an option the page wouldn't offer (a capped audience) changes nothing. */
    fun choose(key: String, choice: String) {
        val fields = defaults.fields
        when {
            key == Keys.UNITS -> UnitSystem.entries.firstOrNull { it.name == choice }?.let(units::set)
            key == Keys.DEFAULTS_ACTIVITY -> if (choice in Visibility.all) defaults.onEvent(VisibilityEvent.ActivityChanged(choice))
            key.startsWith(Keys.DEFAULTS_CATEGORY) -> {
                val category = key.removePrefix(Keys.DEFAULTS_CATEGORY)
                if (fields != null && choice in fields.categoryOptions) defaults.onEvent(VisibilityEvent.CategoryChanged(category, choice))
            }
            key == Keys.HIDE_ENDS -> choice.toIntOrNull()?.takeIf { it == 0 || it in PRIVACY_CHOICES }?.let(zones::setHideEnds)
            key.startsWith(Keys.zone(0).dropLast(1)) -> {
                val index = key.substringAfterLast('.').toIntOrNull() ?: return
                choice.toIntOrNull()?.takeIf { it in PRIVACY_CHOICES }?.let { zones.setRadius(index, it) }
            }
            key == Keys.MENTIONS -> mentions.set(choice)
            key == Keys.GROUPS -> GroupChoice.entries.firstOrNull { it.name == choice }?.let(groups::set)
        }
    }

    /** The settings the index lists, each drawn as itself with its current value; those not read yet are left out. */
    fun matchesOf(entry: SettingsIndexEntry, summaries: SettingsState): List<SettingsMatch> =
        when (entry.kind) {
            SettingKind.PAGE -> listOf(SettingsMatch.Page(entry.key, entry.title, pageSummary(entry.key, summaries)))
            SettingKind.TOGGLE -> listOfNotNull(toggleOf(entry, summaries))
            SettingKind.CHOICE -> choicesOf(entry)
            SettingKind.VALUE -> emptyList()
        }

    private fun pageSummary(key: String, state: SettingsState): AppText? =
        when (key) {
            Keys.ACCOUNT -> SettingsTexts.accountSummary(state)
            Keys.DEFAULTS -> SettingsTexts.defaultVisibility(state.defaultActivityVisibility)
            Keys.PRIVACY_ZONES -> SettingsTexts.privacyZones(state.privacyZoneCount, state.hidesRouteEnds)
            Keys.SEGMENTS -> SettingsTexts.segmentMatching(state.segmentMatching)
            Keys.SENSORS -> state.sensors
            else -> null
        }

    private fun toggleOf(entry: SettingsIndexEntry, summaries: SettingsState): SettingsMatch.Toggle? =
        when (entry.key) {
            Keys.SIGNED_OUT ->
                signedOut.shown?.let { shown ->
                    SettingsMatch.Toggle(
                        entry.key,
                        entry.title,
                        shown,
                        enabled = !signedOut.saving,
                        SettingsTexts.signedOutExplanation,
                        SettingsTexts.signedOutStatus(signedOut.saving, summaries.bskyHidesSignedOut),
                    )
                }
            Keys.BLUESKY_SEARCH ->
                blueskySearch.on?.let { on ->
                    SettingsMatch.Toggle(entry.key, entry.title, on, enabled = true, SettingsTexts.blueskySearchExplanation, null)
                }
            else -> segmentsToggleOf(entry)
        }

    private fun segmentsToggleOf(entry: SettingsIndexEntry): SettingsMatch.Toggle? {
        val state = segmentsState
        val note = SettingsTexts.segmentsStatus(state)
        return when (entry.key) {
            Keys.MATCHING ->
                SettingsMatch.Toggle(
                        entry.key,
                        entry.title,
                        checked = state.segmentMatching == true,
                        enabled = state.canChangeMatching,
                        explanation = SettingsTexts.matchingExplanation,
                        note = note,
                    )
                    .takeIf { state.segmentMatching != null || !state.canUseSegments }
            Keys.LEADERBOARDS ->
                state.showOnLeaderboards
                    ?.takeIf { state.offersLeaderboards }
                    ?.let { shown ->
                        SettingsMatch.Toggle(
                            entry.key,
                            entry.title,
                            shown,
                            state.canChangeLeaderboards,
                            SettingsTexts.leaderboardsExplanation,
                            note,
                        )
                    }
            Keys.BRACKETS ->
                state.bracketBoards
                    ?.takeIf { state.offersBracketBoards }
                    ?.let { on ->
                        SettingsMatch.Toggle(
                            entry.key,
                            entry.title,
                            on,
                            state.canChangeBracketBoards,
                            SettingsTexts.bracketsExplanation,
                            note,
                        )
                    }
            else -> null
        }
    }

    private fun choicesOf(entry: SettingsIndexEntry): List<SettingsMatch> {
        val fields = defaults.fields
        return when {
            entry.key == Keys.UNITS -> listOf(unitsChoice(entry))
            entry.key == Keys.DEFAULTS_ACTIVITY && fields != null -> listOf(activityChoice(entry, fields))
            entry.key.startsWith(Keys.DEFAULTS_CATEGORY) && fields != null -> listOfNotNull(categoryChoice(entry, fields))
            entry.key == Keys.ZONE_RADIUS -> zoneChoices()
            entry.key == Keys.HIDE_ENDS && zones.zones != null -> listOf(hideEndsChoice(entry))
            entry.key == Keys.GROUPS -> listOfNotNull(groupChoice(entry))
            entry.key == Keys.MENTIONS -> listOfNotNull(mentions.choice)
            else -> emptyList()
        }
    }

    private fun unitsChoice(entry: SettingsIndexEntry): SettingsMatch =
        choice(
            entry,
            summary = SettingsTexts.unitsNote(units.units, saving = false),
            options = SettingsTexts.unitsOptions,
            selected = units.units.name,
            enabled = !units.saving,
            segmented = true,
            note = AppText.named("action_saving").takeIf { units.saving },
        )

    private fun activityChoice(entry: SettingsIndexEntry, fields: VisibilityFields): SettingsMatch =
        choice(
            entry,
            LabelText.visibility(fields.activity),
            SettingsTexts.activityOptions(fields),
            fields.activity,
            fields.canChoose && !defaults.saving,
            note = SettingsTexts.defaultsStatus(fields, defaults.saving),
        )

    /** A detail category's default, or none when the defaults hold no such category. */
    private fun categoryChoice(entry: SettingsIndexEntry, fields: VisibilityFields): SettingsMatch? {
        val category = entry.key.removePrefix(Keys.DEFAULTS_CATEGORY)
        return fields.categories
            .firstOrNull { it.category == category }
            ?.let { shown ->
                choice(
                    entry,
                    LabelText.visibility(shown.visibility),
                    SettingsTexts.categoryOptions(fields),
                    shown.visibility,
                    fields.canChoose && !defaults.saving,
                    note = SettingsTexts.defaultsStatus(fields, defaults.saving),
                )
            }
    }

    /** Each privacy zone's radius as a choice of its own, named after the zone; none until the zones have been read. */
    private fun zoneChoices(): List<SettingsMatch> {
        val metric = units.units
        return zones.zones.orEmpty().mapIndexed { index, zone ->
            SettingsMatch.Choice(
                Keys.zone(index),
                ZoneTexts.privacyZoneName(zone, index),
                PrivacyZonesTexts.distance(zone.radiusMeters, metric),
                SettingsTexts.distanceOptions(PRIVACY_CHOICES, metric).toImmutableList(),
                zone.radiusMeters.toString(),
                zones.enabled,
                note = zonesNote(),
            )
        }
    }

    private fun hideEndsChoice(entry: SettingsIndexEntry): SettingsMatch =
        choice(
            entry,
            PrivacyZonesTexts.distance(zones.hideEndsMeters, units.units),
            SettingsTexts.distanceOptions(listOf(0) + PRIVACY_CHOICES, units.units),
            zones.hideEndsMeters.toString(),
            zones.enabled,
            note = zonesNote(),
        )

    /** Grouping, or none while it is still being read. */
    private fun groupChoice(entry: SettingsIndexEntry): SettingsMatch? {
        val state = segmentsState
        val shown = state.groupOptions.first { it.choice == state.shownGroupChoice }
        return choice(
                entry,
                shown.label,
                SettingsTexts.groupOptions(state),
                state.shownGroupChoice.name,
                state.canChangeGroups,
                note = SettingsTexts.groupsStatus(state),
            )
            .takeUnless { state.groupActivities == null && state.canUseGroups }
    }

    private fun zonesNote(): AppText? =
        when {
            zones.needsSignIn -> AppText.named("privacy_zones_sign_in_again")
            zones.saving -> AppText.named("action_saving")
            else -> null
        }

    @Suppress("LongParameterList") // A choice strip's parts.
    private fun choice(
        entry: SettingsIndexEntry,
        summary: AppText,
        options: List<ChoiceOption>,
        selected: String,
        enabled: Boolean,
        segmented: Boolean = false,
        note: AppText? = null,
    ) = SettingsMatch.Choice(entry.key, entry.title, summary, options.toImmutableList(), selected, enabled, segmented, note)
}

@Composable
internal fun rememberSearchHolders(
    sources: SettingsSources,
    flights: SingleFlight,
    signedOut: SignedOutSetting,
    mentions: MentionSetting,
    onError: (UiError?) -> Unit,
): SearchHolders {
    val holders =
        SearchHolders(
            rememberUnitsSetting(sources.units, flights, onError),
            rememberDefaultVisibilitySettings(sources.defaults, flights, onError),
            rememberPrivacyZoneSettings(sources.privacy, flights, onError),
            rememberSegmentMatchingSetting(sources.segmentPrefs, sources.leaderboardBrackets, flights, onError),
            rememberGroupActivitiesSetting(sources.groupPrefs, flights, onError),
            signedOut,
            mentions,
            rememberBlueskySearchToggle(sources.blueskySearch, flights),
        )
    // A setting that can't be read isn't found, and its page says why.
    rememberSettingsRead(holders.defaults::read, holders.segments::read, holders.groups::read)
    return holders
}

/**
 * The settings [query] finds, grouped by page in the list's order: each index entry whose shown [words] (two per entry, title then
 * keywords; a zone's name too) [SettingsIndex.matches], drawn with its current value by [holders].
 */
internal fun searchResults(
    query: String,
    words: List<String>,
    holders: SearchHolders,
    summaries: SettingsState,
): ImmutableList<SettingsResultGroup> {
    val found =
        SettingsIndex.entries.flatMapIndexed { index, entry ->
            // Sensors only where the phone reads them.
            if (entry.page == SettingsSearchPage.SENSORS && summaries.sensors == null) return@flatMapIndexed emptyList()
            val described = words.getOrNull(2 * index).orEmpty() + " " + words.getOrNull(2 * index + 1).orEmpty()
            holders
                .matchesOf(entry, summaries)
                .filter { match ->
                    // A zone is also found by its own name, which isn't translated.
                    val own = (match.title as? AppText.Written)?.text.orEmpty()
                    SettingsIndex.matches(query, "$described $own")
                }
                .map { entry.page to it }
        }
    return SettingsSearchPage.entries
        .mapNotNull { page ->
            val matches = found.filter { it.first == page }.map { it.second }
            if (matches.isEmpty()) null else SettingsResultGroup(page.title, matches.toImmutableList())
        }
        .toImmutableList()
}

/** The page a [SettingsMatch.Page]'s [key] opens. */
internal fun pageOf(key: String): SettingsPage? =
    when (key) {
        Keys.ACCOUNT,
        Keys.SIGN_OUT,
        Keys.EXPORT -> AccountScreen
        Keys.LEAVE -> LeaveScreen()
        Keys.DEFAULTS -> ActivityDefaultsScreen
        Keys.PRIVACY_ZONES -> PrivacyZonesScreen
        Keys.SEGMENTS -> SegmentsAndGroupsScreen
        Keys.CLUBS -> ClubsSettingsScreen
        Keys.AI_USE -> AiUseScreen
        Keys.TRAINING_ZONES,
        Keys.HEART_RATE_ZONES,
        Keys.POWER_ZONES,
        Keys.PACE_ZONES -> TrainingZonesScreen
        Keys.THRESHOLD_HISTORY -> ThresholdHistoryScreen
        Keys.GEAR -> GearListScreen
        Keys.SENSORS -> SensorsScreen
        Keys.BLOCKED -> BlockListScreen(BlockListKind.Blocked)
        Keys.MUTED -> BlockListScreen(BlockListKind.Muted)
        Keys.HELP -> HelpScreen
        else -> null
    }
