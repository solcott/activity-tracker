package io.github.solcott.activitytracker.app.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.record.ActivityTypePicker
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.ActivityFormCragStrip
import io.github.solcott.activitytracker.app.ui.ActivityFormDiveSiteStrip
import io.github.solcott.activitytracker.app.ui.ActivityFormDiveStrip
import io.github.solcott.activitytracker.app.ui.ActivityFormDiveTags
import io.github.solcott.activitytracker.app.ui.ActivityFormGearStrip
import io.github.solcott.activitytracker.app.ui.ActivityFormLengthsStrip
import io.github.solcott.activitytracker.app.ui.ActivityFormLengthsTags
import io.github.solcott.activitytracker.app.ui.ActivityFormPhotosStrip
import io.github.solcott.activitytracker.app.ui.ActivityFormPoolStrip
import io.github.solcott.activitytracker.app.ui.ActivityFormPoolTags
import io.github.solcott.activitytracker.app.ui.ActivityFormSetsStrip
import io.github.solcott.activitytracker.app.ui.ActivityFormSetsTags
import io.github.solcott.activitytracker.app.ui.ActivityFormSport
import io.github.solcott.activitytracker.app.ui.ActivityFormSportStrip
import io.github.solcott.activitytracker.app.ui.ActivityFormTags
import io.github.solcott.activitytracker.app.ui.ActivityFormTicksStrip
import io.github.solcott.activitytracker.app.ui.ActivityFormTicksTags
import io.github.solcott.activitytracker.app.ui.ActivityFormTitleStrip
import io.github.solcott.activitytracker.app.ui.ActivityFormVenueStrip
import io.github.solcott.activitytracker.app.ui.AudienceMark
import io.github.solcott.activitytracker.app.ui.ChoiceOptions
import io.github.solcott.activitytracker.app.ui.DiscardChangesDialog
import io.github.solcott.activitytracker.app.ui.EditFormCardGap
import io.github.solcott.activitytracker.app.ui.EditFormScaffold
import io.github.solcott.activitytracker.app.ui.EntryStrips
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.KeptPublicNote
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.RouteMapTile
import io.github.solcott.activitytracker.app.ui.RowChevron
import io.github.solcott.activitytracker.app.ui.SignInAgainNoticeUi
import io.github.solcott.activitytracker.app.ui.UnseenMentionsUnder
import io.github.solcott.activitytracker.app.ui.WithPhotoReminder
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitch
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppTile
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.core_charts_widening_confirm
import io.github.solcott.activitytracker.composeApp.resources.core_charts_widening_title
import io.github.solcott.activitytracker.composeApp.resources.edit_activity_title
import io.github.solcott.activitytracker.composeApp.resources.edit_leaderboard_exclusion
import io.github.solcott.activitytracker.composeApp.resources.edit_leaderboard_exclusion_help
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Edit activity (DESIGN.md "Edit activity"): three named groups by what each changes (About it, Who sees it, The recording), every strip
 * and row folded to one line, with Save in [AppSaveBar] naming what changed: at the bottom, or at the top of the side pane over the
 * activity as its audience will see it in an Expanded window.
 */
@CircuitInject(EditActivityScreen::class, SessionScope::class)
@Composable
fun EditActivityUi(state: EditActivityState, modifier: Modifier = Modifier) {
    EditFormScaffold(
        title = stringResource(Res.string.edit_activity_title),
        onBack = { state.eventSink(EditActivityEvent.Back) },
        content = state.content,
        loadError = UiError.Kind.LoadActivity,
        onRetry = { state.eventSink(EditActivityEvent.Retry) },
        showsSaveBar = state.showsSaveBar,
        saveBar = { inPane -> SaveBar(state, inPane) },
        modifier = modifier,
        pane = { state.preview?.let { Preview(it) } },
        mentions = state.details?.mentions,
    ) {
        Groups(state)
    }
    Dialogs(state)
}

@Composable
private fun SaveBar(state: EditActivityState, inPane: Boolean) =
    WithPhotoReminder(state.details?.descriptions, inPane = inPane) {
        AppSaveBar(
            title = state.changesTitle.string(),
            line = state.changesLine.string(),
            saveLabel = LabelText.save(state.saving).string(),
            onSave = { state.eventSink(EditActivityEvent.Save) },
            enabled = state.canSave,
            inPane = inPane,
        )
    }

