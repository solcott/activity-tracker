package io.github.solcott.activitytracker.app.text

/**
 * The domain badge's words (clubs/trail-stewards): a club whose handle is a domain of its own that verifies shows it as "drapertrails.org"
 * after a check icon, read aloud as "Verified domain drapertrails.org". Both UIs' `DomainBadge` resolve these.
 */
object DomainText {
    /** "drapertrails.org", the words beside the badge's check icon. */
    fun badge(domain: String): AppText = AppText.written(domain)

    /** "Verified domain drapertrails.org", what the badge reads as. */
    fun description(domain: String): AppText = AppText.named("domain_badge_description", AppText.written(domain))
}
