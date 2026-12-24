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
import androidx.compose.ui.draw.drawBehind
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
import io.github.solcott.activitytracker.app.edit.EditMedia
import io.github.solcott.activitytracker.app.edit.PhotoDescriptions
import io.github.solcott.activitytracker.app.edit.PhotoDescriptionsEvent
import io.github.solcott.activitytracker.app.media.MediaItem
import io.github.solcott.activitytracker.app.media.PhotoLabels
import io.github.solcott.activitytracker.app.mentions.MentionTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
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
import io.github.solcott.activitytracker.composeApp.resources.details_remove_photo
import io.github.solcott.activitytracker.composeApp.resources.details_remove_photo_numbered
import io.github.solcott.activitytracker.textfield.TextFieldState
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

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
fun ActivityDescriptionField(fields: ActivityDetailsFields, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val text = fields.description.text.toString()
    MentionTextField(
        fields.description,
        fields.mentions,
        label = stringResource(Res.string.details_description_label),
        modifier = modifier,
        placeholder = stringResource(Res.string.details_description_placeholder),
        enabled = enabled,
        isError = !ActivityTextLimits.descriptionFits(text),
        supportingText = ActivityTextLimits.descriptionCounter(text)?.string(),
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 10),
    )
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
    val image: @Composable BoxScope.(Int) -> Unit = { index ->
        fields.media.getOrNull(index)?.let {
            AsyncImage(
                photoModel(it),
                contentDescription = PhotoLabels.of(it.alt, index, fields.media.size).string(),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
    PhotoTilesRow(
        count = fields.media.size,
        canAdd = fields.canAddMedia,
        picks = picks,
        onRemove = { fields.eventSink(DetailsEvent.RemoveMedia(it)) },
        modifier = modifier,
        addModifier = addModifier,
        enabled = enabled,
        wraps = wraps,
        descriptions = fields.descriptions,
        image = image,
    )
    PhotoDescriptionSheet(fields.descriptions) { index ->
        fields.media.getOrNull(index)?.let {
            AsyncImage(photoModel(it), contentDescription = null, modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.Fit)
        }
    }
}

/**
 * Any form's [count] photos, each drawn by [image] with its remove button ([onRemove] by index), then the Add tile while it [canAdd], which
 * opens [picks]: wrapping onto more rows when [wraps], else in one row that scrolls sideways. [addModifier] goes on the Add tile (a test
 * tag). Previews and screenshots draw the tiles alone: a picked photo decodes off the main thread, after the frame is taken.
 */
@Composable
@Suppress("LongParameterList") // The tiles, what they do, and how the row lays them out.
fun PhotoTilesRow(
    count: Int,
    canAdd: Boolean,
    picks: PhotoPicks,
    onRemove: (Int) -> Unit,
    modifier: Modifier = Modifier,
    addModifier: Modifier = Modifier,
    enabled: Boolean = true,
    wraps: Boolean = false,
    descriptions: PhotoDescriptions? = null,
    image: @Composable BoxScope.(index: Int) -> Unit,
) {
    val inspecting = LocalInspectionMode.current
    val tiles: @Composable () -> Unit = {
        repeat(count) { index ->
            RemovablePhotoTile(
                // Each tile says which photo it removes, so a screen reader's list of Remove buttons can be told apart.
                if (count > 1) stringResource(Res.string.details_remove_photo_numbered, (index + 1).toString())
                else stringResource(Res.string.details_remove_photo),
                { onRemove(index) },
                enabled = enabled,
            ) {
                if (!inspecting) image(index)
                descriptions?.let {
                    PhotoAltChip(
                        it.isDescribed(index),
                        index,
                        onClick = { it.eventSink(PhotoDescriptionsEvent.Open(index)) },
                        modifier = Modifier.align(Alignment.BottomStart),
                        enabled = enabled,
                    )
                }
            }
        }
        if (canAdd) {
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

/**
 * A photo a form will carry, drawn by [image], [size] square with a remove button ([removeLabel]) in its corner: a small disc, so it hides
 * little of the photo, in a full-size target.
 */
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
                Modifier.align(Alignment.TopEnd).drawBehind { drawCircle(Color.Black.copy(alpha = 0.6f), radius = REMOVE_DISC.toPx() / 2) },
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

/** A small square of [media] for a strip's line, decorative: the strip says how many. */
@Composable
internal fun PhotoThumbnail(media: EditMedia, modifier: Modifier = Modifier) {
    Box(modifier.size(THUMBNAIL_SIZE).clip(THUMBNAIL_SHAPE).background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (LocalInspectionMode.current) return@Box
        AsyncImage(photoModel(media), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** What Coil loads for [media]: a saved photo's URL, or a picked one's bytes. */
@Composable
private fun photoModel(media: EditMedia): Any =
    when (media) {
        is EditMedia.Existing ->
            when (val item = media.item) {
                is MediaItem.Photo -> item.url
            }
        is EditMedia.Picked -> remember(media) { media.photo.bytes.toByteArray() }
    }

private val THUMBNAIL_SIZE = 28.dp
private val THUMBNAIL_SHAPE = RoundedCornerShape(4.dp)

/** The disc behind a photo's remove cross, inside the button's 48dp target. */
private val REMOVE_DISC = 28.dp

/** The side of a form's photo tiles. */
val PHOTO_TILE_SIZE = 96.dp
private val TILE_SHAPE = RoundedCornerShape(8.dp)
