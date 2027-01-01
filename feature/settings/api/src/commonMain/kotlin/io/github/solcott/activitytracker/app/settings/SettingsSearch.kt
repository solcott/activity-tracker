package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.ExplanationText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.data.text.searchKey
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The pages of Settings a search groups its matches under, in the list's order (ui/settings-search); General is the list's own units. */
enum class SettingsSearchPage(val title: AppText) {
    ACCOUNT(AppText.named("settings_section_account")),
    GENERAL(AppText.named("settings_section_general")),
    ACTIVITY_DEFAULTS(AppText.named("settings_activity_defaults")),
    PRIVACY_ZONES(AppText.named("settings_privacy_zones")),
    PRIVACY(AppText.named("settings_section_privacy")),
    SEGMENTS_AND_GROUPS(AppText.named("settings_segments_and_groups")),
    CLUBS(AppText.named("settings_clubs")),
    AI_USE(AppText.named("settings_ai_use")),
    TRAINING_ZONES(AppText.named("settings_zones")),
    GEAR(AppText.named("settings_gear")),
    SENSORS(AppText.named("sensors_title")),
    BLOCKED(AppText.named("settings_blocked_accounts")),
    MUTED(AppText.named("settings_muted_accounts")),
    HELP(AppText.named("settings_help")),
}

/** How a setting is drawn, in its page and in search results alike. */
enum class SettingKind {
    /** A row opening a page. */
    PAGE,

    /** A switch. */
    TOGGLE,

    /** A strip opening to a list of choices, or two short ones in a segmented control. */
    CHOICE,

    /** A row showing a value that is changed elsewhere. */
    VALUE,
}

/**
 * One searchable setting of the [SettingsIndex]: the [page] it is on, its [title] and the [keywords] it is also found by, both in the shown
 * words, its [kind], and the [key] the presenter reads and changes it by. A key ending in `*` stands for one setting per item the athlete
 * has (a privacy zone's radius), its title the item's.
 */
@Immutable
data class SettingsIndexEntry(
    val key: String,
    val page: SettingsSearchPage,
    val kind: SettingKind,
    val title: AppText,
    val keywords: AppText? = null,
)

/**
 * Every setting in Settings and its pages that search finds (ui/settings-search), in the list's order. Each UI resolves [searchTexts] to
 * its shown words and hands them to the presenter, which matches what is typed against them ([matches]), so both UIs find the same settings
 * in the language shown.
 */
@Immutable
object SettingsIndex {
    /** A key of the index. */
    object Keys {
        const val ACCOUNT = "account"
        const val SIGN_OUT = "account.signOut"
        const val EXPORT = "account.export"
        const val LEAVE = "account.leave"
        const val UNITS = "units"
        const val DEFAULTS = "defaults"
        const val DEFAULTS_ACTIVITY = "defaults.activity"
        const val DEFAULTS_CATEGORY = "defaults.category."
        const val PRIVACY_ZONES = "privacyZones"
        const val ZONE_RADIUS = "privacyZones.zone.*"
        const val HIDE_ENDS = "privacyZones.hideEnds"
        const val SIGNED_OUT = "privacy.signedOut"
        const val MENTIONS = "privacy.mentions"
        const val BLUESKY_SEARCH = "privacy.blueskySearch"
        const val SEGMENTS = "segments"
        const val MATCHING = "segments.matching"
        const val LEADERBOARDS = "segments.leaderboards"
        const val BRACKETS = "segments.brackets"
        const val GROUPS = "segments.groups"
        const val CLUBS = "clubs"
        const val AI_USE = "aiUse"
        const val TRAINING_ZONES = "trainingZones"
        const val HEART_RATE_ZONES = "trainingZones.heartRate"
        const val POWER_ZONES = "trainingZones.power"
        const val PACE_ZONES = "trainingZones.pace"
        const val THRESHOLD_HISTORY = "trainingZones.history"
        const val GEAR = "gear"
        const val SENSORS = "sensors"
        const val BLOCKED = "blocked"
        const val MUTED = "muted"
        const val HELP = "help"

        /** The key of [category]'s default (a `DetailCategory` token). */
        fun category(category: String): String = DEFAULTS_CATEGORY + category

