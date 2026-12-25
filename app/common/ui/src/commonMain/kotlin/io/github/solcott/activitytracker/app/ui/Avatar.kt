package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import io.github.solcott.activitytracker.app.avatarInitial
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.moderation.BlurReason
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic

/**
 * [account]'s [Avatar], blurred while a media label is on them, wherever it shows (moderation/labels). In a row that opens as a whole, a
 * tap on it is the row's.
 */
@Composable
fun Avatar(account: ProfileViewBasic, size: Dp, modifier: Modifier = Modifier, name: String = LabelText.name(account).string()) {
    Avatar(account.avatar, name, size, modifier, blur = ModerationDecision.mediaOf(null, account.labels))
}

/**
 * A round profile picture loaded from [url]. Under it, and in its place while it loads, fails or is missing, is the first letter of [name].
 * Decorative: the name is always shown beside it.
 */
@Composable
fun Avatar(
    url: String?,
    name: String,
    size: Dp,
    modifier: Modifier = Modifier,
    /** A media label on the athlete or their profile: the picture stays blurred until [revealed] ([onReveal] on tap, when given). */
    blur: BlurReason? = null,
    revealed: Boolean = false,
    onReveal: (() -> Unit)? = null,
) {
    AvatarFrame(name, size, modifier) {
        if (url != null) {
            BlurredMedia(blur, revealed, onReveal, Modifier.fillMaxSize(), compact = true) {
                AsyncImage(url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
    }
}

/**
 * The circle behind an [Avatar], with [name]'s initial under [content]. For an image that isn't at a URL yet. A neutral tone, not the brand
 * violet, which DESIGN.md keeps for actions, selection and focus.
 */
@Composable
fun AvatarFrame(
    name: String,
    size: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            avatarInitial(name).string(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = if (size.value >= LARGE_AVATAR_DP) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.labelLarge,
        )
        content()
    }
}

private const val LARGE_AVATAR_DP = 56f
