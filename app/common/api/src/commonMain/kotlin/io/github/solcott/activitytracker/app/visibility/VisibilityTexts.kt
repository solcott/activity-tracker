package io.github.solcott.activitytracker.app.visibility

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.ExplanationText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.isNoWiderThan
import io.github.solcott.activitytracker.lexicon.app.known

/**
 * What the visibility choices say that follows a rule (`VisibilityFields`), chosen here for the shared and the native UI
 * (dev/shared-display-text).
 */
@Suppress("TooManyFunctions") // One function per thing the visibility pickers say, shared by both UIs.
object VisibilityTexts {
    /** A detail category's name as its picker shows it: cadence alone when the fields hold no running form, else its usual name. */
    fun categoryName(fields: VisibilityFields, category: String): AppText =
        if (category == DetailCategory.CADENCE && !fields.runningForm) AppText.named("detail_category_cadence_only")
        else LabelText.detailCategory(category)

    /** The activity's audience as a form names it, or [choose] while none is chosen ([VisibilityFields.mustChoose]). */
    fun audience(fields: VisibilityFields): AppText = fields.chosen?.let(LabelText::visibility) ?: choose

    /** What a picker shows with nothing chosen. */
    val choose: AppText = AppText.named("visibility_choose")

    /** What a detail category covers, for the five whose name doesn't say it; null for the others. */
    fun categoryHelp(category: String): AppText? =
        when (category) {
            DetailCategory.START_TIME -> AppText.named("detail_category_startTime_help")
            DetailCategory.PHYSIOLOGY -> AppText.named("detail_category_physiology_help")
            DetailCategory.DIVE -> AppText.named("detail_category_dive_help")
            DetailCategory.GEAR -> AppText.named("detail_category_gear_help")
            DetailCategory.SETS -> AppText.named("detail_category_sets_help")
            else -> null
        }

    /**
     * Under a choice of [selected]: that anyone can follow the athlete, so Followers means anyone who chooses to, unless they approve
     * followers ([approvesFollowers]). Null for any other choice.
     */
    fun followersNote(selected: String?, approvesFollowers: Boolean): AppText? =
        if (selected == Visibility.FOLLOWERS && !approvesFollowers) AppText.named("visibility_followers_open_note") else null

    /** What [visibility] means as a line under its choice: who that is, following [approvesFollowers] for Followers. */
    fun line(visibility: String, approvesFollowers: Boolean): AppText =
        AppText.named(
            when (Visibility.known(visibility)) {
                Visibility.PUBLIC -> "visibility_public_line"
                Visibility.FOLLOWERS -> if (approvesFollowers) "visibility_followers_approved_line" else "visibility_followers_line"
                Visibility.MUTUALS -> "visibility_mutuals_line"
                else -> "visibility_self_line"
            },
        )

    /**
     * The audiences as a list of choices (`ChoiceOption`, DESIGN.md "Choices in a strip"): every one of [Visibility.all], each with who
     * that is, those wider than [cap] unavailable for [cappedReason]. Keys are `Visibility` values.
     */
    fun options(approvesFollowers: Boolean, cap: String? = null, cappedReason: AppText? = null): List<ChoiceOption> =
        Visibility.all.map { visibility ->
            val capped = cap != null && !Visibility.isNoWiderThan(visibility, Visibility.known(cap))
            ChoiceOption(visibility, LabelText.visibility(visibility), line(visibility, approvesFollowers), cappedReason.takeIf { capped })
        }

    /**
     * Under a choice of [selected], as an explanation: that anyone can follow the athlete, then, under More, how to choose who; null unless
     * [followersNote] would say it.
     */
    fun followersExplanation(selected: String?, approvesFollowers: Boolean): ExplanationText? =
        followersNote(selected, approvesFollowers)?.let {
            ExplanationText(AppText.named("visibility_followers_open_line"), AppText.named("visibility_followers_open_more"))
        }

    /**
     * [followersExplanation] said once for a form of [fields]: while Followers is chosen for the activity or any of its categories, so a
     * page that offers both says it once; null otherwise.
     */
    fun followersExplanation(fields: VisibilityFields): ExplanationText? =
        (listOf(fields.activity) + fields.categories.map { it.visibility }).firstNotNullOfOrNull {
            followersExplanation(it, fields.approvesFollowers)
        }