        /** The key of the radius of the privacy zone at [index]. */
        fun zone(index: Int): String = ZONE_RADIUS.removeSuffix("*") + index
    }

    val entries: ImmutableList<SettingsIndexEntry> = buildList {
        fun add(key: String, page: SettingsSearchPage, kind: SettingKind, title: String, keywords: String? = null) =
            add(SettingsIndexEntry(key, page, kind, AppText.named(title), keywords?.let { AppText.named(it) }))
        val account = SettingsSearchPage.ACCOUNT
        add(Keys.ACCOUNT, account, SettingKind.PAGE, "account_title", "settings_search_account_keywords")
        add(Keys.EXPORT, account, SettingKind.PAGE, "export_data", "settings_search_export_keywords")
        add(Keys.SIGN_OUT, account, SettingKind.PAGE, "profile_sign_out", "settings_search_sign_out_keywords")
        add(Keys.LEAVE, account, SettingKind.PAGE, "leave_title", "settings_search_leave_keywords")
        add(Keys.UNITS, SettingsSearchPage.GENERAL, SettingKind.CHOICE, "settings_units_heading", "settings_search_units_keywords")
        val defaults = SettingsSearchPage.ACTIVITY_DEFAULTS
        add(Keys.DEFAULTS, defaults, SettingKind.PAGE, "settings_activity_defaults", "settings_search_defaults_keywords")
        add(Keys.DEFAULTS_ACTIVITY, defaults, SettingKind.CHOICE, "settings_defaults_activity")
        for (category in DetailCategory.all) {
            add(
                SettingsIndexEntry(
                    Keys.category(category),
                    defaults,
                    SettingKind.CHOICE,
                    LabelText.detailCategory(category),
                    VisibilityTexts.categoryHelp(category),
                ),
            )
        }
        val zones = SettingsSearchPage.PRIVACY_ZONES
        add(Keys.PRIVACY_ZONES, zones, SettingKind.PAGE, "settings_privacy_zones", "settings_search_privacy_zones_keywords")
        add(Keys.ZONE_RADIUS, zones, SettingKind.CHOICE, "privacy_zones_radius", "settings_search_zone_keywords")
        add(Keys.HIDE_ENDS, zones, SettingKind.CHOICE, "privacy_zones_hide_ends", "privacy_zones_hide_ends_help")
        add(Keys.SIGNED_OUT, SettingsSearchPage.PRIVACY, SettingKind.TOGGLE, "settings_signed_out", "settings_search_signed_out_keywords")
        add(Keys.MENTIONS, SettingsSearchPage.PRIVACY, SettingKind.CHOICE, "settings_mentions", "settings_search_mentions_keywords")
        add(
            Keys.BLUESKY_SEARCH,
            SettingsSearchPage.PRIVACY,
            SettingKind.TOGGLE,
            "settings_bluesky_search",
            "settings_search_bluesky_search_keywords",
        )
        val segments = SettingsSearchPage.SEGMENTS_AND_GROUPS
        add(Keys.SEGMENTS, segments, SettingKind.PAGE, "settings_segments_and_groups", "settings_search_segments_keywords")
        add(Keys.MATCHING, segments, SettingKind.TOGGLE, "settings_segments_matching", "settings_segments_matching_line")
        add(Keys.LEADERBOARDS, segments, SettingKind.TOGGLE, "settings_segments_leaderboards")
        add(Keys.BRACKETS, segments, SettingKind.TOGGLE, "settings_segments_brackets", "settings_segments_brackets_line")
        add(Keys.GROUPS, segments, SettingKind.CHOICE, "settings_groups_heading", "settings_groups_line")
        add(Keys.CLUBS, SettingsSearchPage.CLUBS, SettingKind.PAGE, "settings_clubs", "settings_search_clubs_keywords")
        add(Keys.AI_USE, SettingsSearchPage.AI_USE, SettingKind.PAGE, "settings_ai_use", "settings_search_ai_use_keywords")
        val training = SettingsSearchPage.TRAINING_ZONES
        add(Keys.TRAINING_ZONES, training, SettingKind.PAGE, "settings_zones", "settings_search_training_keywords")
        add(Keys.HEART_RATE_ZONES, training, SettingKind.PAGE, "zones_heart_rate_heading", "settings_search_heart_keywords")
        add(Keys.POWER_ZONES, training, SettingKind.PAGE, "zones_power_heading", "settings_search_power_keywords")
        add(Keys.PACE_ZONES, training, SettingKind.PAGE, "zones_speed_heading", "settings_search_pace_keywords")
        add(Keys.THRESHOLD_HISTORY, training, SettingKind.PAGE, "zones_history", "settings_search_history_keywords")
        add(Keys.GEAR, SettingsSearchPage.GEAR, SettingKind.PAGE, "settings_gear", "settings_search_gear_keywords")
        add(Keys.SENSORS, SettingsSearchPage.SENSORS, SettingKind.PAGE, "sensors_title", "settings_search_sensors_keywords")
        add(Keys.BLOCKED, SettingsSearchPage.BLOCKED, SettingKind.PAGE, "settings_blocked_accounts", "settings_search_blocked_keywords")
        add(Keys.MUTED, SettingsSearchPage.MUTED, SettingKind.PAGE, "settings_muted_accounts", "settings_search_muted_keywords")
        add(Keys.HELP, SettingsSearchPage.HELP, SettingKind.PAGE, "settings_help", "settings_search_help_keywords")
    }
        .toImmutableList()

