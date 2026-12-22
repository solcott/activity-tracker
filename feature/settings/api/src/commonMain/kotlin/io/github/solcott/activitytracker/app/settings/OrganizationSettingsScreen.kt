package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.ChangeTexts
import io.github.solcott.activitytracker.app.DiscardsChanges
import io.github.solcott.activitytracker.app.SavesChanges
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.BrandNotice
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.OrganizationTexts
import io.github.solcott.activitytracker.app.text.VerificationTexts
import io.github.solcott.activitytracker.app.text.VouchTexts
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationRecord
import io.github.solcott.activitytracker.lexicon.app.VouchScope
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.hasLoaded
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Settings → Organization (clubs/organization-accounts): whether this account is an organization, its kind, about and contact, and the club
 * whose staff post its trail updates. Saving, from the save bar naming what changed (DESIGN.md "Save bar"), writes the public
 * `actor.organization` record through the outbox; Stop being an organization deletes it. Back asks before dropping changes.
 */
@CircuitSerializable(SessionScope::class) data object OrganizationSettingsScreen : SettingsPage

/** A club the athlete owns or administers, which the organization may name as the club that posts its trail updates. */
@Immutable data class OrganizationClubChoice(val did: String, val name: String, val avatar: String? = null)

/**
 * A club whose own profile didn't follow a save (clubs/organization-accounts): the link counts only once both sides name each other, and
 * the club's side is written as the club, which needs a session as it on this device. [linking] is whether its profile should name this
 * organization (the club chosen) or stop naming it (the club left, or the organization ended). One sign-in runs at a time, so only the
 * first notice needing one offers it ([signInHere]).
 */
@Immutable
data class OrganizationClubNotice(
    val club: String,
    val name: String,
    val linking: Boolean,
    val reason: OrganizationClubNotice.Reason,
    /** Whether this is the club a sign-in is for now: one at a time, the first that needs it. */
    val signInHere: Boolean = true,
) {
    enum class Reason {
        /** This device holds no session as the club: Sign in as the club, then the page writes it. */
        NoSession,

        /** The club has no profile to name the organization in. */
        NoProfile,

        /** The write failed: Try again. */
        Failed,
    }

    /** What the notice says. */
    val text: AppText
        get() =
            when (reason) {
                Reason.NoProfile -> AppText.named("org_settings_club_no_profile", LabelText.name(name))
                else -> AppText.named(if (linking) "org_settings_club_owed_link" else "org_settings_club_owed_unlink", LabelText.name(name))
            }

    /** Why it's owed and what fixes it, under [text]; null for a club with no profile, which nothing here fixes. */
    val help: AppText?
        get() =
            when (reason) {
                Reason.NoSession -> AppText.named("org_settings_club_owed_sign_in")
                Reason.Failed -> AppText.named("org_settings_club_owed_failed")
                Reason.NoProfile -> null
            }

    /** Whether the notice offers Sign in as the club. */
    val offersSignIn: Boolean
        get() = reason == Reason.NoSession && signInHere

    /** Whether the notice offers Try again. */
    val offersRetry: Boolean
        get() = reason == Reason.Failed

    /** The notice's button: Sign in as the club or Try again; null when it has none. */
    val action: AppText?
        get() =
            when (reason) {
                Reason.NoSession -> AppText.named("club_sign_in_as").takeIf { signInHere }
                Reason.Failed -> AppText.named("action_retry")
                Reason.NoProfile -> null
            }
}

/** What the page loads: whether the account declares itself an organization, and the clubs it may link. */
@Immutable
data class OrganizationSettingsLoad(
    val declared: Boolean = false,
    val clubs: ImmutableList<OrganizationClubChoice> = persistentListOf(),
    /**
     * The reservation the account's display name falls under for someone else, as written (identity/reserved-names), or null; the notice at
     * the top says it will show as [handle].
     */
    val reservedName: String? = null,
    /** The account's handle. */
    val handle: String = "",
) {
    /** "Your name is reserved": the notice's title while [reservedName] is someone else's; null for no notice. */
    val noticeTitle: AppText?
        get() = VerificationTexts.noticeTitle.takeIf { reservedName != null }

    /** The notice's body, naming the reservation and the handle the account will show as; null for no notice. */
    val noticeBody: AppText?
        get() = reservedName?.let { VerificationTexts.noticeBody(it, handle) }

    /** The notice's action, Edit profile. */
    val noticeAction: AppText
        get() = VerificationTexts.editProfile
}

