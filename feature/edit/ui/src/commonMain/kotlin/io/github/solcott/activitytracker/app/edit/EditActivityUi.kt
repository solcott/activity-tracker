package io.github.solcott.activitytracker.app.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.record.ActivityTypePicker
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.ActivityFormDiveSiteStrip
import io.github.solcott.activitytracker.app.ui.ActivityFormGearStrip
import io.github.solcott.activitytracker.app.ui.ActivityFormPhotosStrip
import io.github.solcott.activitytracker.app.ui.ActivityFormSport
import io.github.solcott.activitytracker.app.ui.ActivityFormSportStrip
import io.github.solcott.activitytracker.app.ui.ActivityFormTags
import io.github.solcott.activitytracker.app.ui.ActivityFormTitleStrip
import io.github.solcott.activitytracker.app.ui.AudienceMark
import io.github.solcott.activitytracker.app.ui.ChoiceOptions
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.RouteMapTile
import io.github.solcott.activitytracker.app.ui.adaptive.AppAlertDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppDialogAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitch
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.activity_visibility_narrowing_body
import io.github.solcott.activitytracker.composeApp.resources.activity_visibility_narrowing_confirm
import io.github.solcott.activitytracker.composeApp.resources.activity_visibility_narrowing_title
import io.github.solcott.activitytracker.composeApp.resources.core_charts_widening_confirm
import io.github.solcott.activitytracker.composeApp.resources.core_charts_widening_title
import io.github.solcott.activitytracker.composeApp.resources.edit_activity_title
import io.github.solcott.activitytracker.composeApp.resources.edit_discard
import io.github.solcott.activitytracker.composeApp.resources.edit_discard_message
import io.github.solcott.activitytracker.composeApp.resources.edit_discard_title
import io.github.solcott.activitytracker.composeApp.resources.edit_leaderboard_exclusion
import io.github.solcott.activitytracker.composeApp.resources.edit_leaderboard_exclusion_help
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Edit activity (DESIGN.md "Edit activity"): three headed cards by what each changes (About it, Who sees it, The recording), every strip
 * and row folded to one line, with Save in [AppSaveBar] naming what changed: at the bottom, or at the top of the side pane over the
 * activity as its audience will see it in an Expanded window.
 */
@CircuitInject(EditActivityScreen::class, SessionScope::class)
@Composable
fun EditActivityUi(state: EditActivityState, modifier: Modifier = Modifier) {
    WithWindowWidth(modifier) { width ->
        val wide = width == WindowWidth.Expanded
        val scrollBehavior = rememberAppTopBarScrollBehavior()
        AppScaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                AppTopBar(
                    title = stringResource(Res.string.edit_activity_title),
                    onBack = { state.eventSink(EditActivityEvent.Back) },
                    scrollBehavior = scrollBehavior,
                )
            },
            bottomBar = { if (!wide && state.content.data != null && state.details != null) SaveBar(state, inPane = false) },
        ) { padding ->
            ContentStateLayout(
                state.content,
                UiError.Kind.LoadActivity,
                { state.eventSink(EditActivityEvent.Retry) },
                contentPadding = padding,
            ) {
                if (wide) {
                    Row(Modifier.fillMaxSize()) {
                        ReadableScrollColumn(padding, Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(CARD_GAP)) {
                            Cards(state)
                        }
                        Column(
                            Modifier.width(SidePaneWidth)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(padding)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(CARD_GAP),
                        ) {
                            SaveBar(state, inPane = true)
                            state.preview?.let { Preview(it) }
                        }
                    }
                } else {
                    ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(CARD_GAP)) { Cards(state) }
                }
            }
        }
    }
    Dialogs(state)
}

@Composable
private fun SaveBar(state: EditActivityState, inPane: Boolean) {
    AppSaveBar(
        title = EditActivityTexts.changesTitle(state.changes).string(),
        line = EditActivityTexts.changesLine(state.changes).string(),
        saveLabel = LabelText.save(state.saving).string(),
        onSave = { state.eventSink(EditActivityEvent.Save) },
        enabled = state.canSave,
        inPane = inPane,
    )
}

