package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.OrganizationTexts
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationRecord
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Settings → Organization (clubs/organization-accounts): whether this account is an organization, its kind, about and contact, and the club
 * whose staff post its trail updates. Saving writes the public `actor.organization` record through the outbox; Stop being an organization
 * deletes it.
 */
@CircuitSerializable(SessionScope::class) data object OrganizationSettingsScreen : SettingsPage

/** A club the athlete owns or administers, which the organization may name as the club that posts its trail updates. */
@Immutable data class OrganizationClubChoice(val did: String, val name: String, val avatar: String? = null)

/** What the page loads: whether the account declares itself an organization, and the clubs it may link. */
@Immutable
data class OrganizationSettingsLoad(
    val declared: Boolean = false,
    val clubs: ImmutableList<OrganizationClubChoice> = persistentListOf(),
)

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
    val saving: Boolean = false,
    val error: UiError? = null,
    /** Set while Stop being an organization asks first. */
    val confirmingUndeclare: Boolean = false,
    val eventSink: (OrganizationSettingsEvent) -> Unit = {},
) : CircuitUiState {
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

    /** "Link a club to post trail updates" while an organization names no club; it can't apply for trails until it does. */
    val linkNote: AppText?
        get() = OrganizationTexts.linkClub.takeIf { declared && club == null }

    /** Whether Save is offered: an organization whose texts fit, nothing saving. */
    val canSave: Boolean
        get() = declared && textsFit && !saving
}

sealed interface OrganizationSettingsEvent {
    data object Back : OrganizationSettingsEvent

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
}

/** What Settings → Organization says. */
object OrganizationSettingsTexts {
    val title: AppText = AppText.named("org_settings_title")
    val intro: AppText = AppText.named("org_settings_intro")
    val declare: AppText = AppText.named("org_settings_declare")
    val kindLabel: AppText = AppText.named("org_settings_kind")
    val about: AppText = AppText.named("org_settings_about")
    val contact: AppText = AppText.named("org_settings_contact")
    val clubLabel: AppText = AppText.named("org_settings_club")
    val clubNone: AppText = AppText.named("org_settings_club_none")
    val clubHelp: AppText = AppText.named("org_settings_club_help")
    val noClubs: AppText = AppText.named("org_settings_no_clubs")
    val save: AppText = AppText.named("org_settings_save")
    val undeclare: AppText = AppText.named("org_settings_undeclare")
    val undeclareTitle: AppText = AppText.named("org_settings_undeclare_title")
    val undeclareBody: AppText = AppText.named("org_settings_undeclare_body")
    val undeclareConfirm: AppText = AppText.named("org_settings_undeclare_confirm")
    val publicNote: AppText = OrganizationTexts.publicNote

    val kinds: ImmutableList<String> = persistentListOf(OrganizationKind.TRAIL_ORGANIZATION, OrganizationKind.LAND_MANAGER)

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
            if (kind == OrganizationKind.LAND_MANAGER) "org_settings_kind_land_manager_help"
            else "org_settings_kind_trail_organization_help",
        )

    /** The longest about and contact a record holds. */
    const val MAX_ABOUT: Int = OrganizationRecord.MAX_ABOUT_GRAPHEMES
    const val MAX_CONTACT: Int = OrganizationRecord.MAX_CONTACT_GRAPHEMES

    /** The Settings list's line under Organization: its kind, or "Not an organization"; null while unknown. */
    fun summary(kind: String?, known: Boolean): AppText? =
        if (!known) null else kind?.let(::kind) ?: AppText.named("org_settings_summary_none")
}
