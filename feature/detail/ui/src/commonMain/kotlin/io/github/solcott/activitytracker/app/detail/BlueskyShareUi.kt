package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.slack.circuit.subcircuit.SubCircuitContent
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * The owner's Bluesky row under Share (feed/bluesky-cross-post): Post to Bluesky opens the composer, Posting to Bluesky… is disabled while
 * the post is on its way, and Posted to Bluesky opens the post.
 */
@Composable
internal fun blueskyShareItems(page: ActivityDetailPage?): ImmutableList<AppMenuItem> {
    val row = page?.blueskyPost ?: return persistentListOf()
    val uris = LocalUriHandler.current
    val label = BlueskyComposeTexts.shareRow(row).string()
    val sink = page.eventSink
    return remember(row, label, sink) {
        persistentListOf(
            AppMenuItem(label, enabled = row != BlueskyPostRow.Pending) {
                when (row) {
                    BlueskyPostRow.Offer -> sink(ActivityDetailEvent.PostToBluesky)
                    BlueskyPostRow.Pending -> Unit
                    is BlueskyPostRow.Posted -> uris.openUri(row.url)
                }
            },
        )
    }
}

/** That an activity no longer Public is still posted to Bluesky (feed/bluesky-cross-post), with Delete post (or Sign in again) and Open. */
@Composable
internal fun StillPostedNotice(manage: ActivityManage?, eventSink: (ActivityDetailEvent) -> Unit, modifier: Modifier = Modifier) {
    val url = manage?.stillPosted ?: return
    val uris = LocalUriHandler.current
    AppNotice(
        title = BlueskyComposeTexts.stillPostedTitle.string(),
        line = BlueskyComposeTexts.stillPostedLine(manage).string(),
        modifier = modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (manage.canDeletePost) {
                AppSecondaryButton(onClick = { eventSink(ActivityDetailEvent.DeleteBlueskyPost) }, enabled = !manage.busy) {
                    Text(BlueskyComposeTexts.deletePost.string())
                }
            } else {
                AppSecondaryButton(onClick = { eventSink(ActivityDetailEvent.SignInAgain) }) {
                    Text(BlueskyComposeTexts.signInAgain.string())
                }
            }
            AppTextButton(onClick = { uris.openUri(url) }) { Text(BlueskyComposeTexts.openPost.string()) }
        }
    }
}

/** The Bluesky composer in a sheet over the page while it's open. */
@Composable
internal fun BlueskyComposerHost(page: ActivityDetailPage?) {
    val screen = page?.composer ?: return
    val sink = page.eventSink
    AppBottomSheet(
        onDismiss = { sink(ActivityDetailEvent.Composer(BlueskyComposeOuterEvent.Closed)) },
        sheetState = rememberAppSheetState(),
    ) {
        SubCircuitContent(screen, outerEventSink = { sink(ActivityDetailEvent.Composer(it)) })
    }
}
