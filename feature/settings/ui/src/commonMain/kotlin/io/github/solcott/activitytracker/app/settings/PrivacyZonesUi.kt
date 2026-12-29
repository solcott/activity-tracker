package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.record.rememberLocationPermissionRequest
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ExplanationText
import io.github.solcott.activitytracker.app.ui.CirclesMap
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.Explanation
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.SignInAgainNoticeUi
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.privacy_zones_empty
import io.github.solcott.activitytracker.composeApp.resources.privacy_zones_from_activity
import io.github.solcott.activitytracker.composeApp.resources.privacy_zones_heading_add
import io.github.solcott.activitytracker.composeApp.resources.privacy_zones_heading_zones
import io.github.solcott.activitytracker.composeApp.resources.privacy_zones_hide_ends
import io.github.solcott.activitytracker.composeApp.resources.privacy_zones_label
import io.github.solcott.activitytracker.composeApp.resources.privacy_zones_map_description
import io.github.solcott.activitytracker.composeApp.resources.privacy_zones_remove
import io.github.solcott.activitytracker.composeApp.resources.settings_privacy_zones
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * The places the athlete hides from their routes (profile/privacy-zones): a map of the zones as stored, each a dashed circle at its stored,
 * offset centre; a strip per zone opening to its radius choices and Remove; Hide start and end; then adding a zone. Notes are one line with
 * More.
 */
@CircuitInject(PrivacyZonesScreen::class, SessionScope::class)
@Composable
fun PrivacyZonesUi(state: PrivacyZonesState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    val requestPermission = rememberLocationPermissionRequest { state.eventSink(PrivacyZonesEvent.PermissionResult(it)) }
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.settings_privacy_zones),
                onBack = { state.eventSink(PrivacyZonesEvent.Back) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        ContentStateLayout(
            state.content,
            UiError.Kind.LoadPrivacyZones,
            { state.eventSink(PrivacyZonesEvent.Retry) },
            contentPadding = padding,
        ) {
            ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                state.signInAgainNotice?.let { SignInAgainNoticeUi(it, { state.eventSink(PrivacyZonesEvent.SignInAgain) }) }
                if (state.zones == null) return@ReadableScrollColumn
                // The open strip: a zone's index, HIDE_ENDS, or none.
                var open by rememberSaveable { mutableStateOf<String?>(null) }
                val toggle = { key: String -> open = if (open == key) null else key }
                // What zones do is a note under the map (or the zones, without one), never a paragraph over the groups.
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.map?.let { map ->
                        Box(Modifier.clip(MapShape)) {
                            CirclesMap(map.circles, map.bounds, stringResource(Res.string.privacy_zones_map_description))
                        }
                    }
                    Explanation(PrivacyZonesTexts.helpExplanation)
                }
                ZoneStrips(state, open, toggle)
                HideEnds(state, open == HIDE_ENDS) { toggle(HIDE_ENDS) }
                AddZone(state, requestPermission)
                Explanation(PrivacyZonesTexts.othersExplanation)
            }
        }
    }
}

/** A strip per zone, by its name with its radius, opening to the radii and Remove; or that there are none yet. */
@Composable
private fun ZoneStrips(state: PrivacyZonesState, open: String?, toggle: (String) -> Unit) {
    val zones = state.zones ?: return
    val units = LocalUnitSystem.current
    if (zones.isEmpty()) {
        Text(
            stringResource(Res.string.privacy_zones_empty),
            style = MaterialTheme.typography.bodyLarge,
        )
        return
    }
    val options = SettingsTexts.distanceOptions(state.choices, units).toImmutableList()
    SettingsGroup(stringResource(Res.string.privacy_zones_heading_zones)) {
        AppStripRows(zones) { index, zone ->
            val key = index.toString()
            ChoiceStrip(
                ZoneTexts.privacyZoneName(zone, index).string(),
                PrivacyZonesTexts.distance(zone.radiusMeters, units).string(),
                options,
                zone.radiusMeters.toString(),
                state.enabled,
                isOpen = open == key,
                onToggle = { toggle(key) },
                onSelect = { state.eventSink(PrivacyZonesEvent.RadiusChanged(index, it.toInt())) },
            )
            if (open == key) {
                AppTextButton(
                    onClick = { state.eventSink(PrivacyZonesEvent.Remove(index)) },
                    Modifier.flushStart().padding(bottom = 8.dp),
                    enabled = state.enabled,
                ) {
                    Text(stringResource(Res.string.privacy_zones_remove), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/** Hide start and end: a strip opening to Off and the distances, with what it does in a line. */
@Composable
private fun HideEnds(state: PrivacyZonesState, isOpen: Boolean, onToggle: () -> Unit) {
    val units = LocalUnitSystem.current
    SettingsGroup(null) {
        ChoiceStrip(
            stringResource(Res.string.privacy_zones_hide_ends),
            PrivacyZonesTexts.distance(state.hideEndsMeters, units).string(),
            SettingsTexts.distanceOptions(state.hideEndsChoices, units).toImmutableList(),
            state.hideEndsMeters.toString(),
            state.enabled,
            isOpen = isOpen,
            onToggle = onToggle,
            onSelect = { state.eventSink(PrivacyZonesEvent.HideEndsChanged(it.toInt())) },
        )
        SettingNote(ExplanationText(AppText.named("privacy_zones_hide_ends_help")), null)
    }
}

/** Adding a zone: at the current location on a phone, named by its label; from an activity everywhere. */
@Composable
private fun AddZone(state: PrivacyZonesState, requestPermission: () -> Unit) {
    SettingsGroup(stringResource(Res.string.privacy_zones_heading_add)) {
        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.canUseLocation) {
                AppTextField(
                    state.label,
                    Modifier.fillMaxWidth(),
                    label = stringResource(Res.string.privacy_zones_label),
                    enabled = state.canAddHere,
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                AppSecondaryButton(
                    onClick = {
                        if (state.hasLocationPermission) state.eventSink(PrivacyZonesEvent.AddAtCurrentLocation) else requestPermission()
                    },
                    enabled = state.canAddHere,
                ) {
                    Text(PrivacyZonesTexts.addHere(state.locating).string())
                }
            }
            Text(
                stringResource(Res.string.privacy_zones_from_activity),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val MapShape = RoundedCornerShape(12.dp)

private const val HIDE_ENDS = "hideEnds"
