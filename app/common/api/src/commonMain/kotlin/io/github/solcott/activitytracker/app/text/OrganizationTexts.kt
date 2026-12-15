package io.github.solcott.activitytracker.app.text

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.app.BrandReview
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.lexicon.app.OrganizationGrant
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationProfile
import io.github.solcott.activitytracker.lexicon.app.OrganizationView

/**
 * The words for organizations (clubs/organization-accounts), which the profile, club, settings and trail pages share and both UIs resolve:
 * an organization's kind, a club's "Staff of Salt Lake County", a grant's "Manages trails in Salt Lake County · 212 trails", and the link's
 * state in settings.
 */
object OrganizationTexts {
    /**
     * "Trail organization", "Land manager", "League", "Team", "Brand" or "Race organizer"; an unknown kind reads as a trail organization,
     * as the AppView reads it.
     */
    fun kind(kind: String): AppText =
        AppText.named(
            when (kind) {
                OrganizationKind.LAND_MANAGER -> "org_kind_land_manager"
                OrganizationKind.LEAGUE -> "org_kind_league"
                OrganizationKind.TEAM -> "org_kind_team"
                OrganizationKind.BRAND -> "org_kind_brand"
                OrganizationKind.RACE_ORGANIZER -> "org_kind_race_organizer"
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
     * The organization page's line for its linked club, by its [kind]: "Posts trail updates through SLCo Parks Trails", or for a race
     * organizer, whose club holds its races, "Holds its races in Wasatch Racing" (clubs/organization-accounts).
     */
    fun clubLine(kind: String, clubName: String): AppText =
        if (kind == OrganizationKind.RACE_ORGANIZER) {
            AppText.named("org_races_in", AppText.written(clubName))
        } else {
            postsThrough(clubName)
        }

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

    /**
     * Whether [org] shows as a brand: kind brand, and, on the brand's own profile, which carries its review status, only once approved.
     * Others are served a brand only while it counts, so its page looks to itself as it does to them.
     */
    fun isShownAsBrand(org: OrganizationProfile): Boolean =
        org.kind == OrganizationKind.BRAND && (org.brandReview == null || org.brandReview == BrandReview.APPROVED)

    /**
     * [org] as others see it: none for the account's own brand that isn't approved yet (an ordinary account to everyone else), else
     * unchanged.
     */
    fun asOthersSeeIt(org: OrganizationProfile?): OrganizationProfile? = org?.takeUnless {
        it.kind == OrganizationKind.BRAND && !isShownAsBrand(it)
    }

    /**
     * The brand's own notice in Organization settings, where its review stands: waiting for a domain, waiting for review, or declined, each
     * with what comes next; null once approved, while unknown, and for an unknown status.
     */
    fun brandNotice(review: String?): BrandNotice? =
        when (review) {
            BrandReview.WAITING_FOR_DOMAIN -> BrandNotice("org_brand_waiting_domain")
            BrandReview.WAITING_FOR_REVIEW -> BrandNotice("org_brand_waiting_review")
            BrandReview.DECLINED -> BrandNotice("org_brand_declined")
            else -> null
        }

    /** The note under the settings: the record is public, so its contact must be the organization's. */
    val publicNote: AppText = AppText.named("org_public_note")
}

/** A brand's review notice (clubs/organization-accounts): its title and what it means, named from [name]'s `_title` and `_body`. */
@Immutable
class BrandNotice(private val name: String) {
    val title: AppText
        get() = AppText.named("${name}_title")

    val body: AppText
        get() = AppText.named("${name}_body")

    override fun equals(other: Any?): Boolean = other is BrandNotice && other.name == name

    override fun hashCode(): Int = name.hashCode()
}

/** An email address as [OrganizationTexts.contactLink] tells one: kept out of the object, whose fields Compose reads as stable. */
private val CONTACT_EMAIL = Regex("""[^@\s]+@[^@\s]+\.[^@\s]+""")
