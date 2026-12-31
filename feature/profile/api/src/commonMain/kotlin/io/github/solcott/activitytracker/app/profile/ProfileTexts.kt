package io.github.solcott.activitytracker.app.profile

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.moderation.BlockTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.InboxCountTexts
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.OrganizationTexts
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.app.text.VouchTexts
import io.github.solcott.activitytracker.app.visibility.AudienceIcon
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.data.profile.CalendarDate
import io.github.solcott.activitytracker.data.profile.DetailGroup
import io.github.solcott.activitytracker.data.profile.DetailsVisibility
import io.github.solcott.activitytracker.data.units.HeightConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.ProfileDetails
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import io.github.solcott.activitytracker.lexicon.app.TrainingDetails
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.app.VouchedCount
import kotlin.math.roundToLong
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime

/** Which row of actions a loaded profile shows under its header ([ProfileState.actions]). */
enum class ProfileActions {
    /** The athlete's own profile: edit, starred segments, invites and follow requests ([ProfileTexts.ownEntries]). */
    Own,

    /** The viewer's only block of the athlete is on Bluesky: a note that only Bluesky can remove it, and nothing to tap. */
    BlockedOnBluesky,

    /** The viewer blocks the athlete: Unblock, the one thing to do. */
    Unblock,

    /** Follow, Following or Requested ([ProfileState.followLabel]). */
    Follow,
}

/** What the follow button says ([ProfileState.followLabel]). */
enum class FollowLabel {
    Follow,
    Following,

    /** The follow waits for the athlete's approval; a tap cancels it. */
    Requested,
}

/** What a row of the profile's About card is about, which picks its icon in each UI. */
enum class ProfileFactKind {
    Location,
    Age,
    Gender,
    Height,
    Weight,
    Training,
    MemberSince,
}

/**
 * One row of the About card: its [label] leading and [value] trailing. [audience] ("Public", "Followers", "Mutuals", "Only me") shows only
 * on the athlete's own profile, marking who may see each detail (anyone not admitted never receives it), with [audienceDescription] for a
 * screen reader; both are null on anyone else's profile.
 */
@Immutable
data class ProfileFact(
    val kind: ProfileFactKind,
    val label: AppText,
    val value: AppText,
    val audience: AppText? = null,
    val audienceDescription: AppText? = null,
    /** The icon beside [audience], one per tier ([VisibilityTexts.markIcon]); Only me's lock where no mark shows. */
    val audienceIcon: AudienceIcon = AudienceIcon.OnlyMe,
)

/** A count under the header: the [figure], set larger than its [label], and the list a tap opens ([event]; null when it opens none). */
@Immutable data class ProfileCount(val figure: AppText, val label: AppText, val event: ProfileEvent?)

/** A sport the athlete lists, as its icon ([type]) and name. */
@Immutable data class ProfileSport(val type: ActivityType, val label: AppText)

/** One of the athlete's own entries under their header: what it says and the event a tap sends. */
@Immutable data class ProfileEntry(val label: AppText, val event: ProfileEvent)

/** What the profile says, chosen here for the shared and the native UI (dev/shared-display-text). */
@Suppress("TooManyFunctions") // One function per thing the page says, as the shared and the native page ask them.
object ProfileTexts {
    /** The page's title: the athlete's shown name, or "Profile" until it loads. */
    fun title(profile: ProfileView?): AppText = profile?.let { LabelText.name(it) } ?: AppText.named("profile_title")

    /** The athlete as a sentence names them (the block confirmation): their display name, or their handle with its `@`. */
    fun name(profile: ProfileView): AppText = LabelText.shownName(profile)

    /** The handle under [profile]'s name; null with no display name, when the name is the handle, and for one that doesn't resolve. */
    fun handleLine(profile: ProfileView): AppText? = profile.displayName?.let { LabelText.handleLine(profile.handle.value) }

    /** "12 activities", a missing count as none. */
    fun activities(count: Long?): AppText = countText("profile_activities_count", count)

    /** "3 followers", a missing count as none. */
    fun followers(count: Long?): AppText = countText("profile_followers_count", count)

