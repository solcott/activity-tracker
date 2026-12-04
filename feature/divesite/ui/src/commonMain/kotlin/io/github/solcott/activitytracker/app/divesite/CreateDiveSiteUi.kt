package io.github.solcott.activitytracker.app.divesite

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.RouteEnds
import io.github.solcott.activitytracker.app.segment.CreatePlaceMapCard
import io.github.solcott.activitytracker.app.segment.CreatePlaceMessage
import io.github.solcott.activitytracker.app.segment.CreatePlaceNotices
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.EditFormScaffold
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppSlider
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.create_dive_site_duplicates
import io.github.solcott.activitytracker.composeApp.resources.create_dive_site_limit
import io.github.solcott.activitytracker.composeApp.resources.create_dive_site_name
import io.github.solcott.activitytracker.composeApp.resources.create_dive_site_title
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.DiveSiteRecord
import kotlin.math.roundToInt
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Creating a dive site from one's own dive (dive-sites/site-creation; DESIGN.md "Save bar"): the site's ring on a map card, any notice
 * above the strips, then Radius (open at first, with its slider), Name and Who sees it, and Publish in the bar at the thumb saying what
 * goes public (wide, atop the side pane beside the form); or why this dive can't give one.
 */
@CircuitInject(CreateDiveSiteScreen::class, SessionScope::class)
@Composable
fun CreateDiveSiteUi(state: CreateDiveSiteState, modifier: Modifier = Modifier) {
    EditFormScaffold(
        title = stringResource(Res.string.create_dive_site_title),
        onBack = { state.eventSink(CreateDiveSiteEvent.Back) },
        content = state.content,
        loadError = state.loadErrorKind,
        onRetry = { state.eventSink(CreateDiveSiteEvent.Retry) },
        showsSaveBar = state.showsForm,
        saveBar = { inPane -> PublishBar(state, inPane) },
        modifier = modifier,
    ) {
        val unavailable = state.unavailable
        val outline = state.outline
        when {
            unavailable != null -> CreatePlaceMessage(CreateDiveSiteTexts.unavailable(unavailable).string())
            outline != null -> Form(state, outline)
        }
    }
}

@Composable
private fun PublishBar(state: CreateDiveSiteState, inPane: Boolean) {
    AppSaveBar(
        title = CreateDiveSiteTexts.barTitle.string(),
        line = CreateDiveSiteTexts.barLine(state).string(),
        saveLabel = CreateDiveSiteTexts.publish(state.publishing).string(),
        onSave = { state.eventSink(CreateDiveSiteEvent.Publish) },
        enabled = state.canPublish,
        inPane = inPane,
        busy = state.publishing,
    )
}

@Composable
private fun ColumnScope.Form(state: CreateDiveSiteState, outline: String) {
    CreatePlaceMapCard(Modifier.fillMaxWidth()) {
        ActivityMap(outline, Modifier.fillMaxWidth(), height = MAP_HEIGHT, ends = RouteEnds.HIDDEN)
    }
    CreatePlaceNotices(
        duplicatesHeading = stringResource(Res.string.create_dive_site_duplicates),
        duplicates = state.duplicates.map { it.currentName }.toImmutableList(),
        onOpenDuplicate = { state.eventSink(CreateDiveSiteEvent.OpenSite(state.duplicates[it].uri)) },
        limitText = if (state.limitReached) stringResource(Res.string.create_dive_site_limit) else null,
        error = state.actionError,
    )
    Strips(state)
}

/** Radius, Name and Who sees it, one open at a time. */
@Composable
private fun Strips(state: CreateDiveSiteState) {
    val units = LocalUnitSystem.current
    val toggle = { strip: CreateDiveSiteStrip -> state.eventSink(CreateDiveSiteEvent.ToggleStrip(strip)) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    AppStripCard(Modifier.fillMaxWidth()) {
        AppSummaryStrip(
            title = CreateDiveSiteTexts.radiusTitle.string(),
            summary = null,
            isOpen = state.isOpen(CreateDiveSiteStrip.Radius),
            onToggle = { toggle(CreateDiveSiteStrip.Radius) },
            rowModifier = Modifier.testTag(CreateDiveSiteTags.RADIUS),
            trailing = { Text(CreateDiveSiteTexts.radiusValue(state.radius, units).string(), style = MaterialTheme.typography.bodyLarge) },
        ) {
            AppSlider(
                value = state.radius.toFloat(),
                onValueChange = { state.eventSink(CreateDiveSiteEvent.RadiusChanged(it.roundToInt())) },
                valueRange = DiveSiteRecord.MIN_RADIUS.toFloat()..DiveSiteRecord.MAX_RADIUS.toFloat(),
                enabled = !state.publishing,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(CreateDiveSiteTexts.radiusHelp.string(), style = MaterialTheme.typography.bodySmall, color = muted)
        }
        AppStripDivider()
        AppSummaryStrip(
            title = CreateDiveSiteTexts.nameTitle.string(),
            summary = CreateDiveSiteTexts.nameSummary(state.name.text.toString()).string(),
            isOpen = state.isOpen(CreateDiveSiteStrip.Name),
            onToggle = { toggle(CreateDiveSiteStrip.Name) },
            rowModifier = Modifier.testTag(CreateDiveSiteTags.NAME),
        ) {
            AppTextField(
                state.name,
                label = stringResource(Res.string.create_dive_site_name),
                enabled = !state.publishing,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AppStripDivider()
        AppSummaryStrip(
            title = CreateDiveSiteTexts.visibilityTitle.string(),
            summary = CreateDiveSiteTexts.visibilitySummary.string(),
            isOpen = state.isOpen(CreateDiveSiteStrip.Visibility),
            onToggle = { toggle(CreateDiveSiteStrip.Visibility) },
            rowModifier = Modifier.testTag(CreateDiveSiteTags.VISIBILITY),
        ) {
            Text(
                CreateDiveSiteTexts.publicNote(state.namesDive).string(),
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )
        }
    }
}

/** Where tests find the form's strips. */
internal object CreateDiveSiteTags {
    const val RADIUS = "create-dive-site-radius"
    const val NAME = "create-dive-site-name"
    const val VISIBILITY = "create-dive-site-visibility"
}

private val MAP_HEIGHT = 200.dp