/** The three cards, then why a save failed. */
@Composable
private fun ColumnScope.Cards(state: EditActivityState) {
    val details = state.details ?: return
    val sport = state.sport ?: return
    val enabled = !state.saving
    // One strip open at a time across the page, as on the activity form.
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val toggle = { strip: String -> open = if (open == strip) null else strip }

    Column {
        AppSectionHeader(EditActivityTexts.aboutTitle.string())
        AppStripCard(Modifier.testTag(EditActivityTags.ABOUT)) {
            ActivityFormSportStrip(
                ActivityFormSport(LabelText.activityType(sport.selected), type = sport.selected) {
                    ActivityTypePicker(sport, enabled = enabled)
                },
                open == ActivityFormTags.SPORT,
                onToggle = { toggle(ActivityFormTags.SPORT) },
            )
            AppStripDivider()
            ActivityFormTitleStrip(
                state.title,
                LabelText.activityType(sport.selected),
                details,
                // A title or description past its limit keeps its strip open, so what holds Save back stays in view.
                open == ActivityFormTags.TITLE || !state.textsFit,
                enabled,
                onToggle = { toggle(ActivityFormTags.TITLE) },
                withDiveSite = false,
            )
            AppStripDivider()
            ActivityFormPhotosStrip(details, open == ActivityFormTags.PHOTOS, enabled, onToggle = { toggle(ActivityFormTags.PHOTOS) })
            state.gear?.let {
                AppStripDivider()
                ActivityFormGearStrip(it, enabled)
            }
            details.diveSite?.let {
                AppStripDivider()
                ActivityFormDiveSiteStrip(
                    it,
                    open == ActivityFormTags.DIVE_SITE,
                    enabled,
                    onToggle = { toggle(ActivityFormTags.DIVE_SITE) },
                )
            }
        }
    }
    state.visibility?.let { Audience(it, enabled, open) { strip -> toggle(strip) } }
    state.recording?.let { Recording(it, state.leaderboardExclusion, enabled, state.eventSink) }
        ?: state.leaderboardExclusion?.let { Recording(null, it, enabled, state.eventSink) }
    state.error?.let { ErrorText(it) }
}