    /**
     * The About card's rows, in order: location, age, gender, height, weight, training thresholds and when they joined, each only when the
     * viewer received it. [ownVisibility], given only on the athlete's own profile, marks each non-public detail with who may see it.
     */
    fun aboutRows(
        profile: ProfileView,
        ownVisibility: DetailsVisibility?,
        now: Instant,
        units: UnitSystem,
        countryName: String?,
    ): List<ProfileFact> {
        val details = profile.details ?: ProfileDetails()
        fun fact(kind: ProfileFactKind, group: DetailGroup?, value: AppText): ProfileFact =
            markedFact(kind, value, ownVisibility?.let { audienceOf(group, it) })
        return listOfNotNull(
            location(details, countryName)?.let { fact(ProfileFactKind.Location, DetailGroup.Location, it) },
            details.birthDate
                ?.let { CalendarDate.age(it, now) }
                ?.let { fact(ProfileFactKind.Age, DetailGroup.BirthDate, AppText.whole(it)) },
            details.gender?.let { fact(ProfileFactKind.Gender, DetailGroup.Gender, LabelText.gender(it)) },
            details.height?.let { fact(ProfileFactKind.Height, DetailGroup.Body, height(it, units)) },
            details.weight?.let { fact(ProfileFactKind.Weight, DetailGroup.Body, StatText.weight(it, units)) },
            details.training?.let(::training)?.let { fact(ProfileFactKind.Training, DetailGroup.Training, it) },
            profile.createdAt?.let { fact(ProfileFactKind.MemberSince, null, memberSince(it)) },
        )
    }

    /**
     * Whether [details] give the About card a row beyond when the athlete joined, as [aboutRows] lays them out: training counts only with a
     * default threshold set, since a sport's override or the history shows no row.
     */
    fun hasAboutDetails(details: ProfileDetails?): Boolean =
        details != null &&
            (details.location.let { it != null && (it.locality != null || it.region != null || it.country != null) } ||
                details.birthDate != null ||
                details.gender != null ||
                details.height != null ||
                details.weight != null ||
                details.training?.let(::training) != null)

    /**
     * Who may see [group] on the athlete's own profile: its tier, Only me when none is chosen (as edit profile shows it), and Public for
     * when they joined (null [group]), which is the public record's.
     */
    private fun audienceOf(group: DetailGroup?, visibility: DetailsVisibility): String =
        if (group == null) Visibility.PUBLIC else group.visibility(visibility) ?: Visibility.SELF

    /** A row marked with [audience], or unmarked for null (anyone else's profile). */
    private fun markedFact(kind: ProfileFactKind, value: AppText, audience: String?): ProfileFact =
        ProfileFact(
            kind,
            factLabel(kind),
            value,
            audience?.let(VisibilityTexts::mark),
            audience?.let(VisibilityTexts::markDescription),
            audience?.let(VisibilityTexts::markIcon) ?: AudienceIcon.OnlyMe,
        )

    /** A row's label: "Location", "Age", "Training"… */
    fun factLabel(kind: ProfileFactKind): AppText =
        AppText.named(
            when (kind) {
                ProfileFactKind.Location -> "profile_fact_location"
                ProfileFactKind.Age -> "profile_fact_age"
                ProfileFactKind.Gender -> "profile_fact_gender"
                ProfileFactKind.Height -> "profile_fact_height"
                ProfileFactKind.Weight -> "profile_fact_weight"
                ProfileFactKind.Training -> "profile_fact_training"
                ProfileFactKind.MemberSince -> "profile_fact_member_since"
            },
        )

    /**
     * The training row: the default thresholds that are set, one a line ("FTP 250 W", "Max 188 bpm", "LTHR 172 bpm", "Resting 48 bpm");
     * null when none is. Never a sport's override or the history, which stay on the Training zones page.
     */
    fun training(training: TrainingDetails): AppText? {
        val parts =
            listOfNotNull(
                training.functionalThresholdPower?.let { AppText.named("profile_training_ftp", AppText.whole(it)) },
                training.maxHeartRate?.let { AppText.named("profile_training_max_hr", AppText.whole(it)) },
                training.thresholdHeartRate?.let { AppText.named("profile_training_threshold_hr", AppText.whole(it)) },
                training.restingHeartRate?.let { AppText.named("profile_training_resting_hr", AppText.whole(it)) },
            )
        // One a line, so a figure never wraps away from its unit.
        return parts.reduceOrNull { line, next -> AppText.named("profile_fact_lines", line, next) }
    }

    /** When the athlete joined, by month: "Mar 2025", in UTC so every viewer reads the same month. */
    fun memberSince(createdAt: Instant): AppText {
        val date = createdAt.toLocalDateTime(TimeZone.UTC).date
        return DateText.monthYear(date.year, date.month.number)
    }

