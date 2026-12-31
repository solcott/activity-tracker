package io.github.solcott.activitytracker.app.settings

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.ExplanationText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.data.segments.GroupChoice
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy

/**
 * What Settings' list and its native pages say that follows a rule, chosen here for the shared and the native UI (dev/shared-display-text).
 * A row's summary is null until its page's setting has been read: it is left out, never guessed (ui/settings-layout).
 */
@Suppress("TooManyFunctions") // One function per thing Settings and its pages say, shared by both UIs.
object SettingsTexts {
    /** The note on a settings page whose last change is still waiting to upload (data/outbox): it shows here already. */
    val saveWaiting: AppText
        get() = AppText.named("settings_save_waiting")

    /** The account row's summary: that the session needs signing in again, else nothing. */
    fun accountSummary(state: SettingsState): AppText? = if (state.needsSignIn) AppText.named("settings_account_needs_sign_in") else null

    /** The Activity defaults row: who new activities are shown to, a `Visibility` value. */
    fun defaultVisibility(visibility: String?): AppText? = visibility?.let(LabelText::visibility)

    /** The Privacy zones row: how many zones the athlete keeps, and that route ends are hidden when they are. */
    fun privacyZones(count: Int?, hidesRouteEnds: Boolean): AppText? {
        if (count == null) return null
        val zones = if (count == 0) AppText.named("settings_privacy_zones_none") else AppText.count("settings_privacy_zones_count", count)
        return if (hidesRouteEnds) AppText.named("settings_privacy_zones_ends", zones) else zones
    }

    /** The Segments & groups row: whether segment matching is on. */
    fun segmentMatching(on: Boolean?): AppText? = on?.let { AppText.named(if (it) "settings_segments_on" else "settings_segments_off") }

    /** The line under Activity defaults' choices: that a change is saving, why they can't be chosen, or that each activity can differ. */
    fun defaultsNote(defaults: VisibilityFields, saving: Boolean): AppText =
        when {
            saving -> AppText.named("action_saving")
            !defaults.canChoose -> VisibilityTexts.lockedNote(defaults)
            else -> AppText.named("settings_defaults_help")
        }

    /** The line under the segment choices: to sign in again to use them, that one is saving, or what matching shares. */
    fun segmentsNote(state: SegmentsAndGroupsState): AppText =
        AppText.named(
            when {
                !state.canUseSegments -> "settings_segments_sign_in_again"
                state.savingSegments || state.savingLeaderboards || state.savingBracketBoards -> "action_saving"
                else -> "settings_segments_help"
            },
        )

    /** The line under the grouping choice: to sign in again to use it, that it is saving, or what grouping shares. */
    fun groupsNote(state: SegmentsAndGroupsState): AppText =
        AppText.named(
            when {
                !state.canUseGroups -> "settings_groups_sign_in_again"
                state.savingGroups -> "action_saving"
                else -> "settings_groups_help"
            },
        )

    /** The line under the units choice: what the chosen system measures in, or that the choice is being saved. */
    fun unitsNote(units: UnitSystem, saving: Boolean): AppText =
        AppText.named(
            when {
                saving -> "action_saving"
                units == UnitSystem.Metric -> "settings_units_metric_example"
                else -> "settings_units_imperial_example"
            },
        )

    /** Under Search settings when nothing matches [query]. */
    fun searchNone(query: String): AppText = AppText.named("settings_search_none", AppText.written(query))

    /** The units as two short choices (Metric, Imperial), each with what it measures in; keys are `UnitSystem` names. */
    val unitsOptions: List<ChoiceOption>
        get() =
            listOf(
                ChoiceOption(UnitSystem.Metric.name, AppText.named("units_metric"), AppText.named("settings_units_metric_example")),
                ChoiceOption(UnitSystem.Imperial.name, AppText.named("units_imperial"), AppText.named("settings_units_imperial_example")),
            )

    /** Who new activities are shown to, as Activity defaults' first strip lists it: every audience with who that is. */
    fun activityOptions(defaults: VisibilityFields): List<ChoiceOption> = VisibilityTexts.options(defaults.approvesFollowers)

    /** Who a detail category is shown to: every audience, those wider than new activities unavailable and why. */
    fun categoryOptions(defaults: VisibilityFields): List<ChoiceOption> =
        VisibilityTexts.options(
            defaults.approvesFollowers,
            cap = defaults.activity,
            cappedReason = AppText.named("settings_defaults_capped"),
        )

    /** Activity defaults' note under its strips: that each activity can differ, and under More what the tiers mean. */
    val defaultsExplanation: ExplanationText
        get() = ExplanationText(AppText.named("settings_defaults_help"), AppText.named("activity_visibility_help"))

    /**
     * What stands in for Activity defaults' explanation while it doesn't apply: that a change is saving, or why nothing can be chosen; null
     * while the explanation shows.
     */
    fun defaultsStatus(defaults: VisibilityFields, saving: Boolean): AppText? =
        when {
            saving -> AppText.named("action_saving")
            !defaults.canChoose -> VisibilityTexts.lockedNote(defaults)
            else -> null
        }

    /** What segment matching shares, as one line and the rest under More. */
    val matchingExplanation: ExplanationText
        get() = ExplanationText(AppText.named("settings_segments_matching_line"), AppText.named("settings_segments_matching_more"))

    /** What sharing Public activities with other apps does (feed/formy-mirror), as one line and the rest under More. */
    val sharingExplanation: ExplanationText
        get() = ExplanationText(AppText.named("settings_sharing_line"), AppText.named("settings_sharing_more"))

    /** The Other apps card's switch for following other apps' deletes. */
    val followDeletes: AppText
        get() = AppText.named("settings_follow_deletes")

