package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.lexicon.app.OrganizationGrant
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationView

/**
 * The words for organizations (clubs/organization-accounts), which the profile, club, settings and trail pages share and both UIs resolve:
 * an organization's kind, a club's "Staff of Salt Lake County", a grant's "Land manager for Salt Lake County · 212 trails", and the link's
 * state in settings.
 */
object OrganizationTexts {
    /** "Trail organization" or "Land manager"; an unknown kind reads as a trail organization, as the AppView reads it. */
    fun kind(kind: String): AppText =
        AppText.named(if (kind == OrganizationKind.LAND_MANAGER) "org_kind_land_manager" else "org_kind_trail_organization")

    /** The name an organization goes by: its display name, else its handle. */
    fun nameOf(org: OrganizationView): String = org.displayName ?: org.handle.value

    /** "Staff of Salt Lake County": a club linked to the organization account [org]. */
    fun staffOf(org: OrganizationView): AppText = AppText.named("org_staff_of", AppText.written(nameOf(org)))

    /**
     * "Land manager for Salt Lake County · 212 trails" (its jurisdiction's name, else the organization's [name]), or "Trail steward · 14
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

    /** "Latest updates": the heading over an organization's newest trail updates on its page. */
    val latestUpdates: AppText = AppText.named("org_latest_updates")

    /** "Waiting for that club to name this organization in its profile": the account names a club that doesn't name it back. */
    val waitingForClub: AppText = AppText.named("org_waiting_for_club")

    /** "Link a club to post trail updates": an organization with no linked club, which can't apply until it has one. */
    val linkClub: AppText = AppText.named("org_link_club")

    /** The note under the settings: the record is public, so its contact must be the organization's. */
    val publicNote: AppText = AppText.named("org_public_note")
}
