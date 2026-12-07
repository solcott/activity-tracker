package io.github.solcott.activitytracker.app.text

/**
 * The domain badge's words (clubs/trail-stewards): a club whose handle is a domain of its own that verifies shows it as "✓
 * drapertrails.org", read aloud as "Verified domain drapertrails.org". Both UIs' `DomainBadge` resolve these.
 */
object DomainText {
    /** "✓ drapertrails.org". */
    fun badge(domain: String): AppText = AppText.named("steward_domain_badge", AppText.written(domain))

    /** "Verified domain drapertrails.org", what the badge reads as. */
    fun description(domain: String): AppText = AppText.named("domain_badge_description", AppText.written(domain))
}