    /** What following other apps' deletes does (feed/formy-adoption), as one line and the rest under More. */
    /** The signed-out switch's title (profile/signed-out-visibility). */
    val signedOut: AppText
        get() = AppText.named("settings_signed_out")

    /** The switch for searching Bluesky at sign-in on this device (auth/handle-typeahead). */
    val blueskySearch: AppText
        get() = AppText.named("settings_bluesky_search")

    val blueskySearchExplanation: ExplanationText
        get() = ExplanationText(AppText.named("settings_bluesky_search_line"))

    val signedOutExplanation: ExplanationText
        get() = ExplanationText(AppText.named("settings_signed_out_line"), AppText.named("settings_signed_out_more"))

    /** What stands in for the signed-out switch's line: that it is saving, or that Bluesky's own setting hides the athlete anyway. */
    fun signedOutStatus(state: SettingsState): AppText? = signedOutStatus(state.savingSignedOut, state.bskyHidesSignedOut)

    fun signedOutStatus(saving: Boolean, bskyHides: Boolean): AppText? =
        when {
            saving -> AppText.named("action_saving")
            bskyHides -> AppText.named("settings_signed_out_bsky")
            else -> null
        }

    /** What a mention does and what one that isn't admitted is, then, on a line of its own, that clubs don't ask (graph/mention-policy). */
    val mentionsExplanation: ExplanationText
        get() =
            ExplanationText(
                AppText.named("text_line_pair", AppText.named("settings_mentions_line"), AppText.named("settings_mentions_clubs_line")),
            )

    /**
     * Who can mention the athlete, each with who that is; keys are `MentionPolicy` values. While they don't approve followers
     * ([approvesFollowers]), Followers says that anyone can become one.
     */
    fun mentionOptions(approvesFollowers: Boolean): List<ChoiceOption> =
        MentionPolicy.all.map { policy ->
            val line =
                when (policy) {
                    MentionPolicy.PUBLIC -> "settings_mentions_public_line"
                    MentionPolicy.FOLLOWERS ->
                        if (approvesFollowers) "visibility_followers_line" else "settings_mentions_followers_open_line"
                    else -> "visibility_mutuals_line"
                }
            ChoiceOption(policy, mentionPolicy(policy), AppText.named(line))
        }

    /** What a mention policy is called: the audience it admits. */
    fun mentionPolicy(policy: String): AppText = LabelText.visibility(policy)

    val followDeletesExplanation: ExplanationText
        get() = ExplanationText(AppText.named("settings_follow_deletes_line"), AppText.named("settings_follow_deletes_more"))

    /**
     * What stands in for its explanation while it saves; else null. A session that must sign in again is told once, by the share switch
     * above it, and this one is only held off.
     */
    fun followDeletesStatus(state: ActivityDefaultsState): AppText? = AppText.named("action_saving").takeIf { state.savingFollowDeletes }

    /** The Other apps card's row opening Bring in all (feed/formy-adoption): its title and the line under it. */
    val bringInAll: AppText
        get() = AppText.named("settings_bring_in_all")

    val bringInAllLine: AppText
        get() = AppText.named("settings_bring_in_all_line")

    /** What stands in for sharing's explanation while it applies: to sign in again, or that it is saving; else null. */
    fun sharingStatus(state: ActivityDefaultsState): AppText? =
        when {
            !state.canUseSharing -> AppText.named("settings_sharing_sign_in_again")
            state.savingSharing -> AppText.named("action_saving")
            else -> null
        }

    /** What showing on segment leaderboards means, in a line. */
    val leaderboardsExplanation: ExplanationText
        get() = ExplanationText(AppText.named("settings_segments_leaderboards_line"))

    /** What the age, weight and gender boards share, as one line and the rest under More. */
    val bracketsExplanation: ExplanationText
        get() = ExplanationText(AppText.named("settings_segments_brackets_line"), AppText.named("settings_segments_brackets_more"))

    /** What grouping does and shares, as one line and the rest under More. */
    val groupsExplanation: ExplanationText
        get() = ExplanationText(AppText.named("settings_groups_line"), AppText.named("settings_groups_more"))

    /** What stands in for the segment switches' explanations while it applies: to sign in again, or that one is saving; else null. */
    fun segmentsStatus(state: SegmentsAndGroupsState): AppText? =
        when {
            !state.canUseSegments -> AppText.named("settings_segments_sign_in_again")
            state.savingSegments || state.savingLeaderboards || state.savingBracketBoards -> AppText.named("action_saving")
            else -> null
        }

    /** What stands in for grouping's explanation while it applies: to sign in again, or that it is saving; else null. */
    fun groupsStatus(state: SegmentsAndGroupsState): AppText? =
        when {
            !state.canUseGroups -> AppText.named("settings_groups_sign_in_again")
            state.savingGroups -> AppText.named("action_saving")
            else -> null
        }

    /** The grouping choices with what each means; keys are `GroupChoice` names. */
    fun groupOptions(state: SegmentsAndGroupsState): List<ChoiceOption> =
        state.groupOptions.map { ChoiceOption(it.choice.name, it.label, it.line) }

    /** The choice picked in [groupOptions] by its [key]. */
    fun groupChoice(key: String): GroupChoice = GroupChoice.valueOf(key)

    /** A radius or hidden distance choice list in [units]: each of [choices] (meters, 0 reading as Off); keys are the meters. */
    fun distanceOptions(choices: List<Int>, units: UnitSystem): List<ChoiceOption> = choices.map {
        ChoiceOption(it.toString(), PrivacyZonesTexts.distance(it, units))
    }
}
