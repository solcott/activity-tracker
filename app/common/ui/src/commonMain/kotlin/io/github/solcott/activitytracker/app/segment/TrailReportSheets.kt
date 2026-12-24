package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.solcott.activitytracker.app.media.PhotoLabels
import io.github.solcott.activitytracker.app.mentions.FormSheetColumn
import io.github.solcott.activitytracker.app.mentions.MentionHost
import io.github.solcott.activitytracker.app.mentions.MentionTextField
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.adaptive.sheetGround
import io.github.solcott.activitytracker.app.ui.rememberPhotoPicks
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.action_done
import io.github.solcott.activitytracker.composeApp.resources.details_preparing_photos
import io.github.solcott.activitytracker.composeApp.resources.spot_group_water
import io.github.solcott.activitytracker.composeApp.resources.spot_report_water_clear
import io.github.solcott.activitytracker.composeApp.resources.spot_report_water_less
import io.github.solcott.activitytracker.composeApp.resources.spot_report_water_more
import io.github.solcott.activitytracker.composeApp.resources.trail_add_photos
import io.github.solcott.activitytracker.composeApp.resources.trail_photos_choose
import io.github.solcott.activitytracker.composeApp.resources.trail_photos_from_rides
import io.github.solcott.activitytracker.composeApp.resources.trail_photos_from_rides_detail
import io.github.solcott.activitytracker.composeApp.resources.trail_photos_take
import io.github.solcott.activitytracker.composeApp.resources.trail_report_note
import io.github.solcott.activitytracker.composeApp.resources.trail_report_post
import io.github.solcott.activitytracker.composeApp.resources.trail_report_share_body
import io.github.solcott.activitytracker.composeApp.resources.trail_report_share_confirm
import io.github.solcott.activitytracker.composeApp.resources.trail_report_share_title
import io.github.solcott.activitytracker.lexicon.app.TrailReportRecord
import org.jetbrains.compose.resources.stringResource

/**
 * Reporting conditions (segments/trail-reports) while any of it is open: the report sheet, the add-photos screen in its place while that's
 * open, and the question before a photo from a non-public ride is shared. [segmentName] names the segment the rides passed.
 */
@Composable
fun TrailReportSheets(fields: ReportFields, segmentName: String) {
    val send = fields.eventSink
    val addPhotos = fields.addPhotos
    val sheet = fields.sheet
    if (addPhotos != null || sheet != null) {
        AppBottomSheet(
            onDismiss = { send(if (addPhotos != null) ReportEvent.CloseAddPhotos else ReportEvent.Close) },
            sheetState = rememberAppSheetState(),
        ) {
            if (addPhotos != null) AddPhotosContent(addPhotos, segmentName, sheet?.photosLimit ?: AppText.named("trail_photos_limit"), send)
            else if (sheet != null) ReportSheetContent(sheet, fields)
        }
    }
    if (fields.confirmingShare) {
        AppConfirmDialog(
            title = stringResource(Res.string.trail_report_share_title),
            message = stringResource(Res.string.trail_report_share_body),
            confirmLabel = stringResource(Res.string.trail_report_share_confirm),
            destructive = false,
            onConfirm = { send(ReportEvent.ConfirmShare(true)) },
            onDismiss = { send(ReportEvent.ConfirmShare(false)) },
        )
    }
}

/**
 * A spot report's water temperature (sites/water-spots): its heading, then colder and warmer around the value in the viewer's units, or
 * "optional" until a first step gives it a value; Clear takes it away again.
 */
@Composable
private fun WaterStepperRow(water: WaterStepper, send: (ReportEvent) -> Unit) {
    val units = LocalUnitSystem.current
    Column {
        AppSectionHeader(stringResource(Res.string.spot_group_water), inset = 0.dp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppIconButton(
                AppIcon.Minus,
                stringResource(Res.string.spot_report_water_less),
                onClick = { send(ReportEvent.WaterTemp(water.stepped(up = false, units))) },
            )
            Text(
                water.shown(units).string(),
                style = MaterialTheme.typography.titleMedium,
                color = if (water.tenthsCelsius == null) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
            )
            AppIconButton(
                AppIcon.Add,
                stringResource(Res.string.spot_report_water_more),
                onClick = { send(ReportEvent.WaterTemp(water.stepped(up = true, units))) },
            )
            if (water.tenthsCelsius != null) {
                AppTextButton(onClick = { send(ReportEvent.WaterTemp(null)) }) { Text(stringResource(Res.string.spot_report_water_clear)) }
            }
        }
    }
}

/**
 * The report sheet: what was ridden, the tags in their two groups (Closed in the error colour), the note with its count, the photos with
 * their remove buttons and a tile to add more, the public notice, and Post report, held back until a tag or photo is chosen.
 */
