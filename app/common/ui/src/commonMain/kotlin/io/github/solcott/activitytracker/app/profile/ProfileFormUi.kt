package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.AvatarFrame
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.rememberAvatarPicker
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_photo_change
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_photo_remove
import io.github.solcott.activitytracker.textfield.TextFieldState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.io.bytestring.ByteString
import org.jetbrains.compose.resources.stringResource

/**
 * A profile photo with a pencil badge, for a profile form (edit profile, onboarding): a tap opens Change photo (picked, then downscaled and
 * compressed here, sent to [onPick]) and, when there is one, Remove photo ([onRemove]).
 */
@Composable
fun ProfilePhotoButton(
    avatar: AvatarImage?,
    name: String,
    enabled: Boolean,
    onPick: (ByteString) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = PROFILE_PHOTO_SIZE,
) {
    val pick = rememberAvatarPicker(EditProfileLimits.avatarPixels, EditProfileLimits.avatarQuality, onPick)
    var menu by remember { mutableStateOf(false) }
    val editLabel = ProfileFieldTexts.photoEdit.string()
    val change = stringResource(Res.string.edit_profile_photo_change)
    val remove = stringResource(Res.string.edit_profile_photo_remove)
    Box(modifier) {
        Box(
            Modifier.clip(CircleShape)
                .clickable(enabled = enabled, onClickLabel = editLabel, role = Role.Button) { if (avatar == null) pick() else menu = true }
                .semantics { contentDescription = if (avatar == null) change else editLabel },
        ) {
            when (avatar) {
                is AvatarImage.Saved -> Avatar(avatar.url, name, size)
                is AvatarImage.Picked ->
                    AvatarFrame(name, size) {
                        val bytes = remember(avatar) { avatar.jpeg.toByteArray() }
                        AsyncImage(bytes, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                null -> Avatar(null, name, size)
            }
        }
        // The badge: the brand's fill ringed in the card's colour, so it reads as sitting on the photo's edge.
        Box(
            Modifier.align(Alignment.BottomEnd)
                .size(BADGE_SIZE)
                .border(2.dp, MaterialTheme.colorScheme.surfaceContainerLow, CircleShape)
                .padding(2.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            PlatformIcon(AppIcon.ManualEntry, null, size = 14.dp, tint = MaterialTheme.colorScheme.onPrimary)
        }
        AppMenu(
            expanded = menu,
            onDismiss = { menu = false },
            items = persistentListOf(AppMenuItem(change) { pick() }, AppMenuItem(remove, destructive = true) { onRemove() }),
        )
    }
}

/** The profile photo's size on the profile and its forms. */
val PROFILE_PHOTO_SIZE: Dp = 80.dp
private val BADGE_SIZE = 28.dp

/**
 * A text field with its length [counter] under it (null while the limit is far), which turns to an error when the text is too long
 * ([isError]).
 */
@Composable
fun LimitedTextField(
    state: TextFieldState,
    label: String,
    counter: AppText?,
    isError: Boolean,
    enabled: Boolean,
    singleLine: Boolean,
    modifier: Modifier = Modifier,
    warning: AppText? = null,
) {
    AppTextField(
        state,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        label = label,
        supportingText = counter?.string(),
        warning = warning?.string(),
        isError = isError,
        lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(minHeightInLines = 3),
    )
}
