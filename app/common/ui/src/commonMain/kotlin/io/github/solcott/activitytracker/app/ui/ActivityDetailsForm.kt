package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.solcott.activitytracker.app.edit.ActivityDetailsFields
import io.github.solcott.activitytracker.app.edit.ActivityTextLimits
import io.github.solcott.activitytracker.app.edit.CardPreviewField
import io.github.solcott.activitytracker.app.edit.DetailsEvent
import io.github.solcott.activitytracker.app.edit.DetailsFormTexts
import io.github.solcott.activitytracker.app.edit.EditMedia
import io.github.solcott.activitytracker.app.media.MediaItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.card_preview_help
import io.github.solcott.activitytracker.composeApp.resources.card_preview_title
import io.github.solcott.activitytracker.composeApp.resources.details_add_photos
import io.github.solcott.activitytracker.composeApp.resources.details_description_label
import io.github.solcott.activitytracker.composeApp.resources.details_description_placeholder
import io.github.solcott.activitytracker.composeApp.resources.details_dive_site_label
import io.github.solcott.activitytracker.composeApp.resources.details_photos_heading
import io.github.solcott.activitytracker.composeApp.resources.details_preparing_photos
import io.github.solcott.activitytracker.composeApp.resources.details_remove_photo
import io.github.solcott.activitytracker.composeApp.resources.details_title_label
import io.github.solcott.activitytracker.textfield.TextFieldState
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * What an athlete writes about an activity on Edit activity, until it moves onto [ActivityForm] (DESIGN.md "Activity form"): its [title]
 * (blank saves as [titlePlaceholder]), then [fields]' dive site, description and photos, each compressed here ([compressPhoto]) as it's
 * picked. Its dive site and photos are the shared [DiveSiteField] and [PhotoTilesRow].
 */
@Composable
fun ActivityDetailsForm(
    title: TextFieldState,
    titlePlaceholder: String?,
    fields: ActivityDetailsFields,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ActivityTitleField(title, stringResource(Res.string.details_title_label), placeholder = titlePlaceholder, enabled = enabled)
        fields.diveSite?.let { DiveSiteField(it, enabled = enabled) }
        ActivityDescriptionField(fields.description, enabled = enabled)
        PhotoGrid(fields, enabled)
        fields.cardPreview?.let { CardPreviewPicker(it, fields.eventSink, enabled) }
    }
}

