package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.lexicon.app.OrganizationGrant
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationView

/**
 * The words for organizations (clubs/organization-accounts), which the profile, club, settings and trail pages share and both UIs resolve:
 * an organization's kind, a club's "Staff of Salt Lake County", a grant's "Manages trails in Salt Lake County · 212 trails", and the link's
 * state in settings.
 */
object OrganizationTexts {
    /** "Trail organization", "Land manager", "League" or "Team"; an unknown kind reads as a trail organization, as the AppView reads it. */
    fun kind(kind: String): AppText =
        AppText.named(
            when (kind) {
                OrganizationKind.LAND_MANAGER -> "org_kind_land_manager"
                OrganizationKind.LEAGUE -> "org_kind_league"
                OrganizationKind.TEAM -> "org_kind_team"
                else -> "org_kind_trail_organization"
            },
        )

    /** The name an organization goes by: its display name, else its handle. */
    fun nameOf(org: OrganizationView): String = org.displayName ?: org.handle.value

    /** "Staff of Salt Lake County": a club linked to the organization account [org]. */
    fun staffOf(org: OrganizationView): AppText = AppText.named("org_staff_of", AppText.written(nameOf(org)))

    /**
     * "Manages trails in Salt Lake County · 212 trails" (its jurisdiction's name, else the organization's [name]), or "Trail steward · 14
     * trails".
     */
    fun grant(grant: OrganizationGrant, name: String): AppText =
        AppText.dotted(
            if (grant.role == GrantRole.LAND_MANAGER) {
                AppText.named("org_land_manager_for", AppText.written(grant.boundaryName ?: name))
            } else {
                AppText.named("org_trail_steward")
            },
            AppText.count("steward_trails_count", grant.trailCount),
        )

    /** "Posts trail updates through SLCo Parks Trails": a linked organization's club. */
    fun postsThrough(clubName: String): AppText = AppText.named("org_posts_through", AppText.written(clubName))

    /**
     * The owner's notice on its page while the club its record names doesn't list it back: "SLCo Parks Trails doesn't list this
     * organization yet", or "Your club" while the club's name is unknown.
     */
    fun clubWaiting(clubName: String?): AppText =
        clubName?.let { AppText.named("org_club_waiting", AppText.written(it)) } ?: AppText.named("org_club_waiting_unnamed")

    /** Under [clubWaiting]: what the link needs and where to fix it. */
    val clubWaitingHelp: AppText = AppText.named("org_club_waiting_help")

    /** The notice's action, opening Settings → Organization. */
    val openSettings: AppText = AppText.named("org_open_settings")

    /** "No trail updates yet": an organization's Updates with none. */
    val updatesEmpty: AppText = AppText.named("org_updates_empty")

    /** "Updates": the tab of an organization's trail updates. */
    val updatesTab: AppText = AppText.named("org_tab_updates")

    /**
     * Where [contact] opens: a `mailto:` link for an email address, the address itself for a web link, and null for anything else (a phone
     * number or a line of text), which shows as written.
     */
    fun contactLink(contact: String): String? {
        val text = contact.trim()
        return when {
            text.startsWith("https://") || text.startsWith("http://") -> text.takeUnless { it.any(Char::isWhitespace) }
            CONTACT_EMAIL.matches(text) -> "mailto:$text"
            else -> null
        }
    }

    /** "Link a club to post trail updates": an organization with no linked club, which can't apply until it has one. */
    val linkClub: AppText = AppText.named("org_link_club")

    /** The note under the settings: the record is public, so its contact must be the organization's. */
    val publicNote: AppText = AppText.named("org_public_note")
}

/** An email address as [OrganizationTexts.contactLink] tells one: kept out of the object, whose fields Compose reads as stable. */
private val CONTACT_EMAIL = Regex("""[^@\s]+@[^@\s]+\.[^@\s]+""")
