package io.github.solcott.activitytracker.app.site

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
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
import io.github.solcott.activitytracker.app.segment.CreatePlaceNameStrip
import io.github.solcott.activitytracker.app.segment.CreatePlaceNotices
import io.github.solcott.activitytracker.app.segment.CreatePlaceTexts
import io.github.solcott.activitytracker.app.segment.CreatePlaceVisibilityStrip
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.EditFormScaffold
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.PublishBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppSlider
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.create_dive_site_duplicates
import io.github.solcott.activitytracker.composeApp.resources.create_dive_site_limit
import io.github.solcott.activitytracker.composeApp.resources.create_dive_site_name
import io.github.solcott.activitytracker.composeApp.resources.create_dive_site_title
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.currentName
import kotlin.math.roundToInt
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Creating a dive site from one's own dive (dive-sites/site-creation; DESIGN.md "Save bar"): the site's ring on a map card, any notice
 * above the strips, then Radius (open at first, with its slider), Name and Who sees it, and Publish in the bar at the thumb saying what
 * goes public (wide, atop the side pane beside the form); or why this dive can't give one.
 */
@CircuitInject(CreateSiteScreen::class, SessionScope::class)
@Composable
fun CreateSiteUi(state: CreateSiteState, modifier: Modifier = Modifier) {
    EditFormScaffold(
        title = stringResource(Res.string.create_dive_site_title),
        onBack = { state.eventSink(CreateSiteEvent.Back) },
        content = state.content,
        loadError = state.loadErrorKind,
        onRetry = { state.eventSink(CreateSiteEvent.Retry) },
        showsSaveBar = state.showsForm,
        saveBar = { inPane -> PublishBar(state, onPublish = { state.eventSink(CreateSiteEvent.Publish) }, inPane = inPane) },
        modifier = modifier,
    ) {
        val unavailable = state.unavailable
        val outline = state.outline
        when {
            unavailable != null -> CreatePlaceMessage(CreateSiteTexts.unavailable(unavailable).string())
            outline != null -> Form(state, outline)
        }
    }
}

@Composable
private fun ColumnScope.Form(state: CreateSiteState, outline: String) {
    CreatePlaceMapCard(Modifier.fillMaxWidth()) {
        ActivityMap(outline, Modifier.fillMaxWidth(), height = MAP_HEIGHT, ends = RouteEnds.HIDDEN)
    }
    CreatePlaceNotices(
        duplicatesHeading = stringResource(Res.string.create_dive_site_duplicates),
        duplicates = state.duplicates.map { it.currentName }.toImmutableList(),
        onOpenDuplicate = { state.eventSink(CreateSiteEvent.OpenSite(state.duplicates[it].uri)) },
        limitText = if (state.limitReached) stringResource(Res.string.create_dive_site_limit) else null,
        error = state.actionError,
    )
    Strips(state)
}

/** Radius, Name and Who sees it, one open at a time. */
@Composable
private fun Strips(state: CreateSiteState) {
    val units = LocalUnitSystem.current
    val toggle = { strip: CreateSiteStrip -> state.eventSink(CreateSiteEvent.ToggleStrip(strip)) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    AppStripCard(Modifier.fillMaxWidth()) {
        AppSummaryStrip(
            title = CreateSiteTexts.radiusTitle.string(),
            summary = null,
            isOpen = state.isOpen(CreateSiteStrip.Radius),
            onToggle = { toggle(CreateSiteStrip.Radius) },
            rowModifier = Modifier.testTag(CreateSiteTags.RADIUS),
            trailing = { Text(CreateSiteTexts.radiusValue(state.radius, units).string(), style = MaterialTheme.typography.bodyLarge) },
        ) {
            AppSlider(
                value = state.radius.toFloat(),
                onValueChange = { state.eventSink(CreateSiteEvent.RadiusChanged(it.roundToInt())) },
                valueRange = state.minRadius.toFloat()..state.maxRadius.toFloat(),
                enabled = !state.publishing,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(CreateSiteTexts.radiusHelp.string(), style = MaterialTheme.typography.bodySmall, color = muted)
        }
        AppStripDivider()
        CreatePlaceNameStrip(
            title = CreatePlaceTexts.nameTitle.string(),
            name = state.name,
            fieldLabel = stringResource(Res.string.create_dive_site_name),
            isOpen = state.isOpen(CreateSiteStrip.Name),
            onToggle = { toggle(CreateSiteStrip.Name) },
            enabled = !state.publishing,
            modifier = Modifier.testTag(CreateSiteTags.NAME),
        )
        AppStripDivider()
        CreatePlaceVisibilityStrip(
            summary = CreateSiteTexts.visibilitySummary.string(),
            note = CreateSiteTexts.publicNote(state.namesDive).string(),
            isOpen = state.isOpen(CreateSiteStrip.Visibility),
            onToggle = { toggle(CreateSiteStrip.Visibility) },
            modifier = Modifier.testTag(CreateSiteTags.VISIBILITY),
        )
    }
}

/** Where tests find the form's strips. */
internal object CreateSiteTags {
    const val RADIUS = "create-dive-site-radius"
    const val NAME = "create-dive-site-name"
    const val VISIBILITY = "create-dive-site-visibility"
}

private val MAP_HEIGHT = 200.dp
