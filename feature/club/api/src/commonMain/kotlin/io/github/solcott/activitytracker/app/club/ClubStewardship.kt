package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.MapViewport
import io.github.solcott.activitytracker.app.PublishesNew
import io.github.solcott.activitytracker.app.SegmentsMap
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.OrganizationTexts
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubArea
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipApplicationRecord
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipState
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipView
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import io.github.solcott.activitytracker.lexicon.app.textsFit
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.TimeZone

// Looking after trails as an organization (clubs/trail-stewards): Manage club's Stewardship section, its domain setup, and the application.

/**
 * Manage club's Stewardship section, for an organization club's owners and admins: its [domain] once verified, its [stewardship] state, and
 * who may post updates.
 */
@Immutable
data class StewardshipSection(
    /** The club's handle while it is a domain of its own that verifies; null otherwise. */
    val domain: String? = null,
    /** The club's handle, whatever it is. */
    val handle: String = "",
    val stewardship: ClubStewardshipView? = null,
    /** The domain setup sheet, while it's open. */
    val setup: DomainSetup? = null,
    /** The organization account this club is staff of, once both name each other (clubs/organization-accounts); null otherwise. */
    val staffOf: OrganizationView? = null,
) {
    /** The Organization strip's title and line: "Staff of SLCo Parks Trails", or how to link one. */
    val organizationTitle: AppText
        get() = AppText.named("org_settings_title")

    val organizationLine: AppText
        get() = staffOf?.let(OrganizationTexts::staffOf) ?: AppText.named("steward_org_unlinked")

    /**
     * Whether the club may apply: its own domain verifies, or it is staff of an organization whose domain does
     * (clubs/organization-accounts: for a linked pair the organization's domain is the one that counts, and the club needs none of its
     * own).
     */
    val verified: Boolean
        get() = domain != null || staffOf?.domain != null

    /** The Your domain strip's line: "Use your own domain", or "drapertrails.org · verified". */
    val domainLine: AppText
        get() = domain?.let(ClubStewardTexts::domainVerified) ?: ClubStewardTexts.useOwnDomain

    /** The Trails you look after strip's line, with dates in [zone]. */
    fun trailsLine(zone: TimeZone): AppText = ClubStewardTexts.trailsLine(stewardship, verified, zone)

    /** Whether Apply is offered: a verified domain and nothing waiting or counting. */
    val canApply: Boolean
        get() = ClubStewardTexts.canApply(stewardship, verified)

    /** Whether the trails line reads as a warning: lapsing, lapsed (for its domain or its organization's link) or suspended. */
    val warns: Boolean
        get() =
            stewardship?.state in
                setOf(
                    ClubStewardshipState.LAPSING,
                    ClubStewardshipState.LAPSED,
                    ClubStewardshipState.UNLINKED,
                    ClubStewardshipState.SUSPENDED,
                )
}

/**
 * The domain setup sheet: the [domain] to use, the TXT record to add (`_atproto.<domain>`, `did=<club>`), Check, and the result: [ready]
 * null until checked, then whether it points at the club; Use this domain once it does.
 */
@Immutable
data class DomainSetup(
    val club: String,
    val domain: TextFieldState,
    /** The domain as typed, read in the presenter's composition so a native view redraws as it's typed. */
    val typed: String = "",
    val checking: Boolean = false,
    val ready: Boolean? = null,
    val saving: Boolean = false,
    val error: UiError? = null,
) {
    /** The TXT record's name: `_atproto.drapertrails.org`. */
    val recordName: String
        get() = "_atproto.${typed.trim().lowercase().ifEmpty { "example.org" }}"

    /** The TXT record's value: `did=did:plc:…`. */
    val recordValue: String
        get() = "did=$club"

    /** Whether Check may be pressed: something that looks like a domain, and nothing under way. */
    val canCheck: Boolean
        get() = !checking && !saving && typed.trim().let { it.contains('.') && !it.startsWith('.') && !it.endsWith('.') && ' ' !in it }

    /** Whether Use this domain is offered: the last check found it pointing at the club. */
    val canUse: Boolean
        get() = ready == true && !saving

    /** What the sheet says under Check once it has answered. */
    val result: AppText?
        get() =
            when (ready) {
                null -> null
                true -> AppText.named("steward_domain_ready")
                false -> AppText.named("steward_domain_not_ready")
            }

    val intro: AppText
        get() = AppText.named("steward_domain_intro")

    val check: AppText
        get() = AppText.named("steward_domain_check")

    val use: AppText
        get() = AppText.named("steward_domain_use")
}

/** An organization's application to look after trails (clubs/trail-stewards), opened from Manage club's Stewardship section. */
@CircuitSerializable(SessionScope::class) data class StewardshipApplicationScreen(val club: String) : Screen

/** A trail or segment in the application: what was searched for and added ([picked]), or a search result to add. */
@Immutable data class ApplicationTrail(val uri: String, val name: String, val line: AppText? = null, val picked: Boolean = false)

/**
 * The application form: the trails (picked from a name search) or the area (the map's view, set with Use this area), who the organization
 * is, its relationship to the land manager and a contact. Submit writes the application and returns to Manage club.
 */
