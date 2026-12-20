package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.solcott.activitytracker.app.edit.PhotoDescriptions
import io.github.solcott.activitytracker.app.edit.PhotoDescriptionsEvent
import io.github.solcott.activitytracker.app.media.PhotoLabels
import io.github.solcott.activitytracker.app.ui.AddPhotosTile
import io.github.solcott.activitytracker.app.ui.PhotoAltChip
import io.github.solcott.activitytracker.app.ui.PhotoDescriptionSheet
import io.github.solcott.activitytracker.app.ui.PhotoReminderNote
import io.github.solcott.activitytracker.app.ui.RemovablePhotoTile
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.details_remove_photo_numbered
import io.github.solcott.activitytracker.composeApp.resources.trail_add_photos
import io.github.solcott.activitytracker.composeApp.resources.trail_report_remove_picked
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

// What a rider's trail report sheet and a steward's status sheet both draw (segments/trail-reports, segments/trail-updates).

/** One group of condition tags under its [title], as chips that wrap; Closed in the error colour behind its symbol. */
@Composable
fun TagToggleGroup(title: String?, tags: ImmutableList<TagToggle>, onToggle: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        title?.let { AppSectionHeader(it, inset = 0.dp) }
        FlexBox(
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(8.dp)
            },
        ) {
            tags.forEach { tag ->
                val warn = MaterialTheme.colorScheme.error
                AppFilterChip(
                    selected = tag.selected,
                    onClick = { onToggle(tag.value) },
                    label = { Text(tag.label.string(), color = if (tag.warns) warn else Color.Unspecified) },
                    leadingIcon = if (tag.warns) ({ PlatformIcon(AppIcon.Closed, null, tint = warn, size = 18.dp) }) else null,
                )
            }
        }
    }
}

/**
 * The photos a sheet will post, each with Remove and shown from its URL or, picked just now, its bytes; then, with [onAdd], a tile adding
 * more.
 */
@Composable
fun PickedPhotoTiles(
    photos: ImmutableList<ReportPhotoChoice>,
    onRemove: (String) -> Unit,
    onAdd: (() -> Unit)?,
    modifier: Modifier = Modifier,
    descriptions: PhotoDescriptions? = null,
) {
    FlexBox(
        modifier = modifier,
        config = {
            wrap(FlexWrap.Wrap)
            gap(8.dp)
        },
    ) {
        photos.forEachIndexed { index, photo ->
            RemovablePhotoTile(
                if (photos.size > 1) stringResource(Res.string.details_remove_photo_numbered, (index + 1).toString())
                else stringResource(Res.string.trail_report_remove_picked),
                onRemove = { onRemove(photo.key) },
                size = SHEET_PHOTO_TILE,
            ) {
                val model = remember(photo) { photo.url ?: photo.picked?.toByteArray() }
                AsyncImage(
                    model,
                    contentDescription = PhotoLabels.of(photo.alt, index, photos.size).string(),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                descriptions?.let {
                    PhotoAltChip(
                        it.isDescribed(index),
                        index,
                        onClick = { it.eventSink(PhotoDescriptionsEvent.Open(index)) },
                        modifier = Modifier.align(Alignment.BottomStart),
                    )
                }
            }
        }
        if (onAdd != null) {
            AddPhotosTile(stringResource(Res.string.trail_add_photos), onClick = onAdd, size = SHEET_PHOTO_TILE)
        }
    }
    // feed/photo-descriptions: these sheets post from their own button, so the reminder sits under the strip.
    descriptions?.let { shown ->
        PhotoReminderNote(shown)
        PhotoDescriptionSheet(shown) { index ->
            photos.getOrNull(index)?.let { photo ->
                val model = remember(photo) { photo.url ?: photo.picked?.toByteArray() }
                AsyncImage(model, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
        }
    }
}

/** The side of a trail sheet's photo tiles. */
val SHEET_PHOTO_TILE = 88.dp