    /**
     * What each UI resolves to its shown words, two per entry of [entries] in order: its title, then its keywords (empty text where it has
     * none). The UI sends them back resolved in `SettingsEvent.SearchWords`.
     */
    fun searchTexts(): List<AppText> = entries.flatMap { listOf(it.title, it.keywords ?: AppText.written("")) }

    /**
     * Whether [query] finds a setting described by [words]: every word typed starts a word of them, ignoring case and accents. An empty
     * query finds nothing, since an empty field shows the list.
     */
    fun matches(query: String, words: String): Boolean {
        val typed = wordsOf(query)
        if (typed.isEmpty()) return false
        val shown = wordsOf(words)
        return typed.all { word -> shown.any { it.startsWith(word) } }
    }

    private fun wordsOf(text: String): List<String> = searchKey(text).splitWords { !it.isLetterOrDigit() }

    private inline fun String.splitWords(isBreak: (Char) -> Boolean): List<String> {
        val words = mutableListOf<String>()
        val word = StringBuilder()
        for (c in this) {
            if (isBreak(c)) {
                if (word.isNotEmpty()) words += word.toString()
                word.clear()
            } else {
                word.append(c)
            }
        }
        if (word.isNotEmpty()) words += word.toString()
        return words
    }
}

/** The matches of a search under one page's name ([title]), in the list's order (ui/settings-search). */
@Immutable data class SettingsResultGroup(val title: AppText, val matches: ImmutableList<SettingsMatch>)

/**
 * A setting a search found, drawn as the setting itself (DESIGN.md "Settings search") and changed in place: a page's row, a switch or a
 * choice, each by its [key] in the [SettingsIndex].
 */
@Immutable
sealed interface SettingsMatch {
    val key: String
    val title: AppText

    /** A row opening the page it names, with what it holds in brief; `SettingsEvent.OpenMatch` opens it. */
    @Immutable data class Page(override val key: String, override val title: AppText, val summary: AppText?) : SettingsMatch

    /**
     * A switch, [checked] as saved, changed with `SettingsEvent.Toggle` while [enabled], with its [explanation] and a [note] (saving, sign
     * in again) in place of the explanation's line while one applies.
     */
    @Immutable
    data class Toggle(
        override val key: String,
        override val title: AppText,
        val checked: Boolean,
        val enabled: Boolean,
        val explanation: ExplanationText?,
        val note: AppText? = null,
    ) : SettingsMatch

    /**
     * A choice strip summarising [selected] as [summary], opening to [options] (two short ones draw as a segmented control, [segmented]),
     * changed with `SettingsEvent.Choose` while [enabled], with an [explanation] under them, or a [note] (saving, sign in again) in its
     * place while one applies.
     */
    @Immutable
    data class Choice(
        override val key: String,
        override val title: AppText,
        val summary: AppText,
        val options: ImmutableList<ChoiceOption>,
        val selected: String,
        val enabled: Boolean,
        val segmented: Boolean = false,
        val note: AppText? = null,
        val explanation: ExplanationText? = null,
    ) : SettingsMatch
}
