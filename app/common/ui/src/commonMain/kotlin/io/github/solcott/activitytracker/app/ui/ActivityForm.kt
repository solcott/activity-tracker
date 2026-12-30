package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.edit.ActivityDetailsFields
import io.github.solcott.activitytracker.app.edit.ActivityFormTexts
import io.github.solcott.activitytracker.app.edit.DetailsEvent
import io.github.solcott.activitytracker.app.record.CragField
import io.github.solcott.activitytracker.app.record.DiveField
import io.github.solcott.activitytracker.app.record.GearField
import io.github.solcott.activitytracker.app.record.GearFieldTexts
import io.github.solcott.activitytracker.app.record.GearSheet
import io.github.solcott.activitytracker.app.record.PoolField
import io.github.solcott.activitytracker.app.record.SetsField
import io.github.solcott.activitytracker.app.record.TicksField
import io.github.solcott.activitytracker.app.record.VenueField
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.details_dive_site_label
import io.github.solcott.activitytracker.composeApp.resources.details_preparing_photos
import io.github.solcott.activitytracker.composeApp.resources.details_title_label
import io.github.solcott.activitytracker.lexicon.app.ActivityType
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
    const val DIVE_SITE = "activity_form_dive_site"
    const val CRAG = "activity_form_crag"
    const val VENUE = "activity_form_venue"
    const val VENUE_NEARBY = "activity_form_venue_nearby"
    const val VENUE_USE_LOCATION = "activity_form_venue_use_location"
    const val VENUE_AUDIENCE = "activity_form_venue_audience"
}

/**
 * The sport strip of an [ActivityForm]: what it says on its line ([summary], the sport chosen) and what it opens ([content], the host's
 * picker, since the type picker belongs to the feature that offers it). [locked] shows the line without opening, as on a recording, whose
 * sport is fixed once it starts.
 */
@Immutable
class ActivityFormSport(
    val summary: AppText,
    val locked: Boolean = false,
    /** The sport chosen, whose icon marks the strip. */
    val type: ActivityType? = null,
    val content: @Composable ColumnScope.() -> Unit = {},
)

/**
 * One activity form for the ways an activity comes in (DESIGN.md "Activity form"; ui/card-pages): the Save step after a recording, Manual
 * activity and a single-file import. Edit activity groups the same strips (its parts, `ActivityForm*Strip`) by what they change. In order:
 * 1. the activity's [map] over its [figures] (figures only when it has no route);
 * 2. the [sport] with the strips it brings: a climb's [crag] and [ticks], an indoor session's [venue], a typed swim's [pool], a dive's site
 *    (from [details]) and, typed by hand, its figures ([dive]), and a workout's [sets];
 * 3. Photos, from [details], with Add up to the activity's limit;
 * 4. the [title] and description (blank saves as [titlePlaceholder]), the [gear] and who sees it ([visibility]).
 *
 * Each strip summarises its value on one line and opens in place, one at a time across both groups.
 *
 * A form whose activity takes no photos or description (Join activity's copy, feed/activity-invites) passes no [details]: it has no Photos,
 * and its title strip holds the title alone. One whose sport isn't the athlete's to say passes no [sport], and has no group for it.
 *
 * Anything only one entry needs (a file's From group, a duplicate notice) goes above the form, never inside it. An entry whose figures the
 * athlete types (Manual's, `EntryFigures`) passes them as [figureFields], drawn in the figures' place. Every change goes to the fields' own
 * sinks.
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
    crag: CragField? = null,
    ticks: TicksField? = null,
    venue: VenueField? = null,
    sets: SetsField? = null,
    dive: DiveField? = null,
    pool: PoolField? = null,
    enabled: Boolean = true,
    figureFields: (@Composable ColumnScope.() -> Unit)? = null,
) {
    Column(modifier) {
        val leads = map != null || figures.isNotEmpty() || figureFields != null
        if (leads) FiguresGroup(figures, map, figureFields)
        var open by rememberSaveable { mutableStateOf<String?>(null) }
        fun toggle(strip: String) {
            open = if (open == strip) null else strip
        }
        sport?.let {
            AppGroup(top = if (leads) PageRhythm.GroupGap else 0.dp, inset = 0.dp) {
                ActivityFormSportStrip(it, open == ActivityFormTags.SPORT, onToggle = { toggle(ActivityFormTags.SPORT) })
                SportStrips(crag, ticks, venue, pool, details?.diveSite, dive, sets, open, enabled, ::toggle)
            }
        }
        details?.let { PhotosGroup(it, enabled) }
        val first = !leads && sport == null && details == null
        TextGroup(title, titlePlaceholder, details, gear, visibility, open, enabled, first, ::toggle)
    }
}

/** The form's last group: its title and description, its gear and who sees it. */
@Composable
@Suppress("LongParameterList") // The form's own fields, and which strip is open.
private fun TextGroup(
    title: TextFieldState,
    titlePlaceholder: AppText?,
    details: ActivityDetailsFields?,
    gear: GearField?,
    visibility: VisibilityFields?,
    open: String?,
    enabled: Boolean,
    first: Boolean,
    toggle: (String) -> Unit,
) {
    AppGroup(top = if (first) 0.dp else PageRhythm.GroupGap, inset = 0.dp) {
        ActivityFormTitleStrip(
            title,
            titlePlaceholder,
            details,
            // The mentions' list is the description's, which shows with it.
            open == ActivityFormTags.TITLE || details?.mentions?.open == true,
            enabled,
            onToggle = { toggle(ActivityFormTags.TITLE) },
        )
        gear?.let {
            AppStripDivider()
            ActivityFormGearStrip(it, enabled)
        }
        visibility?.let {
            AppStripDivider()
            ActivityFormVisibilityStrip(
                it,
                open == ActivityFormTags.VISIBILITY,
                enabled,
                onToggle = { toggle(ActivityFormTags.VISIBILITY) },
            )
        }
    }
}

