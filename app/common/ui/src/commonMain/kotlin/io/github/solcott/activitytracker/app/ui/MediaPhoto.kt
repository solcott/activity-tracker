package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import coil3.compose.AsyncImage
import io.github.solcott.activitytracker.app.media.MediaItem
import io.github.solcott.activitytracker.app.media.PhotoLabels
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.label_taken_down_photo
import io.github.solcott.activitytracker.data.moderation.BlurReason
import org.jetbrains.compose.resources.stringResource

/**
 * One photo filling [modifier]'s bounds, cropped: blurred behind its label until [revealed] (a tap then reveals it rather than opening it),
 * or a placeholder when [takenDown]. Tapping it calls [onClick].
 */
@Composable
@Suppress("LongParameterList") // The photo, and how its label and a takedown show.
internal fun MediaPhoto(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    blur: BlurReason? = null,
    revealed: Boolean = false,
    onReveal: () -> Unit = {},
    takenDown: Boolean = false,
    /** What the photo is read out as; its own description by default (feed/photo-descriptions). */
    label: AppText = (item as? MediaItem.Photo).let { PhotoLabels.of(it?.alt) },
) {
    val tile = modifier.background(MaterialTheme.colorScheme.surfaceVariant)
    if (takenDown) {
        Box(tile, contentAlignment = Alignment.Center) {
            Text(stringResource(Res.string.label_taken_down_photo), style = MaterialTheme.typography.labelMedium)
        }
        return
    }
    BlurredMedia(blur, revealed, onReveal, tile) {
        Box(Modifier.fillMaxSize().clickable(role = Role.Image, onClick = onClick).handCursor()) {
            when (item) {
                is MediaItem.Photo ->
                    AsyncImage(
                        item.url,
                        contentDescription = label.string(),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
            }
        }
    }
}
