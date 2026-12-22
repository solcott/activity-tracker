package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.slack.circuit.subcircuit.SubCircuitInject
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.SignInAgainNoticeUi
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.stringResource

/**
 * The Bluesky composer's sheet (feed/bluesky-cross-post): Cancel and Post in its header, the text with its grapheme count (in the error
 * colour past 300), the link card as Bluesky draws it, and one line saying replies and likes stay on Bluesky. A session that can't post
 * shows the sign-in-again notice over the text, which it keeps. Its words and conditions are Kotlin's (`BlueskyComposeTexts`,
 * `BlueskyComposeState`), shared with the native sheet.
 */
@SubCircuitInject(BlueskyComposeScreen::class, SessionScope::class)
@Composable
fun BlueskyComposeUi(state: BlueskyComposeState, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        AppSheetHeader(
            title = BlueskyComposeTexts.title.string(),
            cancelLabel = stringResource(Res.string.action_cancel),
            onCancel = { state.eventSink(BlueskyComposeEvent.Cancel) },
            confirmLabel = BlueskyComposeTexts.post.string(),
            onConfirm = { if (state.canPost) state.eventSink(BlueskyComposeEvent.Post) },
            confirmEnabled = state.canPost,
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.signInNotice?.let { notice ->
                SignInAgainNoticeUi(notice, onSignInAgain = { state.eventSink(BlueskyComposeEvent.SignInAgain) })
            }
            // Under Post, which failed: in view at any height, above the text the athlete keeps.
            state.error?.let { ErrorText(it, style = MaterialTheme.typography.bodyMedium) }
            AppTextField(
                state = state.text,
                modifier = Modifier.fillMaxWidth(),
                label = BlueskyComposeTexts.textLabel.string(),
                enabled = !state.posting,
                isError = state.overLimit,
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 4),
            )
            val description = BlueskyComposeTexts.countDescription(state).string()
            Text(
                BlueskyComposeTexts.count(state).string(),
                Modifier.fillMaxWidth().semantics { contentDescription = description },
                style = MaterialTheme.typography.labelMedium,
                color = if (state.overLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
            CardPreview(state.card)
            Text(
                BlueskyComposeTexts.repliesNote.string(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The link card as Bluesky draws it: the image across the top when there is one, then the title, two lines of description and the host. */
@Composable
private fun CardPreview(card: BlueskyCardPreview?) {
    AppCard {
        Column {
            card?.imageUrl?.let { url ->
                AsyncImage(
                    url,
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth().aspectRatio(CARD_ASPECT).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentScale = ContentScale.Crop,
                )
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (card == null) {
                    Text(
                        BlueskyComposeTexts.cardLoading.string(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        card.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (card.description.isNotBlank()) {
                        Text(card.description, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Row {
                        Text(
                            card.host,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** Bluesky's link card image is 1.91:1, the Open Graph shape the preview's images are drawn at. */
private const val CARD_ASPECT = 1.91f