@Immutable
data class OrganizationSettingsState(
    val content: ContentState<OrganizationSettingsLoad> = ContentState(OrganizationSettingsLoad()),
    /** Whether the account is an organization now: the record is saved, or being made with Make this account an organization. */
    val declared: Boolean = false,
    /** Whether the record is stored (or queued), so Stop being an organization is offered. */
    val stored: Boolean = false,
    val kind: String = OrganizationKind.TRAIL_ORGANIZATION,
    val about: TextFieldState = textFieldStateOf(""),
    val contact: TextFieldState = textFieldStateOf(""),
    /** The club chosen to post trail updates; null for none. */
    val club: String? = null,
    /** Whether the about and contact fit, read in the presenter's composition so typing publishes it. */
    val textsFit: Boolean = true,
    override val saving: Boolean = false,
    val error: UiError? = null,
    /**
     * What's unsaved, by name, in the form's order: the kind, the club, About and Contact that differ from the stored record. A record not
     * yet stored names its kind, since saving it makes the organization.
     */
    val changes: ImmutableList<AppText> = persistentListOf(),
    /** Asking whether to drop [changes] before leaving. */
    override val confirmDiscard: Boolean = false,
    /** Set while Stop being an organization asks first. */
    val confirmingUndeclare: Boolean = false,
    /** The clubs whose own profiles didn't follow the last save, each with what fixes it. */
    val clubNotices: ImmutableList<OrganizationClubNotice> = persistentListOf(),
    /** Set while the browser signs in as a club for a notice. */
    val signingInAsClub: Boolean = false,
    /** The scope this organization's vouches are judged by (clubs/delegated-verification); null while unknown and when it may not vouch. */
    val vouchScope: VouchScope? = null,
    /**
     * Where the account's brand review stands (`BrandReview`, clubs/organization-accounts), from its own profile; null while unknown, when
     * it declares no brand, and when the read failed.
     */
    val brandReview: String? = null,
    val eventSink: (OrganizationSettingsEvent) -> Unit = {},
) : CircuitUiState, SavesChanges, DiscardsChanges {
    override fun back() = eventSink(OrganizationSettingsEvent.Back)

    override fun discard() = eventSink(OrganizationSettingsEvent.Discard)

    override fun keepEditing() = eventSink(OrganizationSettingsEvent.KeepEditing)

    /** Whether the save bar shows: the account is an organization in the form and the stored record has loaded. */
    /** Verified organizations is offered: a stored organization that may vouch. */
    val offersVerifiedOrganizations: Boolean
        get() = vouchScope != null && stored

    /** The Verified organizations row's line, what the scope covers. */
    val verifiedOrganizationsLine: AppText?
        get() = vouchScope?.let { VouchTexts.scope(it, own = it.delegateKinds != null) }

    val showsSaveBar: Boolean
        get() = declared && content.hasLoaded

    override val changesTitle: AppText
        get() = ChangeTexts.title(changes.size)

    override val changesLine: AppText
        get() = ChangeTexts.line(changes)

    /** The clubs the athlete may link, typed for Swift (dev/ios-swift-interop). */
    val clubs: ImmutableList<OrganizationClubChoice>
        get() = content.data.clubs

    /** The kinds an organization may be, in order. */
    val kinds: ImmutableList<String>
        get() = OrganizationSettingsTexts.kinds

    /** The club strip's choices: None, then each club the athlete may link. */
    val clubOptions: ImmutableList<ChoiceOption>
        get() =
            (listOf(ChoiceOption(OrganizationSettingsTexts.NO_CLUB, OrganizationSettingsTexts.clubNone)) +
                    clubs.map { ChoiceOption(it.did, AppText.written(it.name)) })
                .toImmutableList()

    /** The club strip's chosen key: the club, or [OrganizationSettingsTexts.NO_CLUB]. */
    val clubKey: String
        get() = club ?: OrganizationSettingsTexts.NO_CLUB

    /** The chosen club's name, or "None". */
    val clubName: AppText
        get() = clubs.firstOrNull { it.did == club }?.let { AppText.written(it.name) } ?: AppText.named("org_settings_club_none")

    /**
     * "Link a club to post trail updates" while an organization names no club; it can't apply for trails until it does. Never a brand's.
     */
    val linkNote: AppText?
        get() = OrganizationTexts.linkClub.takeIf { declared && club == null && !isBrand }

    /** Whether the form's kind is Brand, which names no club and applies for nothing: the club strip and its notes are hidden. */
    val isBrand: Boolean
        get() = kind == OrganizationKind.BRAND

    /** What the page is for, over the form: a brand's own words while the kind is Brand, which posts through no club. */
    val intro: AppText
        get() = if (isBrand) OrganizationSettingsTexts.introBrand else OrganizationSettingsTexts.intro

    /** Whether the club strip shows: for every kind but Brand. */
    val showsClub: Boolean
        get() = declared && !isBrand

    /**
     * The brand's review notice while it waits for a domain, waits for review, or was declined, with what comes next; null otherwise, and
     * while the form's kind isn't Brand.
     */
    val brandNotice: BrandNotice?
        get() = OrganizationTexts.brandNotice(brandReview).takeIf { isBrand }

    /** Whether Save can be pressed: the record has loaded, something changed, the texts fit, and nothing is saving. */
    override val canSave: Boolean
        get() = ChangeTexts.canSave(content.hasLoaded, changes.isNotEmpty(), declared && textsFit, saving)
}