    /** The sports the athlete lists, in their order, each with its icon. */
    fun sports(profile: ProfileView): List<ProfileSport> =
        profile.sports.orEmpty().map { ProfileSport(ActivityType(it), LabelText.sport(it)) }

    /** The counts under the header: activities, then followers and following, which open their lists. */
    fun counts(profile: ProfileView, activities: Boolean = true): List<ProfileCount> =
        listOfNotNull(
            ProfileCount(
                    AppText.whole(profile.activitiesCount ?: 0L),
                    countLabel("profile_count_activities", profile.activitiesCount),
                    null,
                )
                .takeIf { activities },
            ProfileCount(
                AppText.whole(profile.followersCount ?: 0L),
                countLabel("profile_count_followers", profile.followersCount),
                ProfileEvent.OpenFollowers,
            ),
            ProfileCount(AppText.whole(profile.followsCount ?: 0L), AppText.named("profile_count_following"), ProfileEvent.OpenFollowing),
        )

    /** The About card's heading. */
    val about: AppText
        get() = AppText.named("profile_about")

    /** Under the About card on the athlete's own profile, when a row is marked: who sees the marked and the other rows. */
    val aboutOwnNote: AppText
        get() = AppText.named("profile_about_own_note")

    /** The owner's row where their sports would be ([ProfileState.offersAddSports]). */
    val addSports: AppText
        get() = AppText.named("profile_add_sports")

    /** The owner's row in an About card with no details yet ([ProfileState.offersAddDetails]). */
    val addDetails: AppText
        get() = AppText.named("profile_add_details")

    /** The badge saying the athlete follows the viewer. */
    val followsYou: AppText
        get() = AppText.named("profile_follows_you")

    /** The badge saying the athlete approves who follows them. */
    val approvesFollowers: AppText
        get() = AppText.named("profile_approves_followers")

    /** "5 following", a missing count as none. */
    fun following(count: Long?): AppText = AppText.named("profile_following_count", AppText.whole(count ?: 0L))

    /**
     * The location line: city, region and country, as far as the athlete gave them, joined by commas; null when there's none. The country
     * is named by each platform in the device's language ([countryName], for the details' country code), as the country choice names it.
     */
    fun location(details: ProfileDetails, countryName: String?): AppText? =
        details.location
            ?.let { listOfNotNull(it.locality, it.region, if (it.country != null) countryName else null) }
            ?.joinToString(", ")
            ?.takeIf { it.isNotEmpty() }
            ?.let(AppText::written)

    /** A height ([mm]) in whole centimeters, or in feet and inches like `5′ 11″`. */
    fun height(mm: Long, units: UnitSystem): AppText =
        when (units) {
            UnitSystem.Metric -> AppText.named("unit_height_cm", AppText.written("${HeightConversions.toCentimeters(mm).roundToLong()}"))
            UnitSystem.Imperial -> {
                val feetInches = HeightConversions.toFeetInches(mm)
                AppText.named("unit_height_ft_in", AppText.written("${feetInches.feet}"), AppText.written("${feetInches.inches}"))
            }
        }

    /** The follow button's words. */
    fun follow(label: FollowLabel): AppText =
        AppText.named(
            when (label) {
                FollowLabel.Follow -> "profile_follow"
                FollowLabel.Following -> "profile_following"
                FollowLabel.Requested -> "profile_requested"
            },
        )

    /**
     * The athlete's own entries, in order: Edit profile, Starred segments, and Inbox (graph/people-inbox) with what waits and what's new
     * together ("Inbox (3)", "Inbox (100+)" when there's more than was counted), shown while [ProfileState.showsInbox], and with no number
     * while there's nothing. None on anyone else's.
     */
    fun ownEntries(state: ProfileState): List<ProfileEntry> {
        if (!state.isSelf) return emptyList()
        val inbox = InboxCountTexts.text(state.inbox)?.let { AppText.named("profile_inbox_count", it) } ?: AppText.named("profile_inbox")
        return listOfNotNull(
            ProfileEntry(AppText.named("profile_edit"), ProfileEvent.EditProfile),
            // An organization edits its kind, about, contact and club in Settings; it has no starred segments to list.
            ProfileEntry(AppText.named("profile_edit_organization"), ProfileEvent.OpenOrganizationSettings).takeIf { state.isOrganization },
            ProfileEntry(AppText.named("starred_segments_title"), ProfileEvent.OpenStarredSegments).takeUnless { state.isOrganization },
            ProfileEntry(inbox, ProfileEvent.OpenInbox).takeIf { state.showsInbox },
        )
    }