@Immutable
data class StewardshipApplicationState(
    val club: String,
    /** The club's name, under the title. */
    val clubName: String = "",
    val search: TextFieldState = textFieldStateOf(""),
    /** What the search found, best first; empty with nothing typed. */
    val results: ImmutableList<ApplicationTrail> = persistentListOf(),
    val searching: Boolean = false,
    /** The trails and segments added, in the order added. */
    val picked: ImmutableList<ApplicationTrail> = persistentListOf(),
    /** The area asked for, or null for trails alone. */
    val area: ClubArea? = null,
    /** The map's view, which Use this area takes. */
    val viewport: MapViewport? = null,
    val about: TextFieldState = textFieldStateOf(""),
    val relationship: TextFieldState = textFieldStateOf(""),
    val contact: TextFieldState = textFieldStateOf(""),
    /** Whether every text is filled in and fits, read in the presenter's composition so typing publishes it. */
    val textsFit: Boolean = false,
    /**
     * Whether the club applies as a land manager (clubs/organization-accounts): one itself, or staff of a land-manager account. It names
     * its [jurisdiction] in place of trails or an area.
     */
    val landManager: Boolean = false,
    val jurisdiction: TextFieldState = textFieldStateOf(""),
    /** Whether the jurisdiction is filled in and fits, read in the presenter's composition. */
    val jurisdictionFits: Boolean = false,
    val submitting: Boolean = false,
    /** Whether Submit waits for the admin to sign in as the club again: their session predates stewards, or there's none here. */
    val needsClubSignIn: Boolean = false,
    val signingIn: Boolean = false,
    val error: UiError? = null,
    val eventSink: (StewardshipApplicationEvent) -> Unit = {},
) : CircuitUiState, PublishesNew {
    /**
     * Submit needs trails or an area, every text filled in and within its limit, the club signed in (the note at the top offers it), and
     * nothing being sent.
     */
    val canSubmit: Boolean
        get() = !submitting && !needsClubSignIn && hasSubject && textsFit && picked.size <= ClubStewardshipApplicationRecord.MAX_SUBJECTS

    /** What the application asks for: a land manager's jurisdiction, else trails or an area. */
    private val hasSubject: Boolean
        get() = if (landManager) jurisdictionFits else picked.isNotEmpty() || area != null

    /** The publish bar's title (DESIGN.md "Save bar"): "Sends your application". */
    override val publishTitle: AppText
        get() = AppText.named("steward_publish_title")

    /**
     * Under it, what keeps Submit back (no trail or area, too many trails, answers missing or too long, the club not signed in); else what
     * it asks for: "3 trails · Area".
     */
    override val publishLine: AppText?
        get() =
            when {
                landManager && !jurisdictionFits -> AppText.named("steward_publish_needs_jurisdiction")
                landManager && textsFit && !needsClubSignIn -> AppText.named("steward_apply_as_land_manager")
                picked.isEmpty() && area == null && !landManager -> AppText.named("steward_publish_needs_subject")
                picked.size > ClubStewardshipApplicationRecord.MAX_SUBJECTS ->
                    AppText.count("steward_publish_too_many", ClubStewardshipApplicationRecord.MAX_SUBJECTS)
                !textsFit -> AppText.named("steward_publish_needs_answers")
                needsClubSignIn -> AppText.named("steward_publish_sign_in")
                else ->
                    AppText.dotted(
                        listOfNotNull(
                            AppText.countOrNull("steward_publish_trails", picked.size),
                            area?.let { AppText.named("steward_apply_area") },
                        ),
                    )
            }

    override val publishLabel: AppText
        get() = AppText.named("steward_apply_submit")

    override val publishing: Boolean
        get() = submitting

    override val canPublish: Boolean
        get() = canSubmit

    val shownResults: List<ApplicationTrail>
        get() = results.toList()

    val shownPicked: List<ApplicationTrail>
        get() = picked.toList()

    /** The map the area is framed on, with no lines on it, for the native view. */
    val areaMap: SegmentsMap
        get() = SegmentsMap.of(emptyList(), selected = null)

    /** "Area set" or "No area: trails only". */
    val areaLine: AppText
        get() = AppText.named(if (area != null) "steward_area_set" else "steward_area_none")

    /** The jurisdiction field's label and what it asks for. */
    val jurisdictionLabel: AppText
        get() = AppText.named("steward_apply_jurisdiction")

    val jurisdictionHelp: AppText
        get() = AppText.named("steward_apply_jurisdiction_help")

    /** The line under the form: the application is as readable as the club's page. */
    val visibleNote: AppText
        get() = AppText.named("steward_apply_visible")

    companion object {
        /** Whether each of the texts is filled in and fits its limit. */
        fun textsFit(about: String, relationship: String, contact: String): Boolean =
            ClubStewardshipApplicationRecord.textsFit(about, relationship, contact)
    }
}

sealed interface StewardshipApplicationEvent {
    data object Back : StewardshipApplicationEvent

    /** Adds a search result, or removes a picked trail. */
    data class TogglePick(val trail: ApplicationTrail) : StewardshipApplicationEvent

    /** The map moved. */
    data class ViewportChanged(val viewport: MapViewport) : StewardshipApplicationEvent

    /** Use this area: the map's view becomes the area asked for. */
    data object UseArea : StewardshipApplicationEvent

    data object ClearArea : StewardshipApplicationEvent

    data object Submit : StewardshipApplicationEvent

    data object SignInAsClub : StewardshipApplicationEvent

    data object DismissError : StewardshipApplicationEvent
}
