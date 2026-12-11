package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.lexicon.app.OrganizationClass

/**
 * The domain badge's words (clubs/trail-stewards, clubs/organization-accounts): an organization whose handle is a domain of its own that
 * verifies shows it as "drapertrails.org" after a check icon, read aloud as "Verified domain drapertrails.org"; with a class, "slco.gov ·
 * Government", read as "Verified domain slco.gov, Government". Both UIs' `DomainBadge` resolve these.
 */
object DomainText {
    /** "drapertrails.org", or "slco.gov · Government" with a known [organizationClass]: the words beside the badge's check icon. */
    fun badge(domain: String, organizationClass: String?): AppText =
        classOf(organizationClass)?.let { AppText.dotted(AppText.written(domain), it) } ?: AppText.written(domain)

    /** "Verified domain drapertrails.org", or "Verified domain slco.gov, Government": what the badge reads as. */
    fun description(domain: String, organizationClass: String?): AppText =
        classOf(organizationClass)?.let { AppText.named("domain_badge_description_class", AppText.written(domain), it) }
            ?: AppText.named("domain_badge_description", AppText.written(domain))

    /** "Government" or "Education"; null for no class or one this client doesn't know. */
    fun classOf(organizationClass: String?): AppText? =
        when (organizationClass) {
            OrganizationClass.GOVERNMENT -> AppText.named("org_class_government")
            OrganizationClass.EDUCATION -> AppText.named("org_class_education")
            else -> null
        }
}