/** A save refused for a permission the session lacks, as the notice with Sign in again; the three groups; then why a save failed. */
@Composable
private fun ColumnScope.Groups(state: EditActivityState) {
    val details = state.details ?: return
    val sport = state.sport ?: return
    val enabled = !state.saving
    // One strip open at a time across the page, as on the activity form.
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val toggle = { strip: String -> open = if (open == strip) null else strip }

    state.signInAgainNotice?.let { SignInAgainNoticeUi(it, { state.eventSink(EditActivityEvent.SignInAgain) }) }

    AppGroup(
        Modifier.testTag(EditActivityTags.ABOUT),
        title = EditActivityTexts.aboutTitle.string(),
        top = 0.dp,
        inset = 0.dp,
    ) {
        ActivityFormSportStrip(
            ActivityFormSport(LabelText.activityType(sport.selected), type = sport.selected) {
                ActivityTypePicker(sport, enabled = enabled)
            },
            open == ActivityFormTags.SPORT,
            onToggle = { toggle(ActivityFormTags.SPORT) },
        )
        // When a manual entry happened and its figures (record/manual-entry).
        EntryStrips(state.entry, open, enabled, toggle)
        AppStripDivider()
        ActivityFormTitleStrip(
            state.title,
            LabelText.activityType(sport.selected),
            details,
            open == ActivityFormTags.TITLE || state.keepsTitleOpen,
            enabled,
            onToggle = { toggle(ActivityFormTags.TITLE) },
        )
        SportStrips(state, open, enabled, toggle)
        AppStripDivider()
        ActivityFormPhotosStrip(details, open == ActivityFormTags.PHOTOS, enabled, onToggle = { toggle(ActivityFormTags.PHOTOS) })
        state.gear?.let {
            AppStripDivider()
            ActivityFormGearStrip(it, enabled)
        }
        DiveStrips(state, open, enabled, toggle)
    }
    state.visibility?.let { Audience(it, state.visibilityWaiting, enabled, open) { strip -> toggle(strip) } }
    state.recording?.let { Recording(it, state.leaderboardExclusion, enabled, state.eventSink) }
        ?: state.leaderboardExclusion?.let { Recording(null, it, enabled, state.eventSink) }
    // Any other failure says why under the groups; a refused permission is the notice above them.
    if (state.signInAgainNotice == null) state.error?.let { ErrorText(it) }
}

/** A dive's site, then a typed dive's figures and tanks (feed/dive-editor). */
@Composable
private fun DiveStrips(state: EditActivityState, open: String?, enabled: Boolean, toggle: (String) -> Unit) {
    state.details?.diveSite?.let {
        AppStripDivider()
        ActivityFormDiveSiteStrip(it, open == ActivityFormTags.DIVE_SITE, enabled, onToggle = { toggle(ActivityFormTags.DIVE_SITE) })
    }
    state.entry?.dive?.let {
        AppStripDivider()
        ActivityFormDiveStrip(it, open == ActivityFormDiveTags.STRIP, enabled, onToggle = { toggle(ActivityFormDiveTags.STRIP) })
    }
}

/**
 * What the sport adds after Title: a climb's crag and ticks (sites/crags, climbing/route-ticks), an indoor session's venue (sites/venues)
 * and a typed swim's pool (record/manual-entry) or a recorded one's lengths (feed/length-editor), a workout's sets (feed/set-editor).
 */
@Composable
private fun SportStrips(state: EditActivityState, open: String?, enabled: Boolean, toggle: (String) -> Unit) {
    // A climb's crag, after Title (sites/crags).
    state.crag?.let {
        AppStripDivider()
        ActivityFormCragStrip(it, open == ActivityFormTags.CRAG, enabled, onToggle = { toggle(ActivityFormTags.CRAG) })
    }
    // An outdoor climb's ticks, under Crag (climbing/route-ticks).
    state.ticks?.let {
        AppStripDivider()
        ActivityFormTicksStrip(
            it,
            open == ActivityFormTicksTags.STRIP,
            enabled,
            onToggle = { toggle(ActivityFormTicksTags.STRIP) },
        )
    }
    // An indoor session's venue, after Title and a climb's crag (sites/venues).
    state.venue?.let {
        AppStripDivider()
        ActivityFormVenueStrip(it, open == ActivityFormTags.VENUE, enabled, onToggle = { toggle(ActivityFormTags.VENUE) })
    }
    // A typed swim's pool and lengths, after its venue (record/manual-entry).
    state.entry?.pool?.let {
        AppStripDivider()
        ActivityFormPoolStrip(it, open == ActivityFormPoolTags.STRIP, enabled, onToggle = { toggle(ActivityFormPoolTags.STRIP) })
    }
    // A recorded swim's lengths, in the same place (feed/length-editor).
    state.lengths?.let {
        AppStripDivider()
        ActivityFormLengthsStrip(it, open == ActivityFormLengthsTags.STRIP, enabled, onToggle = { toggle(ActivityFormLengthsTags.STRIP) })
    }
    // A workout's sets (feed/set-editor).
    state.sets?.let {
        AppStripDivider()
        ActivityFormSetsStrip(it, open == ActivityFormSetsTags.STRIP, enabled, onToggle = { toggle(ActivityFormSetsTags.STRIP) })
    }
}