/** What the sport brings, under it: where it was, what was climbed (climbing/route-ticks), a typed dive's figures, the sets lifted. */
@Composable
@Suppress("LongParameterList") // A field per strip.
private fun SportStrips(
    crag: CragField?,
    ticks: TicksField?,
    venue: VenueField?,
    pool: PoolField?,
    diveSite: TextFieldState?,
    dive: DiveField?,
    sets: SetsField?,
    open: String?,
    enabled: Boolean,
    toggle: (String) -> Unit,
) {
    crag?.let {
        AppStripDivider()
        ActivityFormCragStrip(it, open == ActivityFormTags.CRAG, enabled, onToggle = { toggle(ActivityFormTags.CRAG) })
    }
    ticks?.let {
        AppStripDivider()
        ActivityFormTicksStrip(it, open == ActivityFormTicksTags.STRIP, enabled, onToggle = { toggle(ActivityFormTicksTags.STRIP) })
    }
    venue?.let {
        AppStripDivider()
        ActivityFormVenueStrip(it, open == ActivityFormTags.VENUE, enabled, onToggle = { toggle(ActivityFormTags.VENUE) })
    }
    pool?.let {
        AppStripDivider()
        ActivityFormPoolStrip(it, open == ActivityFormPoolTags.STRIP, enabled, onToggle = { toggle(ActivityFormPoolTags.STRIP) })
    }
    diveSite?.let {
        AppStripDivider()
        ActivityFormDiveSiteStrip(it, open == ActivityFormTags.DIVE_SITE, enabled, onToggle = { toggle(ActivityFormTags.DIVE_SITE) })
    }
    dive?.let {
        AppStripDivider()
        ActivityFormDiveStrip(it, open == ActivityFormDiveTags.STRIP, enabled, onToggle = { toggle(ActivityFormDiveTags.STRIP) })
    }
    sets?.let {
        AppStripDivider()
        ActivityFormSetsStrip(it, open == ActivityFormSetsTags.STRIP, enabled, onToggle = { toggle(ActivityFormSetsTags.STRIP) })
    }
}

/** The map (when the activity has a route) over the figures. */
@Composable
private fun FiguresGroup(
    figures: ImmutableList<LabeledText>,
    map: (@Composable () -> Unit)?,
    fields: (@Composable ColumnScope.() -> Unit)?,
) {
    AppGroup(
        Modifier.testTag(ActivityFormTags.FIGURES),
        top = 0.dp,
        inset = 0.dp,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        map?.let { Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)) { it() } }
        fields?.let { Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = it) }
        if (figures.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                figures.forEach { AppStat(it.value.string(), it.label.string(), Modifier.weight(1f)) }
            }
        }
    }
}

