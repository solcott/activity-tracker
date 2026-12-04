package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.EditFormScaffold
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.adaptive.AppRangeSlider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.segment_create_duplicates
import io.github.solcott.activitytracker.composeApp.resources.segment_create_limit
import io.github.solcott.activitytracker.composeApp.resources.segment_create_name
import io.github.solcott.activitytracker.composeApp.resources.segment_create_title
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Creating a segment from one's own activity (segments/segment-creation; DESIGN.md "Save bar"): the route on a map card with the chosen
 * stretch highlighted and its Length and start under the map, any notice above the strips, then Stretch (open at first, with the two-thumb
 * slider), Name and Who sees it, and Publish in the bar at the thumb (wide, atop the side pane beside the form); or why this activity can't
 * give one.
 */
@CircuitInject(CreateSegmentScreen::class, SessionScope::class)
@Composable
fun CreateSegmentUi(state: CreateSegmentState, modifier: Modifier = Modifier) {
    EditFormScaffold(
        title = stringResource(Res.string.segment_create_title),
        onBack = { state.eventSink(CreateSegmentEvent.Back) },
        content = state.content,
        loadError = state.loadErrorKind,
        onRetry = { state.eventSink(CreateSegmentEvent.Retry) },
        showsSaveBar = state.showsForm,
        saveBar = { inPane -> PublishBar(state, inPane) },
        modifier = modifier,
    ) {
        val unavailable = state.unavailable
        val route = state.route
        when {
            unavailable != null -> CreatePlaceMessage(CreateSegmentTexts.unavailable(unavailable).string())
            route != null -> Form(state, route)
        }
    }
}

@Composable
private fun PublishBar(state: CreateSegmentState, inPane: Boolean) {
    AppSaveBar(
        title = CreateSegmentTexts.barTitle.string(),
        line = CreateSegmentTexts.barLine(state, LocalUnitSystem.current).string(),
        saveLabel = CreateSegmentTexts.publish(state.publishing).string(),
        onSave = { state.eventSink(CreateSegmentEvent.Publish) },
        enabled = state.canPublish,
        inPane = inPane,
        busy = state.publishing,
    )
}

@Composable
private fun ColumnScope.Form(state: CreateSegmentState, route: String) {
    val units = LocalUnitSystem.current
    CreatePlaceMapCard(Modifier.fillMaxWidth(), under = { Figures(state) }) {
        ActivityMap(route, Modifier.fillMaxWidth(), height = MAP_HEIGHT, gaps = state.routeGaps, highlight = state.highlight)
    }
    CreatePlaceNotices(
        duplicatesHeading = stringResource(Res.string.segment_create_duplicates),
        duplicates = state.duplicates.map { CreateSegmentTexts.duplicate(it, units).string() }.toImmutableList(),
        onOpenDuplicate = { state.eventSink(CreateSegmentEvent.OpenSegment(state.duplicates[it].uri)) },
        limitText = if (state.limitReached) stringResource(Res.string.segment_create_limit) else null,
        error = state.actionError,
    )
    Strips(state)
}

/** The stretch's Length and where it starts along the route, as Stat Blocks under the map. */
@Composable
private fun Figures(state: CreateSegmentState) {
    val figures = CreateSegmentTexts.figures(state, LocalUnitSystem.current)
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp).testTag(CreateSegmentTags.FIGURES)) {
        figures.forEach { figure ->
            AppStat(
                figure.value.string(),
                figure.label.string(),
                Modifier.weight(1f),
                valueStyle = MaterialTheme.typography.titleMedium,
                horizontalAlignment = Alignment.CenterHorizontally,
            )
        }
    }
}

/** Stretch, Name and Who sees it, one open at a time; a stretch that can't be a segment says why in red under its row. */
@Composable
private fun Strips(state: CreateSegmentState) {
    val units = LocalUnitSystem.current
    val toggle = { strip: CreateSegmentStrip -> state.eventSink(CreateSegmentEvent.ToggleStrip(strip)) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    AppStripCard(Modifier.fillMaxWidth()) {
        AppSummaryStrip(
            title = CreateSegmentTexts.stretchTitle.string(),
            summary = null,
            isOpen = state.isOpen(CreateSegmentStrip.Stretch),
            onToggle = { toggle(CreateSegmentStrip.Stretch) },
            rowModifier = Modifier.testTag(CreateSegmentTags.STRETCH),
            trailing = { Text(CreateSegmentTexts.stretchValue(state, units).string(), style = MaterialTheme.typography.bodyLarge) },
            note =
                CreateSegmentTexts.stretchSummary(state, units)?.let { why ->
                    {
                        Text(
                            why.string(),
                            Modifier.testTag(CreateSegmentTags.STRETCH_ERROR),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                },
        ) {
            AppRangeSlider(
                value = state.start..state.end,
                onValueChange = { range -> state.eventSink(CreateSegmentEvent.SelectionChanged(range.start, range.endInclusive)) },
                valueRange = 0f..state.lengthMeters.coerceAtLeast(1f),
                enabled = !state.publishing,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AppStripDivider()
        AppSummaryStrip(
            title = CreateSegmentTexts.nameTitle(state).string(),
            summary = CreateSegmentTexts.nameSummary(state.name.text.toString()).string(),
            isOpen = state.isOpen(CreateSegmentStrip.Name),
            onToggle = { toggle(CreateSegmentStrip.Name) },
            rowModifier = Modifier.testTag(CreateSegmentTags.NAME),
        ) {
            AppTextField(
                state.name,
                label = stringResource(Res.string.segment_create_name),
                enabled = !state.publishing,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AppStripDivider()
        AppSummaryStrip(
            title = CreateSegmentTexts.visibilityTitle.string(),
            summary = CreateSegmentTexts.visibilitySummary.string(),
            isOpen = state.isOpen(CreateSegmentStrip.Visibility),
            onToggle = { toggle(CreateSegmentStrip.Visibility) },
            rowModifier = Modifier.testTag(CreateSegmentTags.VISIBILITY),
        ) {
            Text(CreateSegmentTexts.publicNote(state.namesActivity).string(), style = MaterialTheme.typography.bodyMedium, color = muted)
        }
    }
}

/** Where tests find the form's parts. */
internal object CreateSegmentTags {
    const val FIGURES = "create-segment-figures"
    const val STRETCH = "create-segment-stretch"
    const val STRETCH_ERROR = "create-segment-stretch-error"
    const val NAME = "create-segment-name"
    const val VISIBILITY = "create-segment-visibility"
}

private val MAP_HEIGHT = 200.dp
