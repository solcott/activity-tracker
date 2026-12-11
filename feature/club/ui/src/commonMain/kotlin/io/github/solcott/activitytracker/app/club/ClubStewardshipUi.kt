package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.DomainBadge
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppHighlight
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.steward_apply
import io.github.solcott.activitytracker.composeApp.resources.steward_domain_field
import io.github.solcott.activitytracker.composeApp.resources.steward_domain_record_name
import io.github.solcott.activitytracker.composeApp.resources.steward_domain_record_value
import org.jetbrains.compose.resources.stringResource

// Manage club's Stewardship section (clubs/trail-stewards): Your domain, Trails you look after and Who can post updates as strips, the
// muted note under them, and the domain setup sheet Your domain opens.

internal fun LazyListScope.stewardship(state: ClubSettingsState) {
    val section = state.stewardship ?: return
    item(key = "stewardship") {
        val send = state.eventSink
        ClubSection(ClubStewardTexts.sectionTitle.string()) {
            AppStripCard {
                AppListRow(
                    ClubStewardTexts.domainTitle.string(),
                    summary = section.domainLine.string(),
                    onClick = if (section.verified) null else ({ send(ClubSettingsEvent.OpenDomainSetup) }),
                    placement = HighlightPlacement.Fill,
                    trailing = {
                        val domain = section.domain
                        if (domain != null) DomainBadge(domain) else PlatformIcon(AppIcon.Chevron, null)
                    },
                )
                AppStripDivider()
                AppListRow(
                    section.organizationTitle.string(),
                    summary = section.organizationLine.string(),
                    onClick = section.staffOf?.let { { send(ClubSettingsEvent.OpenOrganization) } },
                    placement = HighlightPlacement.Fill,
                    trailing = { if (section.staffOf != null) PlatformIcon(AppIcon.Chevron, null) },
                )
                AppStripDivider()
                TrailsStrip(section, onApply = { send(ClubSettingsEvent.ApplyToSteward) })
                AppStripDivider()
                AppListRow(
                    ClubStewardTexts.postersTitle.string(),
                    summary = ClubStewardTexts.postersLine.string(),
                    placement = HighlightPlacement.Fill,
                )
            }
            AppSectionFooter(ClubStewardTexts.sectionNote.string(), Modifier.padding(top = 8.dp))
        }
    }
}

/** Trails you look after: the state's line (in the error colour while lapsing or lapsed), with Apply trailing while it's offered. */
@Composable
private fun TrailsStrip(section: StewardshipSection, onApply: () -> Unit) {
    val line = section.trailsLine(LocalTimeZone.current).string()
    Row(
        Modifier.fillMaxWidth().padding(vertical = AppHighlight.CardVertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(ClubStewardTexts.trailsTitle.string(), style = MaterialTheme.typography.bodyLarge)
            Text(
                line,
                style = MaterialTheme.typography.bodyMedium,
                color = if (section.warns) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (section.canApply) AppSecondaryButton(onClick = onApply) { Text(stringResource(Res.string.steward_apply)) }
    }
}

/**
 * The domain setup sheet, Use this domain its confirm once a check finds it pointing at the club: the domain, the TXT record to add
 * (selectable, to copy), Check and what it found.
 */
@Composable
internal fun DomainSetupSheet(setup: DomainSetup, send: (ClubSettingsEvent) -> Unit) {
    AppBottomSheet(onDismiss = { send(ClubSettingsEvent.CloseDomainSetup) }, sheetState = rememberAppSheetState()) {
        Column(Modifier.padding(bottom = 24.dp)) {
            AppSheetHeader(
                title = ClubStewardTexts.domainTitle.string(),
                cancelLabel = stringResource(Res.string.action_cancel),
                onCancel = { send(ClubSettingsEvent.CloseDomainSetup) },
                confirmLabel = setup.use.string(),
                onConfirm = { send(ClubSettingsEvent.UseDomain) },
                confirmEnabled = setup.canUse,
            )
            Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(setup.intro.string(), style = MaterialTheme.typography.bodyMedium)
                AppTextField(
                    state = setup.domain,
                    label = stringResource(Res.string.steward_domain_field),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        RecordLine(stringResource(Res.string.steward_domain_record_name), setup.recordName)
                        RecordLine(stringResource(Res.string.steward_domain_record_value), setup.recordValue)
                    }
                }
                AppSecondaryButton(onClick = { send(ClubSettingsEvent.CheckDomain) }, enabled = setup.canCheck) {
                    Text(setup.check.string())
                }
                setup.result?.let {
                    Text(
                        it.string(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (setup.ready == true) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                    )
                }
                setup.error?.let { ErrorText(it) }
            }
        }
    }
}

@Composable
private fun RecordLine(label: String, value: String) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace))
    }
}