/** What the activity's feed card shows (feed/feed-cards): automatic, or a preview the activity has something for. */
@Composable
internal fun CardPreviewPicker(field: CardPreviewField, onEvent: (DetailsEvent) -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    val labels = field.options.map { it.label.string() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        MenuField(
            shown = labels.getOrNull(field.chosenIndex).orEmpty(),
            label = stringResource(Res.string.card_preview_title),
            items =
                labels
                    .mapIndexed { i, label -> AppMenuItem(label, checked = i == field.chosenIndex) { onEvent(field.choose(i)) } }
                    .toImmutableList(),
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
        )
        Text(
            stringResource(Res.string.card_preview_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * An activity's title, on every form that writes one, with its counter under it once it nears its limit, in the error colour past it
 * ([ActivityTextLimits]).
 */
@Composable
fun ActivityTitleField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    enabled: Boolean = true,
) {
    val text = state.text.toString()
    AppTextField(
        state,
        label = label,
        placeholder = placeholder,
        enabled = enabled,
        isError = !ActivityTextLimits.titleFits(text),
        supportingText = ActivityTextLimits.titleCounter(text)?.string(),
        lineLimits = TextFieldLineLimits.SingleLine,
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * What the athlete writes about an activity: the details form's description, also on manual entry and Record, with its counter as
 * [ActivityTitleField] has.
 */
@Composable
fun ActivityDescriptionField(state: TextFieldState, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val text = state.text.toString()
    AppTextField(
        state,
        label = stringResource(Res.string.details_description_label),
        placeholder = stringResource(Res.string.details_description_placeholder),
        enabled = enabled,
        isError = !ActivityTextLimits.descriptionFits(text),
        supportingText = ActivityTextLimits.descriptionCounter(text)?.string(),
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 10),
        modifier = modifier.fillMaxWidth(),
    )
}

/** The photos, each with a remove button, and a tile to pick more. */
@Composable
private fun PhotoGrid(fields: ActivityDetailsFields, enabled: Boolean, modifier: Modifier = Modifier) {
    val remaining = fields.maxMedia - fields.media.size
    val picks = rememberPhotoPicks(remaining) { fields.eventSink(DetailsEvent.PhotosPicked(it)) }
    val preparing = picks.preparing
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppSectionHeader(stringResource(Res.string.details_photos_heading), inset = 0.dp) {
            Text(
                DetailsFormTexts.photosCount(fields).string(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PhotoTilesRow(fields, picks, enabled, wraps = true)
        if (preparing) {
            Text(stringResource(Res.string.details_preparing_photos), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** A dive's site on an activity form, as one line with the location icon leading. */
@Composable
fun DiveSiteField(site: TextFieldState, modifier: Modifier = Modifier, enabled: Boolean = true) {
    AppTextField(
        site,
        label = stringResource(Res.string.details_dive_site_label),
        enabled = enabled,
        lineLimits = TextFieldLineLimits.SingleLine,
        leadingIcon = { PlatformIcon(AppIcon.Location, contentDescription = null, size = 20.dp) },
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * A form's photos, each with its remove button, then the Add tile while [fields] take more, which opens [picks]: wrapping onto more rows
 * when [wraps], else in one row that scrolls sideways. [addModifier] goes on the Add tile (a test tag).
 */
@Composable
fun PhotoTilesRow(
    fields: ActivityDetailsFields,
    picks: PhotoPicks,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    addModifier: Modifier = Modifier,
    wraps: Boolean = false,
) {
    val tiles: @Composable () -> Unit = {
        fields.media.forEachIndexed { index, media ->
            PhotoTile(media, onRemove = { fields.eventSink(DetailsEvent.RemoveMedia(index)) }, enabled = enabled)
        }
        if (fields.canAddMedia) {
            AddPhotosTile(
                stringResource(Res.string.details_add_photos),
                onClick = { picks.choose() },
                modifier = addModifier,
                enabled = enabled && !picks.preparing,
                preparing = picks.preparing,
            )
        }
    }
    val gap = Arrangement.spacedBy(8.dp)
    if (wraps) {
        FlexBox(
            modifier,
            config = {
                wrap(FlexWrap.Wrap)
                gap(8.dp)
            },
        ) {
            tiles()
        }
    } else {
        Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = gap) { tiles() }
    }
}

@Composable
internal fun PhotoTile(media: EditMedia, onRemove: () -> Unit, enabled: Boolean) {
    RemovablePhotoTile(stringResource(Res.string.details_remove_photo), onRemove, enabled = enabled) {
        // Previews and screenshots draw the tile alone: a picked photo decodes off the main thread, after the frame is taken.
        if (LocalInspectionMode.current) return@RemovablePhotoTile
        val model: Any =
            when (media) {
                is EditMedia.Existing ->
                    when (val item = media.item) {
                        is MediaItem.Photo -> item.url
                    }
                is EditMedia.Picked -> remember(media) { media.photo.bytes.toByteArray() }
            }
        AsyncImage(model, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** A photo a form will carry, drawn by [image], [size] square with a remove button ([removeLabel]) in its corner. */
@Composable
fun RemovablePhotoTile(
    removeLabel: String,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = PHOTO_TILE_SIZE,
    image: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.size(size).clip(TILE_SHAPE).background(MaterialTheme.colorScheme.surfaceVariant)) {
        image()
        AppIconButton(
            AppIcon.Close,
            contentDescription = removeLabel,
            onClick = onRemove,
            enabled = enabled,
            tint = Color.White,
            modifier =
                Modifier.align(Alignment.TopEnd).padding(2.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.5f)),
        )
    }
}

/** The outlined tile beside a form's photos that picks more: the add-photo icon over [label], or a spinner while [preparing]. */
@Composable
fun AddPhotosTile(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    preparing: Boolean = false,
    size: Dp = PHOTO_TILE_SIZE,
) {
    Box(
        modifier
            .size(size)
            .clip(TILE_SHAPE)
            .border(1.dp, MaterialTheme.colorScheme.outline, TILE_SHAPE)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .handCursor(),
        contentAlignment = Alignment.Center,
    ) {
        if (preparing) {
            AppProgressIndicator(small = true)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PlatformIcon(AppIcon.AddPhoto, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** The side of a form's photo tiles. */
val PHOTO_TILE_SIZE = 96.dp
private val TILE_SHAPE = RoundedCornerShape(8.dp)