sealed interface OrganizationSettingsEvent {
    /** Opens the organizations this one verifies (clubs/delegated-verification). */
    data object OpenVerifiedOrganizations : OrganizationSettingsEvent

    /** Opens Edit profile, from the reserved name notice. */
    data object EditProfile : OrganizationSettingsEvent

    /** Leaves, or asks first ([OrganizationSettingsState.confirmDiscard]) when there are unsaved changes. */
    data object Back : OrganizationSettingsEvent

    /** Leaves without saving, from the question. */
    data object Discard : OrganizationSettingsEvent

    /** Back to the form, from the question. */
    data object KeepEditing : OrganizationSettingsEvent

    data object Retry : OrganizationSettingsEvent

    /** Makes the account an organization in the form; nothing is written until Save. */
    data object Declare : OrganizationSettingsEvent

    data class KindChanged(val kind: String) : OrganizationSettingsEvent

    /** Chooses the club that posts trail updates, or with null none. */
    data class ClubChanged(val club: String?) : OrganizationSettingsEvent

    data object Save : OrganizationSettingsEvent

    /** Asks before Stop being an organization. */
    data object Undeclare : OrganizationSettingsEvent

    data object ConfirmUndeclare : OrganizationSettingsEvent

    data object DismissUndeclare : OrganizationSettingsEvent

    /** Signs in as a notice's club (`OrganizationClubNotice.offersSignIn`), then writes its side. */
    data class SignInAsClub(val club: String) : OrganizationSettingsEvent

    /** Writes a notice's club's side again (`OrganizationClubNotice.offersRetry`). */
    data class RetryClub(val club: String) : OrganizationSettingsEvent
}

/** What Settings → Organization says. */
object OrganizationSettingsTexts {
    val title: AppText = AppText.named("org_settings_title")
    val intro: AppText = AppText.named("org_settings_intro")
    val introBrand: AppText = AppText.named("org_settings_intro_brand")
    val declare: AppText = AppText.named("org_settings_declare")
    val kindLabel: AppText = AppText.named("org_settings_kind")
    val about: AppText = AppText.named("org_settings_about")
    val contact: AppText = AppText.named("org_settings_contact")
    val clubLabel: AppText = AppText.named("org_settings_club")
    val clubNone: AppText = AppText.named("org_settings_club_none")
    val clubHelp: AppText = AppText.named("org_settings_club_help")
    val noClubs: AppText = AppText.named("org_settings_no_clubs")
    val undeclare: AppText = AppText.named("org_settings_undeclare")
    val undeclareLine: AppText = AppText.named("org_settings_undeclare_line")
    val undeclareTitle: AppText = AppText.named("org_settings_undeclare_title")
    val undeclareBody: AppText = AppText.named("org_settings_undeclare_body")
    val undeclareConfirm: AppText = AppText.named("org_settings_undeclare_confirm")
    val publicNote: AppText = OrganizationTexts.publicNote

    val kinds: ImmutableList<String> =
        persistentListOf(
            OrganizationKind.TRAIL_ORGANIZATION,
            OrganizationKind.LAND_MANAGER,
            OrganizationKind.LEAGUE,
            OrganizationKind.TEAM,
            OrganizationKind.RACE_ORGANIZER,
            OrganizationKind.BRAND,
        )

    /** The kind strip's choices, each with what it means. */
    val kindOptions: ImmutableList<ChoiceOption>
        get() = kinds.map { ChoiceOption(it, kind(it), kindHelp(it)) }.toImmutableList()

    /** The club strip's key for no club. */
    const val NO_CLUB: String = ""

    /** The club a club strip's [key] names, or null for None. */
    fun clubOf(key: String): String? = key.takeIf { it != NO_CLUB }

    fun kind(kind: String): AppText = OrganizationTexts.kind(kind)

    /** What a kind means, under its choice. */
    fun kindHelp(kind: String): AppText =
        AppText.named(
            when (kind) {
                OrganizationKind.LAND_MANAGER -> "org_settings_kind_land_manager_help"
                OrganizationKind.LEAGUE -> "org_settings_kind_league_help"
                OrganizationKind.TEAM -> "org_settings_kind_team_help"
                OrganizationKind.BRAND -> "org_settings_kind_brand_help"
                OrganizationKind.RACE_ORGANIZER -> "org_settings_kind_race_organizer_help"
                else -> "org_settings_kind_trail_organization_help"
            },
        )

    /** The longest about and contact a record holds. */
    const val MAX_ABOUT: Int = OrganizationRecord.MAX_ABOUT_GRAPHEMES
    const val MAX_CONTACT: Int = OrganizationRecord.MAX_CONTACT_GRAPHEMES

    /** The Settings list's line under Organization: its kind, or "Not an organization"; null while unknown. */
    fun summary(kind: String?, known: Boolean): AppText? =
        if (!known) null else kind?.let(::kind) ?: AppText.named("org_settings_summary_none")
}
