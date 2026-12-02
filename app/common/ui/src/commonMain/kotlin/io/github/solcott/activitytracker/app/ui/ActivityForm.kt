package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.edit.ActivityDetailsFields
import io.github.solcott.activitytracker.app.edit.ActivityFormTexts
import io.github.solcott.activitytracker.app.edit.DetailsEvent
import io.github.solcott.activitytracker.app.record.GearField
import io.github.solcott.activitytracker.app.record.GearFieldTexts
import io.github.solcott.activitytracker.app.record.GearSheet
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.details_add_photos
import io.github.solcott.activitytracker.composeApp.resources.details_dive_site_label
import io.github.solcott.activitytracker.composeApp.resources.details_preparing_photos
import io.github.solcott.activitytracker.composeApp.resources.details_title_label
import io.github.solcott.activitytracker.textfield.TextFieldState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/** The test tags of the shared activity form's parts, for UI tests that find them by role rather than by text. */
object ActivityFormTags {
    const val FIGURES = "activity_form_figures"
    const val PHOTOS = "activity_form_photos"
    const val ADD_PHOTOS = "activity_form_add_photos"
    const val SPORT = "activity_form_sport"
    const val TITLE = "activity_form_title"
    const val GEAR = "activity_form_gear"
    const val VISIBILITY = "activity_form_visibility"
}

/**
 * The sport strip of an [ActivityForm]: what it says on its line ([summary], the sport chosen) and what it opens ([content], the host's
 * picker, since the type picker belongs to the feature that offers it). [locked] shows the line without opening, as on a recording, whose
 * sport is fixed once it starts.
 */
@Immutable class ActivityFormSport(val summary: AppText, val locked: Boolean = false, val content: @Composable ColumnScope.() -> Unit = {})

/**
 * One activity form for every way an activity comes in (DESIGN.md "Activity form"; ui/card-pages): the Save step after a recording, Manual
 * activity, a single-file import, and Edit. In order:
 * 1. a card of the activity's [map] over its [figures] (figures only when it has no route);
 * 2. Photos, from [details], with Add up to the activity's limit;
 * 3. strips for the [sport], the [title] and description (blank saves as [titlePlaceholder]), the [gear] and who sees it ([visibility]),
 *    each summarising its value on one line and opening in place.
 *
 * A form whose activity takes no photos or description (Join activity's copy, feed/activity-invites) passes no [details]: it has no Photos
 * card, and its title strip holds the title alone.
 *
 * Anything only one entry needs (a file's From card, a duplicate notice) goes above the form, never inside it. An entry whose figures the
 * athlete types (Manual's distance, time and temperature) passes them as [figureFields], drawn in the figures card in their place. Every
 * change goes to the fields' own sinks.
 */
@Composable
fun ActivityForm(
    title: TextFieldState,
    titlePlaceholder: AppText?,
    details: ActivityDetailsFields?,
    sport: ActivityFormSport?,
    modifier: Modifier = Modifier,
    figures: ImmutableList<LabeledText> = persistentListOf(),
    map: (@Composable () -> Unit)? = null,
    gear: GearField? = null,
    visibility: VisibilityFields? = null,
    enabled: Boolean = true,
    figureFields: (@Composable ColumnScope.() -> Unit)? = null,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(CARD_GAP)) {
        if (map != null || figures.isNotEmpty() || figureFields != null) FiguresCard(figures, map, figureFields)
        details?.let { PhotosCard(it, enabled) }
        var open by rememberSaveable { mutableStateOf<String?>(null) }
        fun toggle(strip: String) {
            open = if (open == strip) null else strip
        }
        AppStripCard {
            sport?.let { SportStrip(it, open == ActivityFormTags.SPORT) { toggle(ActivityFormTags.SPORT) } }
            if (sport != null) AppStripDivider()
            TitleStrip(title, titlePlaceholder, details, open == ActivityFormTags.TITLE, enabled) { toggle(ActivityFormTags.TITLE) }
            gear?.let {
                AppStripDivider()
                GearStrip(it, enabled)
            }
            visibility?.let {
                AppStripDivider()
                VisibilityStrip(it, open == ActivityFormTags.VISIBILITY, enabled) { toggle(ActivityFormTags.VISIBILITY) }
            }
        }
    }
}

