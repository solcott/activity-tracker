package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import io.github.solcott.activitytracker.app.text.DomainText

/**
 * A club's verified domain beside its name (clubs/trail-stewards): "✓ drapertrails.org" as a neutral small badge ([MarkBadge]), read as
 * "Verified domain drapertrails.org". iOS draws the same as `DomainBadge`.
 */
@Composable
fun DomainBadge(domain: String, modifier: Modifier = Modifier) {
    val description = DomainText.description(domain).string()
    MarkBadge(DomainText.badge(domain).string(), modifier.clearAndSetSemantics { contentDescription = description })
}
