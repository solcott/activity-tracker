package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.moderation.ModerationTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.label_hidden_message
import io.github.solcott.activitytracker.composeApp.resources.label_hidden_show
import io.github.solcott.activitytracker.composeApp.resources.label_hidden_title
import io.github.solcott.activitytracker.composeApp.resources.label_show
import io.github.solcott.activitytracker.data.moderation.BlurReason
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.data.moderation.WarnReason
import org.jetbrains.compose.resources.stringResource

@Composable fun blurLabel(reason: BlurReason): String = ModerationTexts.blur(reason).string()

@Composable fun warnLabel(reason: WarnReason): String = ModerationTexts.warn(reason).string()

/**
 * [content] (a photo or avatar) blurred under [reason] until [revealed], with the reason and Show on top; tapping reveals it. On Android
 * before 12, where blur isn't drawn, the scrim alone covers it. Without a [reason] it's [content] as is.
 */
@Composable
fun BlurredMedia(
    reason: BlurReason?,
    revealed: Boolean,
    onReveal: (() -> Unit)?,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    BlurredMedia(reason?.let(ModerationTexts::blur), revealed, onReveal, modifier, compact = compact, content = content)
}

/**
 * [content] blurred under [label] (a label's reason, chosen in Kotlin) until [revealed], drawn as [cover] says, with the reason and Show on
 * top, or nothing on top when [compact]; tapping reveals it, unless there is no [onReveal], when the tap is what it lies in's. Without a
 * [label] it's [content] as is.
 */
@Composable
fun BlurredMedia(
    label: AppText?,
    revealed: Boolean,
    onReveal: (() -> Unit)?,
    modifier: Modifier = Modifier,
    cover: BlurCover = BlurCover.Default,
    compact: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val shown = label?.takeUnless { revealed }
    val radius = if (cover == BlurCover.Thumbnail) THUMB_BLUR_RADIUS else BLUR_RADIUS
    Box(modifier, contentAlignment = Alignment.Center) {
        // Covered, the photo is neither seen nor reachable: the scrim on top takes the tap, which reveals rather than opens it.
        Box(if (shown != null) Modifier.fillMaxSize().blur(radius).clearAndSetSemantics {} else Modifier.fillMaxSize()) { content() }
        if (shown != null) {
            val scrim =
                when (cover) {
                    BlurCover.Default -> Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = SCRIM_ALPHA))
                    BlurCover.Thumbnail -> Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = THUMB_SCRIM_ALPHA))
                    BlurCover.OnBlack -> Modifier
                }
            val thumbnail = cover == BlurCover.Thumbnail
            Column(
                Modifier.fillMaxSize()
                    .then(scrim)
                    .then(if (onReveal != null) Modifier.clickable(role = Role.Button, onClick = onReveal) else Modifier),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (thumbnail) 2.dp else 4.dp, Alignment.CenterVertically),
            ) {
                if (!compact) {
                    val typography = MaterialTheme.typography
                    Text(
                        shown.string(),
                        color = if (cover == BlurCover.OnBlack) Color.White else Color.Unspecified,
                        style = if (thumbnail) typography.labelSmall else typography.labelLarge,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        stringResource(Res.string.label_show),
                        style = if (thumbnail) typography.labelSmall else typography.labelMedium,
                        color = if (cover == BlurCover.OnBlack) Color.White else MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/** How [BlurredMedia] covers what it blurs: over a photo or avatar, over a small thumbnail, or a photo full screen on black. */
enum class BlurCover {
    Default,
    Thumbnail,
    OnBlack,
}

/**
 * The line a labeled subject shows above its content: a warning naming the label, the athlete's own note that their media is blurred for
 * everyone, or that their content was taken down. A [warn]ing on the content or its author shows whatever else applies (beside a blur, or
 * once a hidden subject is opened), since warnings never hide anything. Nothing when no label calls for one.
 */
@Composable
fun ModerationNotice(decision: ModerationDecision, isOwn: Boolean, modifier: Modifier = Modifier, warn: WarnReason? = null) {
    val notices = ModerationTexts.notices(decision, isOwn, warn)
    if (notices.isEmpty()) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        notices.forEach { NoticeChip(it.text.string(), error = it.isError) }
    }
}

@Composable
private fun NoticeChip(text: String, error: Boolean) {
    Text(
        text,
        Modifier.clip(CHIP_SHAPE)
            .background(if (error) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        color = if (error) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        style = MaterialTheme.typography.labelMedium,
    )
}

/** A hidden subject reached by URI, collapsed behind a warning until the viewer chooses to view it ([onShow]). */
@Composable
fun HiddenCard(onShow: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().clip(CARD_SHAPE).background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(Res.string.label_hidden_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(Res.string.label_hidden_message), style = MaterialTheme.typography.bodyMedium)
        AppSecondaryButton(onClick = onShow) { Text(stringResource(Res.string.label_hidden_show)) }
    }
}

private val BLUR_RADIUS = 24.dp
private val THUMB_BLUR_RADIUS = 16.dp

/** Opaque enough to hide the photo where blur isn't drawn. */
private const val SCRIM_ALPHA = 0.85f

/** A thumbnail's scrim lets more of its small blur through. */
private const val THUMB_SCRIM_ALPHA = 0.7f
private val CHIP_SHAPE = RoundedCornerShape(8.dp)
private val CARD_SHAPE = RoundedCornerShape(12.dp)