/**
 * Who sees it: the activity's audience, then a row per detail category with its audience mark, each opening to its choices; and, while
 * [waiting], that a change saved earlier hasn't uploaded yet.
 */
@Composable
private fun Audience(fields: VisibilityFields, waiting: Boolean, enabled: Boolean, open: String?, toggle: (String) -> Unit) {
    val canChoose = enabled && fields.canChoose
    AppGroup(
        Modifier.testTag(EditActivityTags.AUDIENCE),
        title = EditActivityTexts.audienceTitle.string(),
        top = PageRhythm.SectionGap - EditFormCardGap,
        inset = 0.dp,
    ) {
        AppSummaryStrip(
            EditActivityTexts.activityAudienceTitle.string(),
            LabelText.visibility(fields.activity).string(),
            isOpen = open == ACTIVITY_STRIP,
            onToggle = { toggle(ACTIVITY_STRIP) },
        ) {
            UnseenMentionsUnder(fields, gap = 12.dp) {
                ChoiceOptions(
                    EditActivityTexts.activityOptions(fields).toImmutableList(),
                    fields.activity,
                    onSelect = { fields.eventSink(VisibilityEvent.ActivityChanged(it)) },
                    enabled = canChoose,
                )
            }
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
                placement = HighlightPlacement.Row,
            )
        }
        // Another app's public copy stays whatever is chosen here (feed/formy-adoption): said first, under the rows.
        KeptPublicNote(fields, Modifier.padding(top = 8.dp))
        AppSectionFooter(VisibilityTexts.activityNote(fields).string(), Modifier.padding(top = 8.dp), inset = 0.dp)
        if (waiting) {
            AppSectionFooter(
                EditActivityTexts.visibilityWaiting.string(),
                Modifier.padding(top = 4.dp).testTag(EditActivityTags.VISIBILITY_WAITING),
                inset = 0.dp,
            )
        }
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
    AppGroup(
        Modifier.testTag(EditActivityTags.RECORDING),
        title = EditActivityTexts.recordingTitle.string(),
        top = PageRhythm.SectionGap - EditFormCardGap,
        inset = 0.dp,
    ) {
        val links = recording?.let { recordingLinks(it, units) }.orEmpty()
        AppStripRows(links) { _, link ->
            AppListRow(
                link.title.string(),
                Modifier.testTag(link.tag),
                summary = link.summary?.string(),
                onClick = { eventSink(link.event) },
                enabled = rowsEnabled,
                placement = HighlightPlacement.Row,
                trailing = { RowChevron() },
            )
        }
        excluded?.let {
            if (links.isNotEmpty()) AppStripDivider()
            LeaderboardExclusion(it, enabled, eventSink)
        }
        if (recording?.locked == true) {
            AppSectionFooter(
                EditActivityTexts.saveFirst.string(),
                Modifier.padding(top = 8.dp).testTag(EditActivityTags.SAVE_FIRST),
                inset = 0.dp,
            )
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

/** Whether segment leaderboards leave this activity out, for a group ride or a stretch in a car: a switch row. */
@Composable
private fun LeaderboardExclusion(excluded: Boolean, enabled: Boolean, eventSink: (EditActivityEvent) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .highlight(placement = HighlightPlacement.Row)
            .toggleable(excluded, enabled = enabled, role = Role.Switch) { eventSink(EditActivityEvent.LeaderboardExclusionChanged(it)) }
            .highlightInset(placement = HighlightPlacement.Row),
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
    AppGroup(
        Modifier.testTag(EditActivityTags.PREVIEW),
        title = preview.heading.string(),
        top = PageRhythm.SectionGap - EditFormCardGap,
        inset = 0.dp,
    ) {
        AppTile {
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
    DiscardChangesDialog(state)
    if (state.confirmNarrowing) NarrowingDialog(state)
    state.confirmCoreCharts?.let { visibility ->
        AppConfirmDialog(
            title = stringResource(Res.string.core_charts_widening_title),
            message = EditActivityTexts.coreChartsBody(visibility).string(),
            confirmLabel = stringResource(Res.string.core_charts_widening_confirm),
            destructive = false,
            onConfirm = {
                state.eventSink(EditActivityEvent.ConfirmCoreCharts)
            },
            onDismiss = { state.eventSink(EditActivityEvent.CancelCoreCharts) },
        )
    }
}

private const val ACTIVITY_STRIP = "edit_audience_activity"
private const val CATEGORY_STRIP = "edit_audience_"
private val PREVIEW_MAP_HEIGHT = 160.dp