/** Who sees it: the activity's audience, then a row per detail category with its audience mark, each opening to its choices. */
@Composable
private fun Audience(fields: VisibilityFields, enabled: Boolean, open: String?, toggle: (String) -> Unit) {
    val canChoose = enabled && fields.canChoose
    Column {
        AppSectionHeader(EditActivityTexts.audienceTitle.string())
        AppStripCard(Modifier.testTag(EditActivityTags.AUDIENCE)) {
            AppSummaryStrip(
                EditActivityTexts.activityAudienceTitle.string(),
                LabelText.visibility(fields.activity).string(),
                isOpen = open == ACTIVITY_STRIP,
                onToggle = { toggle(ACTIVITY_STRIP) },
            ) {
                ChoiceOptions(
                    EditActivityTexts.activityOptions(fields).toImmutableList(),
                    fields.activity,
                    onSelect = { fields.eventSink(VisibilityEvent.ActivityChanged(it)) },
                    enabled = canChoose,
                )
            }
            fields.categories.forEach { category ->
                AppStripDivider()
                val key = CATEGORY_STRIP + category.category
                AppSummaryStrip(
                    VisibilityTexts.categoryName(fields, category.category).string(),
                    null,
                    isOpen = open == key,
                    onToggle = { toggle(key) },
                    trailing = {
                        AudienceMark(
                            VisibilityTexts.mark(category.visibility).string(),
                            VisibilityTexts.markDescription(category.visibility).string(),
                            VisibilityTexts.markIcon(category.visibility),
                        )
                    },
                ) {
                    VisibilityTexts.categoryHelp(category.category)?.let {
                        Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    ChoiceOptions(
                        EditActivityTexts.categoryOptions(fields).toImmutableList(),
                        category.visibility,
                        onSelect = { fields.eventSink(VisibilityEvent.CategoryChanged(category.category, it)) },
                        enabled = canChoose,
                    )
                }
            }
            // Offered to an athlete in a club, or while the activity is kept off (clubs/club-feed); saved with the rest.
            fields.clubsShown?.let { shown ->
                AppStripDivider()
                AppSwitchRow(
                    ActivityFormTexts.clubsShownTitle.string(),
                    shown,
                    onCheckedChange = { fields.eventSink(VisibilityEvent.ClubsShownChanged(it)) },
                    summary = ActivityFormTexts.clubsShownHelp.string(),
                    enabled = enabled,
                    placement = HighlightPlacement.Fill,
                )
            }
        }
        AppSectionFooter(VisibilityTexts.activityNote(fields).string(), Modifier.padding(top = 8.dp))
    }
}

/**
 * The recording: Trim, Combine and People where offered, each with its state on one line, unavailable under "Save your changes first" while
 * anything is unsaved, then the leaderboards switch.
 */
@Composable
private fun Recording(recording: EditRecording?, excluded: Boolean?, enabled: Boolean, eventSink: (EditActivityEvent) -> Unit) {
    val units = LocalUnitSystem.current
    val rowsEnabled = enabled && recording?.locked != true
    Column {
        AppSectionHeader(EditActivityTexts.recordingTitle.string())
        AppStripCard(Modifier.testTag(EditActivityTags.RECORDING)) {
            val links = recording?.let { recordingLinks(it, units) }.orEmpty()
            links.forEachIndexed { index, link ->
                if (index > 0) AppStripDivider()
                AppListRow(
                    link.title.string(),
                    Modifier.testTag(link.tag),
                    summary = link.summary?.string(),
                    onClick = { eventSink(link.event) },
                    enabled = rowsEnabled,
                    placement = HighlightPlacement.Fill,
                    trailing = { RowChevron() },
                )
            }
            excluded?.let {
                if (links.isNotEmpty()) AppStripDivider()
                LeaderboardExclusion(it, enabled, eventSink)
            }
        }
        if (recording?.locked == true) {
            AppSectionFooter(EditActivityTexts.saveFirst.string(), Modifier.padding(top = 8.dp).testTag(EditActivityTags.SAVE_FIRST))
        }
    }
}

/** A row of The recording that opens a page: its title, test tag, state on one line and the event that opens it. */
private class RecordingLink(val title: AppText, val tag: String, val summary: AppText?, val event: EditActivityEvent)

/** The pages [recording] offers, in order: Trim, Combine, People. */
private fun recordingLinks(recording: EditRecording, units: UnitSystem): List<RecordingLink> = buildList {
    if (recording.offersTrim) {
        add(RecordingLink(EditActivityTexts.trimTitle, EditActivityTags.TRIM, recording.trimSummary(units), EditActivityEvent.OpenTrim))
    }
    if (recording.offersCombine) {
        add(
            RecordingLink(
                EditActivityTexts.combineTitle,
                EditActivityTags.COMBINE,
                recording.combineSummary(),
                EditActivityEvent.OpenCombine,
            ),
        )
    }
    if (recording.offersPeople) {
        add(RecordingLink(EditActivityTexts.peopleTitle, EditActivityTags.PEOPLE, recording.peopleSummary(), EditActivityEvent.OpenPeople))
    }
}

/** A recording row's chevron: it opens a page. */
@Composable
private fun RowChevron() {
    PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Whether segment leaderboards leave this activity out, for a group ride or a stretch in a car: a switch row filling the card. */
@Composable
private fun LeaderboardExclusion(excluded: Boolean, enabled: Boolean, eventSink: (EditActivityEvent) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .highlight(placement = HighlightPlacement.Fill)
            .toggleable(excluded, enabled = enabled, role = Role.Switch) { eventSink(EditActivityEvent.LeaderboardExclusionChanged(it)) }
            .highlightInset(placement = HighlightPlacement.Fill),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(Res.string.edit_leaderboard_exclusion),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            )
            Text(
                stringResource(Res.string.edit_leaderboard_exclusion_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AppSwitch(excluded, onCheckedChange = null, enabled = enabled)
    }
}

/** The activity as its audience will see it: its map while Map is as wide as the activity, its title, start and first three figures. */
@Composable
private fun Preview(preview: EditPreview) {
    val units = LocalUnitSystem.current
    Column(Modifier.testTag(EditActivityTags.PREVIEW)) {
        AppSectionHeader(preview.heading.string(), inset = 0.dp)
        AppCard(Modifier.fillMaxWidth()) {
            Column {
                val polyline = preview.activity.record.polyline
                if (preview.showsMap && polyline != null) {
                    RouteMapTile(polyline, PREVIEW_MAP_HEIGHT, preview.activity.record.polylineGaps?.toImmutableList())
                }
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    preview.start(LocalClock.current.now(), LocalTimeZone.current)?.let {
                        Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(preview.title().string(), style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        preview.stats(units).forEach { AppStat(it.value.string(), it.label.string(), Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** The questions Edit asks: dropping unsaved changes, narrowing a public activity, and widening an older activity's core charts. */
@Composable
private fun Dialogs(state: EditActivityState) {
    if (state.confirmDiscard) {
        AppAlertDialog(
            title = stringResource(Res.string.edit_discard_title),
            message = stringResource(Res.string.edit_discard_message),
            actions =
                persistentListOf(
                    AppDialogAction(stringResource(Res.string.edit_discard), destructive = true) {
                        state.eventSink(EditActivityEvent.Discard)
                    },
                ),
            cancelLabel = stringResource(Res.string.action_cancel),
            onDismiss = { state.eventSink(EditActivityEvent.KeepEditing) },
        )
    }
    if (state.confirmNarrowing) {
        AppAlertDialog(
            title = stringResource(Res.string.activity_visibility_narrowing_title),
            message = stringResource(Res.string.activity_visibility_narrowing_body),
            actions =
                persistentListOf(
                    AppDialogAction(stringResource(Res.string.activity_visibility_narrowing_confirm)) {
                        state.eventSink(EditActivityEvent.ConfirmNarrowing)
                    },
                ),
            cancelLabel = stringResource(Res.string.action_cancel),
            onDismiss = { state.eventSink(EditActivityEvent.CancelNarrowing) },
        )
    }
    state.confirmCoreCharts?.let { visibility ->
        AppAlertDialog(
            title = stringResource(Res.string.core_charts_widening_title),
            message = EditActivityTexts.coreChartsBody(visibility).string(),
            actions =
                persistentListOf(
                    AppDialogAction(stringResource(Res.string.core_charts_widening_confirm)) {
                        state.eventSink(EditActivityEvent.ConfirmCoreCharts)
                    },
                ),
            cancelLabel = stringResource(Res.string.action_cancel),
            onDismiss = { state.eventSink(EditActivityEvent.CancelCoreCharts) },
        )
    }
}

private const val ACTIVITY_STRIP = "edit_audience_activity"
private const val CATEGORY_STRIP = "edit_audience_"
private val CARD_GAP = 12.dp
private val PREVIEW_MAP_HEIGHT = 160.dp