/** The map (when the activity has a route) over the figures, in one card. */
@Composable
private fun FiguresCard(
    figures: ImmutableList<LabeledText>,
    map: (@Composable () -> Unit)?,
    fields: (@Composable ColumnScope.() -> Unit)?,
) {
    AppCard(Modifier.fillMaxWidth().testTag(ActivityFormTags.FIGURES)) {
        // A column, so the map sits over the figures rather than under them (a card's surface stacks what it holds).
        Column {
            map?.invoke()
            fields?.let { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = it) }
            if (figures.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    figures.forEach { AppStat(it.value.string(), it.label.string(), Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Photos: the count on the card's first line, then each photo with its remove button and the Add tile, in a row that scrolls. */
@Composable
private fun PhotosCard(fields: ActivityDetailsFields, enabled: Boolean) {
    val remaining = fields.maxMedia - fields.media.size
    val picks = rememberPhotoPicks(remaining) { fields.eventSink(DetailsEvent.PhotosPicked(it)) }
    AppCard(Modifier.fillMaxWidth().testTag(ActivityFormTags.PHOTOS)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(ActivityFormTexts.photosTitle.string(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(
                    ActivityFormTexts.photosSummary(fields).string(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                fields.media.forEachIndexed { index, media ->
                    PhotoTile(media, onRemove = { fields.eventSink(DetailsEvent.RemoveMedia(index)) }, enabled = enabled)
                }
                if (fields.canAddMedia) {
                    AddPhotosTile(
                        stringResource(Res.string.details_add_photos),
                        onClick = { picks.choose() },
                        modifier = Modifier.testTag(ActivityFormTags.ADD_PHOTOS),
                        enabled = enabled && !picks.preparing,
                        preparing = picks.preparing,
                    )
                }
            }
            if (picks.preparing) Text(stringResource(Res.string.details_preparing_photos), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SportStrip(sport: ActivityFormSport, isOpen: Boolean, onToggle: () -> Unit) {
    AppSummaryStrip(
        ActivityFormTexts.sportTitle.string(),
        sport.summary.string(),
        isOpen = isOpen && !sport.locked,
        onToggle = { if (!sport.locked) onToggle() },
        rowModifier = Modifier.testTag(ActivityFormTags.SPORT),
        content = if (sport.locked) null else sport.content,
    )
}

@Composable
private fun TitleStrip(
    title: TextFieldState,
    placeholder: AppText?,
    fields: ActivityDetailsFields?,
    isOpen: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val placeholderText = placeholder?.string()
    val summary =
        if (fields == null) ActivityFormTexts.titleSummary(title.text.toString(), placeholder)
        else ActivityFormTexts.titleSummary(title.text.toString(), placeholder, fields)
    AppSummaryStrip(
        (if (fields == null) ActivityFormTexts.titleOnlyTitle else ActivityFormTexts.titleTitle).string(),
        summary.string(),
        isOpen = isOpen,
        onToggle = onToggle,
        rowModifier = Modifier.testTag(ActivityFormTags.TITLE),
    ) {
        ActivityTitleField(title, stringResource(Res.string.details_title_label), placeholder = placeholderText, enabled = enabled)
        if (fields == null) return@AppSummaryStrip
        ActivityDescriptionField(fields.description, enabled = enabled)
        fields.diveSite?.let { site ->
            AppTextField(
                site,
                label = stringResource(Res.string.details_dive_site_label),
                enabled = enabled,
                lineLimits = TextFieldLineLimits.SingleLine,
                leadingIcon = { PlatformIcon(AppIcon.Location, contentDescription = null, size = 20.dp) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        fields.cardPreview?.let { CardPreviewPicker(it, fields.eventSink, enabled) }
    }
}

/** Gear opens the athlete's items in a sheet rather than in place: a long list of checkboxes would push the rest of the form away. */
@Composable
private fun GearStrip(field: GearField, enabled: Boolean) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    AppSummaryStrip(
        ActivityFormTexts.gearTitle.string(),
        GearFieldTexts.summary(field).string(),
        isOpen = choosing,
        onToggle = { if (enabled) choosing = true },
        rowModifier = Modifier.testTag(ActivityFormTags.GEAR),
    )
    if (choosing) GearSheet(field, onDismiss = { choosing = false })
}

@Composable
private fun VisibilityStrip(fields: VisibilityFields, isOpen: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    AppSummaryStrip(
        ActivityFormTexts.visibilityTitle.string(),
        ActivityFormTexts.visibilitySummary(fields).string(),
        isOpen = isOpen,
        onToggle = onToggle,
        rowModifier = Modifier.testTag(ActivityFormTags.VISIBILITY),
    ) {
        VisibilityPicker(
            fields.activity,
            onSelect = { fields.eventSink(VisibilityEvent.ActivityChanged(it)) },
            approvesFollowers = fields.approvesFollowers,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled && fields.canChoose,
        )
        DetailVisibilityPicker(fields, Modifier.fillMaxWidth(), enabled = enabled, collapsible = true)
        Text(
            VisibilityTexts.activityNote(fields).string(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val CARD_GAP = 12.dp