/** Photos: the count on the first line, then each photo with its remove button and the Add tile, in a row that scrolls. */
@Composable
private fun PhotosGroup(fields: ActivityDetailsFields, enabled: Boolean) {
    val remaining = fields.photosLeft
    val picks = rememberPhotoPicks(remaining) { fields.eventSink(DetailsEvent.PhotosPicked(it)) }
    AppGroup(Modifier.testTag(ActivityFormTags.PHOTOS), inset = 0.dp, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(ActivityFormTexts.photosTitle.string(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(
                ActivityFormTexts.photosSummary(fields).string(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PhotoTilesRow(fields, picks, enabled, addModifier = Modifier.testTag(ActivityFormTags.ADD_PHOTOS))
        if (picks.preparing) Text(stringResource(Res.string.details_preparing_photos), style = MaterialTheme.typography.bodySmall)
    }
}

/** The form's Sport strip: [sport]'s choice on its line, opening to the host's picker unless it's locked. */
@Composable
fun ActivityFormSportStrip(sport: ActivityFormSport, isOpen: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    AppSummaryStrip(
        ActivityFormTexts.sportTitle.string(),
        sport.summary.string(),
        isOpen = isOpen && !sport.locked,
        onToggle = { if (!sport.locked) onToggle() },
        modifier = modifier,
        rowModifier = Modifier.testTag(ActivityFormTags.SPORT),
        trailing =
            sport.type?.let { type -> { ActivityTypeIcon(type, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) } },
        content = if (sport.locked) null else sport.content,
    )
}

/**
 * The form's Title strip: the title and, with [fields], the description and the card's preview. A dive's site is a strip of its own
 * ([ActivityFormDiveSiteStrip]).
 */
@Composable
fun ActivityFormTitleStrip(
    title: TextFieldState,
    placeholder: AppText?,
    fields: ActivityDetailsFields?,
    isOpen: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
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
        modifier = modifier,
        rowModifier = Modifier.testTag(ActivityFormTags.TITLE),
    ) {
        ActivityTitleField(title, stringResource(Res.string.details_title_label), placeholder = placeholderText, enabled = enabled)
        if (fields == null) return@AppSummaryStrip
        ActivityDescriptionField(fields, enabled = enabled)
        fields.cardPreview?.let { CardPreviewPicker(it, fields.eventSink, enabled) }
    }
}

/** Gear opens the athlete's items in a sheet rather than in place: a long list of checkboxes would push the rest of the form away. */
@Composable
fun ActivityFormGearStrip(field: GearField, enabled: Boolean, modifier: Modifier = Modifier) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    AppSummaryStrip(
        ActivityFormTexts.gearTitle.string(),
        GearFieldTexts.summary(field).string(),
        isOpen = choosing,
        onToggle = { if (enabled) choosing = true },
        modifier = modifier,
        rowModifier = Modifier.testTag(ActivityFormTags.GEAR),
    )
    if (choosing) GearSheet(field, onDismiss = { choosing = false })
}

/** The form's Who sees it strip: the audience, then each detail category's, and the cap's note. */
@Composable
fun ActivityFormVisibilityStrip(
    fields: VisibilityFields,
    isOpen: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppSummaryStrip(
        ActivityFormTexts.visibilityTitle.string(),
        ActivityFormTexts.visibilitySummary(fields).string(),
        isOpen = isOpen,
        onToggle = onToggle,
        modifier = modifier,
        rowModifier = Modifier.testTag(ActivityFormTags.VISIBILITY),
    ) {
        UnseenMentionsUnder(fields, gap = 12.dp) {
            VisibilityPicker(
                fields.activity,
                onSelect = { fields.eventSink(VisibilityEvent.ActivityChanged(it)) },
                approvesFollowers = fields.approvesFollowers,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled && fields.canChoose,
            )
        }
        DetailVisibilityPicker(fields, Modifier.fillMaxWidth(), enabled = enabled, collapsible = true)
        // Another app's public copy stays whatever is chosen here (feed/formy-adoption).
        KeptPublicNote(fields)
        Text(
            VisibilityTexts.activityNote(fields).string(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Only for an athlete in a club (clubs/club-feed): it changes where the activity is listed, never who may see it.
        fields.clubsShown?.let { shown ->
            AppSwitchRow(
                ActivityFormTexts.clubsShownTitle.string(),
                shown,
                onCheckedChange = { fields.eventSink(VisibilityEvent.ClubsShownChanged(it)) },
                summary = ActivityFormTexts.clubsShownHelp.string(),
                enabled = enabled,
                placement = HighlightPlacement.Bleed,
            )
        }
    }
}

/**
 * Photos as a strip, for a form that groups its strips (Edit activity): the count on its line ("3 of 10") with the first few photos
 * trailing, opening to the tiles with Add.
 */
@Composable
fun ActivityFormPhotosStrip(
    fields: ActivityDetailsFields,
    isOpen: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val picks = rememberPhotoPicks(fields.maxMedia - fields.media.size) { fields.eventSink(DetailsEvent.PhotosPicked(it)) }
    AppSummaryStrip(
        ActivityFormTexts.photosTitle.string(),
        ActivityFormTexts.photosSummary(fields).string(),
        isOpen = isOpen,
        onToggle = onToggle,
        modifier = modifier,
        rowModifier = Modifier.testTag(ActivityFormTags.PHOTOS),
        trailing =
            if (fields.media.isEmpty() || isOpen) null
            else {
                { fields.media.take(STRIP_THUMBNAILS).forEach { PhotoThumbnail(it) } }
            },
    ) {
        PhotoTilesRow(fields, picks, enabled, addModifier = Modifier.testTag(ActivityFormTags.ADD_PHOTOS))
        if (picks.preparing) Text(stringResource(Res.string.details_preparing_photos), style = MaterialTheme.typography.bodySmall)
    }
}

/** A dive's site as a strip of its own: the name on its line, opening to the field. */
@Composable
fun ActivityFormDiveSiteStrip(
    site: TextFieldState,
    isOpen: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppSummaryStrip(
        stringResource(Res.string.details_dive_site_label),
        ActivityFormTexts.diveSiteSummary(site.text.toString()).string(),
        isOpen = isOpen,
        onToggle = onToggle,
        modifier = modifier,
        rowModifier = Modifier.testTag(ActivityFormTags.DIVE_SITE),
    ) {
        DiveSiteField(site, enabled = enabled)
    }
}

private const val STRIP_THUMBNAILS = 3