    /** The note under the activity's visibility: what the tiers mean while it can be chosen, else why it can't ([lockedNote]). */
    /**
     * The ink line under the choices when another app keeps a public copy of the workout ([VisibilityFields.keptPublicBy]), with More: what
     * stays public and where to change it. Null when there's no such copy. An app with no name to show is "Another app".
     */
    fun keptPublic(fields: VisibilityFields): ExplanationText? =
        fields.keptPublicBy?.let { name ->
            val app = name.takeIf { it.isNotBlank() }?.let(AppText::written) ?: AppText.named("visibility_kept_public_another_app")
            ExplanationText(AppText.named("visibility_kept_public", app), AppText.named("visibility_kept_public_more", app))
        }

    fun activityNote(fields: VisibilityFields): AppText =
        when {
            !fields.canChoose -> lockedNote(fields)
            fields.defaultsUnread -> AppText.named("activity_visibility_defaults_unread")
            else -> AppText.named("activity_visibility_help")
        }

    /** Why [fields] can't be chosen: a session to sign in again, or a PDS without spaces, where signing in again wouldn't help. */
    fun lockedNote(fields: VisibilityFields): AppText =
        AppText.named(if (fields.spacesUnsupported) "activity_visibility_unsupported" else "activity_visibility_sign_in_again")

    /** A non-public tier's short label (Followers, Mutuals, Only me), as badges and locks show it; null for public or an unknown tier. */
    fun badge(visibility: String): AppText? =
        when (Visibility.known(visibility)) {
            Visibility.FOLLOWERS -> AppText.named("activity_visibility_badge_followers")
            Visibility.MUTUALS -> AppText.named("activity_visibility_badge_mutuals")
            Visibility.SELF -> AppText.named("activity_visibility_badge_self")
            else -> null
        }

    /** What a screen reader says for [visibility]'s badge ("Visible to: Followers"); null where no badge shows. */
    fun badgeDescription(visibility: String): AppText? =
        badge(visibility)?.let { AppText.named("activity_visibility_badge_description", it) }

    /**
     * Who may see a detail, as an owner's own view marks every one: "Public", else [badge]'s label, Only me for an unknown tier, each
     * beside its [markIcon]. The profile's About card and edit profile's detail strips show it.
     */
    fun mark(visibility: String): AppText =
        if (isPublic(visibility)) {
            AppText.named("visibility_public")
        } else {
            badge(visibility) ?: AppText.named("activity_visibility_badge_self")
        }

    /**
     * Every [mark]'s label, so a UI can keep each mark as wide as the widest: their icons then line up in one column down a card and the
     * words start at the same edge.
     */
    val marks: List<AppText>
        get() = Visibility.all.map(::mark)

    /** Whether [visibility] is Public. */
    fun isPublic(visibility: String): Boolean = Visibility.known(visibility) == Visibility.PUBLIC

    /** The icon beside [mark]: one per tier, the lock for Only me and for an unknown tier, as [mark] reads it. */
    fun markIcon(visibility: String): AudienceIcon =
        when (Visibility.known(visibility)) {
            Visibility.PUBLIC -> AudienceIcon.Public
            Visibility.FOLLOWERS -> AudienceIcon.Followers
            Visibility.MUTUALS -> AudienceIcon.Mutuals
            else -> AudienceIcon.OnlyMe
        }

    /** What a screen reader says for [mark] ("Visible to: Public"). */
    fun markDescription(visibility: String): AppText = AppText.named("activity_visibility_badge_description", mark(visibility))

    /** A detail [category] stored at the narrower [visibility], as its lock reads ("Heart rate · Only me"); null for a public tier. */
    fun lock(category: String, visibility: String): AppText? =
        badge(visibility)?.let { AppText.dotted(LabelText.detailCategory(category), it) }

    /** What a screen reader says for [lock] ("Heart rate: visible to Only me"); null for a public tier. */
    fun lockDescription(category: String, visibility: String): AppText? =
        badge(visibility)?.let { AppText.named("detail_category_lock_description", LabelText.detailCategory(category), it) }
}
