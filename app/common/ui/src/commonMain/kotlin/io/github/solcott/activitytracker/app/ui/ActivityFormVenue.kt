package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.record.VenueEvent
import io.github.solcott.activitytracker.app.record.VenueField
import io.github.solcott.activitytracker.app.record.VenueNearby
import io.github.solcott.activitytracker.app.record.VenueStripTexts
import io.github.solcott.activitytracker.app.record.rememberLocationPermissionRequest
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * An indoor session's venue as a strip of the activity form (sites/venues): the choice on its line ("Northwest Aquatics · your pick"),
 * opening to the track's venue and the athlete's own venues, the Nearby row (asking for the location only when tapped, never on the web),
 * None, and a search over every venue by name. Closing it sends [VenueEvent.Closed], which drops the location fix.
 */
@Composable
fun ActivityFormVenueStrip(field: VenueField, isOpen: Boolean, enabled: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val sink by rememberUpdatedState(field.eventSink)
    val requestPermission = rememberLocationPermissionRequest { sink(VenueEvent.PermissionResult(it)) }
    @Suppress("UnnecessaryLaunchedEffect") // Asks once when the presenter asks; a SideEffect would ask again on every composition.
    LaunchedEffect(field.askPermission) { if (field.askPermission) requestPermission() }
    @Suppress("UnnecessaryLaunchedEffect") // Drops the fix once when the strip closes, not on every composition while closed.
    LaunchedEffect(isOpen) { if (!isOpen) sink(VenueEvent.Closed) }
    AppSummaryStrip(
        VenueStripTexts.title.string(),
        VenueStripTexts.summary(field).string(),
        isOpen = isOpen,
        onToggle = onToggle,
        modifier = modifier,
        rowModifier = Modifier.testTag(ActivityFormTags.VENUE),
        trailing = venueAudience(field),
    ) {
        val units = LocalUnitSystem.current
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val pick = { key: String -> field.eventSink(VenueStripTexts.pick(key)) }
            val selected = VenueStripTexts.selected(field)
            val yours = VenueStripTexts.yours(field, units)
            if (yours.isNotEmpty()) {
                VenueHeading(VenueStripTexts.yoursTitle)
                ChoiceOptions(yours.toImmutableList(), selected, pick, enabled = enabled)
            }
            if (field.offersNearby) VenueNearbyRow(field, enabled)
            if (field.nearby == VenueNearby.Found && field.near.isNotEmpty()) {
                VenueHeading(VenueStripTexts.nearTitle)
                ChoiceOptions(VenueStripTexts.near(field, units).toImmutableList(), selected, pick, enabled = enabled)
            }
            ChoiceOptions(persistentListOf(VenueStripTexts.noneChoice), selected, pick, enabled = enabled)
            AppTextField(
                state = field.query,
                label = VenueStripTexts.search.string(),
                placeholder = VenueStripTexts.searchHint.string(),
                enabled = enabled,
                lineLimits = TextFieldLineLimits.SingleLine,
            )
            if (field.noResults) Quiet(VenueStripTexts.noResults)
            if (field.results.isNotEmpty()) {
                ChoiceOptions(VenueStripTexts.results(field, units).toImmutableList(), selected, pick, enabled = enabled)
            }
        }
    }
}

/** The Nearby row: the ask with Use my location, finding, or why there's no list (location off, nothing mapped near). */
@Composable
private fun VenueNearbyRow(field: VenueField, enabled: Boolean) {
    if (field.nearby == VenueNearby.Found) return
    Row(
        Modifier.testTag(ActivityFormTags.VENUE_NEARBY),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(VenueStripTexts.nearbyTitle(field).string(), style = MaterialTheme.typography.bodyMedium)
            VenueStripTexts.nearbyLine(field)?.let { Quiet(it) }
        }
        when {
            field.nearby == VenueNearby.Finding -> AppProgressIndicator(small = true)
            field.offersAsk ->
                AppSecondaryButton(
                    { field.eventSink(VenueEvent.UseLocation) },
                    Modifier.testTag(ActivityFormTags.VENUE_USE_LOCATION),
                    enabled = enabled,
                ) {
                    Text(VenueStripTexts.useLocation.string())
                }
        }
    }
}

@Composable
private fun VenueHeading(text: AppText) {
    Text(
        text.string(),
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Quiet(text: AppText) {
    Text(text.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The row's mark for who sees the venue, Map's audience, as every detail row shows its category's; none while unknown. */
private fun venueAudience(field: VenueField): (@Composable RowScope.() -> Unit)? {
    val audience = field.audience ?: return null
    return {
        AudienceMark(
            VisibilityTexts.mark(audience).string(),
            VisibilityTexts.markDescription(audience).string(),
            VisibilityTexts.markIcon(audience),
            Modifier.testTag(ActivityFormTags.VENUE_AUDIENCE),
        )
    }
}
