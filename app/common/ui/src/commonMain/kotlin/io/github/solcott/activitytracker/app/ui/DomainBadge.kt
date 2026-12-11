package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import io.github.solcott.activitytracker.app.text.DomainText
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon

/**
 * An organization's verified domain beside its name (clubs/trail-stewards, clubs/organization-accounts): "drapertrails.org" after a check
 * icon, or with a class "slco.gov · Government", as a neutral small badge ([MarkBadge]), read as "Verified domain drapertrails.org". iOS
 * draws the same as `DomainBadge`.
 */
@Composable
fun DomainBadge(domain: String, modifier: Modifier = Modifier, organizationClass: String? = null) {
    val description = DomainText.description(domain, organizationClass).string()
    MarkBadge(
        DomainText.badge(domain, organizationClass).string(),
        modifier.clearAndSetSemantics { contentDescription = description },
        icon = AppIcon.Check,
    )
}