    /** The menu's Mute, or Unmute while the viewer mutes the athlete. */
    fun mute(muting: Boolean): AppText = AppText.named(if (muting) "action_unmute" else "action_mute")

    /** The menu's Block, or Unblock while the viewer blocks the athlete. */
    fun block(blocking: Boolean): AppText = AppText.named(if (blocking) "action_unblock" else "action_block")

    /** The block confirmation's title, naming the athlete. */
    fun blockConfirmTitle(name: AppText): AppText = BlockTexts.confirmTitle(name)

    /** What the block confirmation says: they won't be told, and Public activities stay visible outside the app. */
    val blockConfirmMessage: AppText
        get() = BlockTexts.confirmMessage

    /** The note where only Bluesky can remove the viewer's block. */
    val blockedOnBluesky: AppText
        get() = AppText.named("blocked_on_bluesky")

    /** The Bring in all banner over the athlete's own activities: how many loaded ones other apps shared (feed/formy-adoption). */
    fun bringInAll(count: Int): AppText = AppText.Plural("shared_bring_in_all_banner", count, persistentListOf(AppText.whole(count)))

    /** The banner's one action, opening the batch import of every shared workout not in the app yet. */
    val bringInAllAction: AppText
        get() = AppText.named("shared_bring_in_all_action")

    /** What the activities say when the athlete has none the viewer may see. */
    val activitiesEmpty: AppText
        get() = AppText.named("profile_activities_none")

    /** The bar menu's spoken name on someone else's profile. */
    val more: AppText
        get() = AppText.named("profile_more")

    /** The bar's Find athletes on the athlete's own profile, as the page it opens is called. */
    val findAthletes: AppText
        get() = AppText.named("search_title")

    /** The bar's Settings on the athlete's own profile. */
    val settings: AppText
        get() = AppText.named("profile_settings")

    /** A list's name in the Activities and Posts choice (feed/posts). */
    fun tab(tab: ProfileTab, vouched: VouchedCount? = null): AppText =
        when (tab) {
            ProfileTab.Activities -> AppText.named("profile_tab_activities")
            ProfileTab.Posts -> AppText.named("profile_tab_posts")
            ProfileTab.Updates -> OrganizationTexts.updatesTab
            ProfileTab.Members -> VouchTexts.tab(vouched ?: VouchedCount(count = 0, relation = VouchRelation.MEMBER))
            ProfileTab.Races -> AppText.named("profile_tab_races")
        }

    /**
     * The tabs a page offers by the account's [organizationKind] (null for an athlete): an athlete's Activities and Posts; an
     * organization's Updates, then, while its counted vouches cover any ([vouched], clubs/delegated-verification), its members named by
     * their relation ("Teams · 48"), then Posts; a race organizer's Races, then its members as an organization's, then Posts
     * (clubs/organization-accounts); a brand's Posts alone, which its page lays out with no tab row.
     */
    fun tabs(organizationKind: String?, vouched: VouchedCount? = null): ImmutableList<ProfileTabOption> =
        when (organizationKind) {
                null -> listOf(ProfileTab.Activities, ProfileTab.Posts)
                OrganizationKind.BRAND -> listOf(ProfileTab.Posts)
                OrganizationKind.RACE_ORGANIZER ->
                    listOfNotNull(ProfileTab.Races, ProfileTab.Members.takeIf { (vouched?.count ?: 0) > 0 }, ProfileTab.Posts)
                else -> listOfNotNull(ProfileTab.Updates, ProfileTab.Members.takeIf { (vouched?.count ?: 0) > 0 }, ProfileTab.Posts)
            }
            .map { ProfileTabOption(it, tab(it, vouched)) }
            .toImmutableList()

    /**
     * The tabs a profile shared with someone who isn't signed in offers (profile/signed-out-profile): only Activities and Posts of [tabs],
     * since the rest need an account.
     */
    fun signedOutTabs(tabs: ImmutableList<ProfileTabOption>): ImmutableList<ProfileTabOption> =
        tabs.filter { it.tab == ProfileTab.Activities || it.tab == ProfileTab.Posts }.toImmutableList()

    /** What Posts says when the athlete has none the viewer may see. */
    val postsEmpty: AppText
        get() = AppText.named("profile_posts_empty")

    private fun countText(name: String, count: Long?): AppText = AppText.count(name, count ?: 0L)

    private fun countLabel(name: String, count: Long?): AppText = AppText.plural(name, count ?: 0L)
}