@Composable
private fun ReportSheetContent(sheet: ReportSheet, fields: ReportFields) {
    val send = fields.eventSink
    MentionHost(sheet.mentions, inset = 24.dp, ground = sheetGround) {
        FormSheetColumn(padding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp), gap = 16.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(sheet.title.string(), style = MaterialTheme.typography.headlineSmall)
                Text(
                    sheet.subtitle.string(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (sheet.surface.isNotEmpty()) TagToggleGroup(sheet.surfaceTitle?.string(), sheet.surface, { send(ReportEvent.Toggle(it)) })
            if (sheet.onTrail.isNotEmpty()) TagToggleGroup(sheet.onTrailTitle.string(), sheet.onTrail, { send(ReportEvent.Toggle(it)) })
            // A water spot's groups, each under its heading, and the water's stepper (sites/water-spots).
            sheet.groups.forEach { group -> TagToggleGroup(group.title.string(), group.toggles, { send(ReportEvent.Toggle(it)) }) }
            sheet.water?.let { WaterStepperRow(it, send) }
            MentionTextField(
                sheet.note,
                sheet.mentions,
                label = stringResource(Res.string.trail_report_note),
                isError = !sheet.noteFits,
                supportingText = sheet.noteCount.string(),
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2),
            )
            PickedPhotoTiles(
                sheet.photos,
                onRemove = { send(ReportEvent.RemovePhoto(it)) },
                onAdd = if (sheet.canAddPhotos) ({ send(ReportEvent.OpenAddPhotos) }) else null,
                descriptions = sheet.descriptions,
            )
            // An organization's owners, admins and stewards may post it as the club (clubs/trail-stewards); one at most.
            sheet.clubs.forEach { club ->
                AppSwitchRow(
                    title = club.label.string(),
                    checked = sheet.postsAs(club),
                    onCheckedChange = { on -> send(ReportEvent.PostAs(club.did.takeIf { on })) },
                    placement = HighlightPlacement.Bleed,
                )
            }
            Text(
                sheet.notice.string(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            fields.error?.let { ErrorText(it) }
            AppButton(onClick = { send(ReportEvent.Post) }, Modifier.fillMaxWidth(), enabled = sheet.canPost) {
                if (sheet.posting) AppProgressIndicator(small = true) else Text(stringResource(Res.string.trail_report_post))
            }
        }
    }
}

/**
 * The add-photos screen, in the sheet's place: Take photo (where there's a camera) and Choose from library, which add straight to the
 * report; then the viewer's own rides that passed the segment, each with its visibility, whose photos are ticked and added together.
 */
@Composable
private fun AddPhotosContent(add: AddPhotos, segmentName: String, limit: AppText, send: (ReportEvent) -> Unit) {
    val room = ReportPhotoChoice.room(add.picked, TrailReportRecord.MAX_IMAGES).coerceAtLeast(1)
    val picks = rememberPhotoPicks(room) { send(ReportEvent.AddPicked(it)) }
    Column(Modifier.padding(bottom = 24.dp)) {
        AppSheetHeader(
            title = stringResource(Res.string.trail_add_photos),
            cancelLabel = stringResource(Res.string.action_cancel),
            onCancel = { send(ReportEvent.CloseAddPhotos) },
            confirmLabel = add.addLabel?.string() ?: stringResource(Res.string.action_done),
            onConfirm = { send(ReportEvent.AddTicked) },
            confirmEnabled = add.addLabel != null,
        )
        Column(
            Modifier.padding(horizontal = 24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                picks.take?.let { take ->
                    AppSecondaryButton(onClick = take, Modifier.weight(1f), enabled = !picks.preparing) {
                        Text(stringResource(Res.string.trail_photos_take))
                    }
                }
                AppSecondaryButton(onClick = { picks.choose() }, Modifier.weight(1f), enabled = !picks.preparing) {
                    Text(stringResource(Res.string.trail_photos_choose))
                }
            }
            if (picks.preparing) Text(stringResource(Res.string.details_preparing_photos), style = MaterialTheme.typography.bodySmall)
            // A crag's report adds new photos alone, so it has no rides (sites/crags).
            if (add.loading || add.rides.isNotEmpty()) {
                AppSectionHeader(
                    stringResource(Res.string.trail_photos_from_rides),
                    help = stringResource(Res.string.trail_photos_from_rides_detail, segmentName),
                    inset = 0.dp,
                )
            }
            if (add.loading) AppProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            add.rides.forEach { ride ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(ride.title.string(), Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelLarge)
                        VisibilityTag(ride.visibility.string())
                    }
                    FlexBox(
                        config = {
                            wrap(FlexWrap.Wrap)
                            gap(8.dp)
                        },
                    ) {
                        ride.photos.forEach { photo -> RidePhotoTile(photo, onToggle = { send(ReportEvent.TogglePhoto(photo.key)) }) }
                    }
                }
            }
            Text(
                limit.string(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A ride's visibility as a small neutral tag. */
@Composable
private fun VisibilityTag(label: String) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(label, Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
    }
}

/** A ride's photo that ticks on a tap, with a check over it while ticked; faded once the report is full. */
@Composable
private fun RidePhotoTile(photo: RidePhoto, onToggle: () -> Unit) {
    val ring = if (photo.selected) MaterialTheme.colorScheme.primary else Color.Transparent
    Box(
        Modifier.size(SHEET_PHOTO_TILE)
            .alpha(if (photo.enabled || photo.selected) 1f else DISABLED_ALPHA)
            .clip(THUMB_SHAPE)
            .border(3.dp, ring, THUMB_SHAPE)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .toggleable(photo.selected, enabled = photo.enabled || photo.selected, role = Role.Checkbox) { onToggle() }
            .handCursor(),
    ) {
        AsyncImage(
            photo.url,
            contentDescription = PhotoLabels.of(photo.alt).string(),
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        if (photo.selected) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                PlatformIcon(AppIcon.Check, null, tint = MaterialTheme.colorScheme.onPrimary, size = 16.dp)
            }
        }
    }
}

private const val DISABLED_ALPHA = 0.4f
