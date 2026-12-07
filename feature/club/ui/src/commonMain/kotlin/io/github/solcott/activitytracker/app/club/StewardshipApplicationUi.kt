package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.SearchField
import io.github.solcott.activitytracker.app.ui.SegmentsMap
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppCheckbox
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.steward_apply_about
import io.github.solcott.activitytracker.composeApp.resources.steward_apply_area
import io.github.solcott.activitytracker.composeApp.resources.steward_apply_contact
import io.github.solcott.activitytracker.composeApp.resources.steward_apply_relationship
import io.github.solcott.activitytracker.composeApp.resources.steward_apply_search
import io.github.solcott.activitytracker.composeApp.resources.steward_apply_submit
import io.github.solcott.activitytracker.composeApp.resources.steward_apply_title
import io.github.solcott.activitytracker.composeApp.resources.steward_apply_trails
import io.github.solcott.activitytracker.composeApp.resources.steward_clear_area
import io.github.solcott.activitytracker.composeApp.resources.steward_use_area
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * The stewardship application (clubs/trail-stewards): Trails (a name search whose results tick to add, over the trails added), Area (the
 * map, with Use this area taking its view), then who the organization is, its relationship to the land manager and a contact, with Submit
 * in the bar and the note that the application is as readable as the club's page.
 */
@CircuitInject(StewardshipApplicationScreen::class, SessionScope::class)
@Composable
fun StewardshipApplicationUi(state: StewardshipApplicationState, modifier: Modifier = Modifier) {
    val send = state.eventSink
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.steward_apply_title),
                subtitle = state.clubName.ifEmpty { null },
                onBack = { send(StewardshipApplicationEvent.Back) },
                scrollBehavior = scrollBehavior,
                actions = {
                    AppTextButton(onClick = { send(StewardshipApplicationEvent.Submit) }, enabled = state.canSubmit) {
                        Text(stringResource(Res.string.steward_apply_submit))
                    }
                },
            )
        },
    ) { padding ->
        ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.needsClubSignIn) ClubSignInNote(state.signingIn, { send(StewardshipApplicationEvent.SignInAsClub) })
            state.error?.let { ErrorText(it) }
            TrailsPart(state)
            AreaPart(state)
            AppTextField(
                state = state.about,
                label = stringResource(Res.string.steward_apply_about),
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3),
                modifier = Modifier.fillMaxWidth(),
            )
            AppTextField(
                state = state.relationship,
                label = stringResource(Res.string.steward_apply_relationship),
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2),
                modifier = Modifier.fillMaxWidth(),
            )
            AppTextField(
                state = state.contact,
                label = stringResource(Res.string.steward_apply_contact),
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            AppSectionFooter(state.visibleNote.string(), inset = 0.dp)
        }
    }
}

/** Trails: the search, its results ticked when added, and a card of the trails added. */
@Composable
private fun TrailsPart(state: StewardshipApplicationState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppSectionHeader(stringResource(Res.string.steward_apply_trails), inset = 0.dp)
        SearchField(state.search, stringResource(Res.string.steward_apply_search), Modifier.fillMaxWidth())
        TrailCard(state.results, state)
        TrailCard(state.picked, state)
    }
}

@Composable
private fun TrailCard(trails: ImmutableList<ApplicationTrail>, state: StewardshipApplicationState) {
    if (trails.isEmpty()) return
    AppCard {
        Column {
            trails.forEach { trail ->
                AppListRow(
                    title = trail.name,
                    summary = trail.line?.string(),
                    onClick = { state.eventSink(StewardshipApplicationEvent.TogglePick(trail)) },
                    placement = HighlightPlacement.Fill,
                    trailing = { AppCheckbox(checked = trail.picked, onCheckedChange = null) },
                )
            }
        }
    }
}

/** Area: the map the athlete frames, Use this area (or Clear area once set), and whether one is set. */
@Composable
private fun AreaPart(state: StewardshipApplicationState) {
    val send = state.eventSink
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppSectionHeader(stringResource(Res.string.steward_apply_area), inset = 0.dp)
        SegmentsMap(
            segments = persistentListOf(),
            selected = null,
            camera = null,
            onViewport = { send(StewardshipApplicationEvent.ViewportChanged(it)) },
            onSelect = {},
            modifier = Modifier.fillMaxWidth().height(AREA_MAP_HEIGHT).clip(RoundedCornerShape(16.dp)),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                state.areaLine.string(),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.area != null) {
                AppTextButton(onClick = { send(StewardshipApplicationEvent.ClearArea) }) {
                    Text(stringResource(Res.string.steward_clear_area))
                }
            }
            AppSecondaryButton(onClick = { send(StewardshipApplicationEvent.UseArea) }, enabled = state.viewport != null) {
                Text(stringResource(Res.string.steward_use_area))
            }
        }
    }
}

private val AREA_MAP_HEIGHT = 220.dp
