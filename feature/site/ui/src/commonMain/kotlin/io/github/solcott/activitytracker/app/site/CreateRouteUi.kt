package io.github.solcott.activitytracker.app.site

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.then
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.segment.CreatePlaceNameStrip
import io.github.solcott.activitytracker.app.segment.CreatePlaceNotices
import io.github.solcott.activitytracker.app.segment.CreatePlaceTexts
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.EditFormScaffold
import io.github.solcott.activitytracker.app.ui.PublishBar
import io.github.solcott.activitytracker.app.ui.RouteRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.textfield.TextFieldState
import kotlinx.collections.immutable.persistentListOf

/**
 * Adding a missing route (climbing/route-records; DESIGN.md "Save bar"): any notice above the strips (the route already at the crag, with
 * Tick this instead), then Name (open at first), Style, Grade and Length, and Publish in the bar saying what it publishes.
 */
@CircuitInject(CreateRouteScreen::class, SessionScope::class)
@Composable
fun CreateRouteUi(state: CreateRouteState, modifier: Modifier = Modifier) {
    EditFormScaffold(
        title = AppText.named("route_create_title").string(),
        onBack = { state.eventSink(CreateRouteEvent.Back) },
        content = state.content,
        loadError = UiError.Kind.LoadCragRoutes,
        onRetry = { state.eventSink(CreateRouteEvent.Retry) },
        showsSaveBar = true,
        saveBar = { inPane -> PublishBar(state, onPublish = { state.eventSink(CreateRouteEvent.Publish) }, inPane = inPane) },
        modifier = modifier,
    ) {
        Notices(state)
        Strips(state)
        Text(
            AppText.named("route_create_public").string(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The route already at the crag under this name, each with Tick this instead; today's allowance used; a failed check or publish. */
@Composable
private fun ColumnScope.Notices(state: CreateRouteState) {
    if (state.duplicates.isNotEmpty()) {
        AppBanner(AppBannerTone.Info, Modifier.fillMaxWidth().testTag(CreateRouteTags.DUPLICATES)) {
            Text(AppText.named("route_create_duplicate").string(), style = MaterialTheme.typography.titleSmall)
            Text(AppText.named("route_create_duplicate_waits").string(), style = MaterialTheme.typography.bodyMedium)
            state.duplicates.forEach { route ->
                val basic = RouteTexts.basic(route)
                RouteRow(
                    basic,
                    onClick = { state.eventSink(CreateRouteEvent.OpenRoute(route)) },
                    ascents = route.ascents,
                    trailing = {
                        AppTextButton(
                            onClick = { state.eventSink(CreateRouteEvent.TickInstead(route)) },
                            modifier = Modifier.testTag(CreateRouteTags.TICK_INSTEAD),
                        ) {
                            Text(AppText.named("route_create_tick_instead").string())
                        }
                    },
                )
            }
        }
    }
    CreatePlaceNotices(
        duplicatesHeading = "",
        duplicates = persistentListOf(),
        onOpenDuplicate = {},
        limitText = if (state.limitReached) AppText.named("route_create_limit").string() else null,
        error = state.actionError,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Name, Style, Grade and Length, one open at a time. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun Strips(state: CreateRouteState) {
    val toggle = { strip: CreateRouteStrip -> state.eventSink(CreateRouteEvent.ToggleStrip(strip)) }
    val enabled = !state.publishing
    AppStripCard(Modifier.fillMaxWidth()) {
        CreatePlaceNameStrip(
            title = CreatePlaceTexts.nameTitle.string(),
            name = state.name,
            fieldLabel = AppText.named("route_create_name").string(),
            isOpen = state.isOpen(CreateRouteStrip.Name),
            onToggle = { toggle(CreateRouteStrip.Name) },
            enabled = enabled,
            modifier = Modifier.testTag(CreateRouteTags.NAME),
        )
        AppStripDivider()
        AppSummaryStrip(
            title = AppText.named("route_create_style").string(),
            summary = state.styleSummary.string(),
            isOpen = state.isOpen(CreateRouteStrip.Style),
            onToggle = { toggle(CreateRouteStrip.Style) },
            rowModifier = Modifier.testTag(CreateRouteTags.STYLE),
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.styles.forEach { style ->
                    AppFilterChip(
                        selected = style == state.style,
                        onClick = { state.eventSink(CreateRouteEvent.StyleChosen(style)) },
                        label = { Text(state.styleLabel(style).string()) },
                        enabled = enabled,
                    )
                }
            }
        }
        AppStripDivider()
        AppSummaryStrip(
            title = AppText.named("route_create_grade").string(),
            summary = state.gradeSummary.string(),
            isOpen = state.isOpen(CreateRouteStrip.Grade),
            onToggle = { toggle(CreateRouteStrip.Grade) },
            rowModifier = Modifier.testTag(CreateRouteTags.GRADE),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(AppText.named("route_create_grade_system").string(), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.systems.forEach { system ->
                        AppFilterChip(
                            selected = system == state.gradeSystem,
                            onClick = { state.eventSink(CreateRouteEvent.SystemChosen(system)) },
                            label = { Text(RouteTexts.system(system).string()) },
                            enabled = enabled,
                        )
                    }
                }
                Text(AppText.named("route_create_grade").string(), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppFilterChip(
                        selected = state.grade == null,
                        onClick = { state.eventSink(CreateRouteEvent.GradeChosen(null)) },
                        label = { Text(RouteTexts.gradeChip(null).string()) },
                        enabled = enabled,
                    )
                    state.grades.forEach { grade ->
                        AppFilterChip(
                            selected = grade == state.grade,
                            onClick = { state.eventSink(CreateRouteEvent.GradeChosen(grade)) },
                            label = { Text(grade) },
                            enabled = enabled,
                        )
                    }
                }
            }
        }
        AppStripDivider()
        AppSummaryStrip(
            title = AppText.named("route_create_length").string(),
            summary = state.lengthSummary?.string(),
            isOpen = state.isOpen(CreateRouteStrip.Length),
            onToggle = { toggle(CreateRouteStrip.Length) },
            rowModifier = Modifier.testTag(CreateRouteTags.LENGTH),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(state.length, state.lengthLabel.string(), enabled)
                NumberField(state.pitches, AppText.named("route_create_pitches").string(), enabled)
            }
        }
    }
}

@Composable
private fun NumberField(field: TextFieldState, label: String, enabled: Boolean) {
    AppTextField(
        field,
        Modifier.fillMaxWidth(),
        label = label,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        lineLimits = TextFieldLineLimits.SingleLine,
        inputTransformation = DigitsOnly.then(InputTransformation.maxLengthReject(DIGITS)),
    )
}

/** Keeps only digits. */
private val DigitsOnly = InputTransformation {
    if (!asCharSequence().all(Char::isDigit)) revertAllChanges()
}

/** The most digits a length or pitch count takes (2,000 m). */
private const val DIGITS = 4

/** Where tests find the form's parts. */
internal object CreateRouteTags {
    const val NAME = "create-route-name"
    const val STYLE = "create-route-style"
    const val GRADE = "create-route-grade"
    const val LENGTH = "create-route-length"
    const val DUPLICATES = "create-route-duplicates"
    const val TICK_INSTEAD = "create-route-tick-instead"
}
