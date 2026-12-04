package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.interactions.CommentComposer
import io.github.solcott.activitytracker.app.interactions.LoadMoreNearTheEnd
import io.github.solcott.activitytracker.app.interactions.comments
import io.github.solcott.activitytracker.app.report.ReportingHost
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LikeButton
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.shownNameLabel
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.club_thread_delete
import io.github.solcott.activitytracker.composeApp.resources.club_thread_delete_detail
import io.github.solcott.activitytracker.composeApp.resources.club_thread_delete_question
import io.github.solcott.activitytracker.composeApp.resources.club_thread_like
import io.github.solcott.activitytracker.composeApp.resources.club_thread_menu
import io.github.solcott.activitytracker.composeApp.resources.club_thread_not_found
import io.github.solcott.activitytracker.composeApp.resources.club_thread_pin_sign_in
import io.github.solcott.activitytracker.composeApp.resources.club_thread_unlike
import io.github.solcott.activitytracker.composeApp.resources.club_threads_heading
import io.github.solcott.activitytracker.composeApp.resources.like_count
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubThreadEmbedView
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A club thread's page (clubs/club-discussions "The thread page"): the body (title, author, time, text, photos, and what it shares or
 * Unavailable), then the shared comments block, with the comment field at the foot for members. The bar's menu offers Delete to the author
 * and Pin, Unpin and Mark as announcement to owners and admins. From 840dp the club's threads stay in a 400dp side pane beside it.
 */
@CircuitInject(ClubThreadScreen::class, SessionScope::class)
@Composable
fun ClubThreadUi(state: ClubThreadState, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val page = state.page.takeIf { !state.notFound }
    page?.let { LoadMoreNearTheEnd(listState, it.comments) }
    val retry = { state.eventSink(ClubThreadEvent.Retry) }
    WithWindowWidth(modifier) { width ->
        ListScreen(
            // The thread's title heads its body, so the bar names nothing over it.
            title = "",
            onBack = { state.eventSink(ClubThreadEvent.Back) },
            content = state.content,
            errorKind = UiError.Kind.LoadClubThread,
            onRetry = retry,
            listState = listState,
            verticalPadding = 12.dp,
            notFound = if (state.notFound) stringResource(Res.string.club_thread_not_found) else null,
            actions = { page?.let { ThreadMenu(it, state.eventSink) } },
            bottomBar = { page?.takeIf { !it.comments.readOnly }?.let { Composer(it) } },
            sidePane = if (width == WindowWidth.Expanded) ({ ThreadsPane(state) }) else null,
        ) { loaded ->
            item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadClubThread, retry) }
            body(loaded, state.eventSink)
            comments(loaded.comments, state.reporting)
        }
    }
    ReportingHost(state.reporting)
    if (page?.confirmDelete == true) {
        AppConfirmDialog(
            title = stringResource(Res.string.club_thread_delete_question),
            message = stringResource(Res.string.club_thread_delete_detail),
            confirmLabel = stringResource(Res.string.club_thread_delete),
            destructive = true,
            onConfirm = { state.eventSink(ClubThreadEvent.ConfirmDelete) },
            onDismiss = { state.eventSink(ClubThreadEvent.DismissDelete) },
        )
    }
}

/** The bar's "…" menu, when the viewer may do anything to the thread. */
@Composable
private fun ThreadMenu(page: ClubThreadPage, send: (ClubThreadEvent) -> Unit) {
    val menu = page.menu
    if (menu.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    val items =
        menu
            .map { item ->
                AppMenuItem(ClubDiscussionTexts.menuLabel(item).string(), destructive = item == ClubThreadMenuItem.Delete) {
                    send(ClubThreadEvent.Menu(item))
                }
            }
            .toImmutableList()
    Box {
        AppIconButton(AppIcon.More, stringResource(Res.string.club_thread_menu), onClick = { open = true }, enabled = !page.acting)
        AppMenu(expanded = open, onDismiss = { open = false }, items = items)
    }
}

/** The thread itself: badge, author and time, text, photos, what it shares, and its like. */
private fun LazyListScope.body(page: ClubThreadPage, send: (ClubThreadEvent) -> Unit) {
    item(key = "thread") {
        val thread = page.thread
        val now = LocalClock.current.now()
        val zone = LocalTimeZone.current
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            page.error?.let { ErrorText(it) }
            if (page.pinNeedsClubSignIn) {
                Text(stringResource(Res.string.club_thread_pin_sign_in), style = MaterialTheme.typography.bodyMedium, color = muted)
                AppTextButton(onClick = { send(ClubThreadEvent.SignInAsClub) }, enabled = !page.signingInAsClub) {
                    Text(ClubSettingsTexts.signIn(page.signingInAsClub).string())
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (thread.pin != null) PlatformIcon(AppIcon.Pin, ClubDiscussionTexts.pinned.string(), size = 18.dp, tint = muted)
                ClubDiscussionTexts.badge(thread)?.let { MarkBadge(it.string()) }
            }
            Text(thread.title, style = MaterialTheme.typography.headlineSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(thread.author.avatar, shownNameLabel(thread.author), AUTHOR_AVATAR)
                Text(ClubDiscussionTexts.posted(thread, now, zone).string(), style = MaterialTheme.typography.bodyMedium, color = muted)
            }
            thread.text?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            Photos(page)
            thread.embed?.let { Embed(it, send) }
            Likes(page, send)
        }
    }
}

@Composable
private fun Photos(page: ClubThreadPage) {
    val images = page.thread.images.orEmpty()
    if (images.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        images.forEach { image ->
            val ratio = image.aspectRatio?.let { it.width.toFloat() / it.height } ?: DEFAULT_RATIO
            Box(
                Modifier.fillMaxWidth()
                    .aspectRatio(ratio)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                if (!LocalInspectionMode.current) {
                    AsyncImage(image.fullsize, image.alt, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
        }
    }
}

/** What the thread shares, as a card that opens it; one the viewer may not see reads "Unavailable" and opens nothing. */
@Composable
private fun Embed(embed: ClubThreadEmbedView, send: (ClubThreadEvent) -> Unit) {
    val kind = ClubDiscussionTexts.embedKind(embed)
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            kind?.let {
                Text(it.string(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                ClubDiscussionTexts.embed(embed).string(),
                style = MaterialTheme.typography.bodyLarge,
                color = if (kind == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
    if (kind == null) AppCard(content = content) else AppCard(onClick = { send(ClubThreadEvent.OpenEmbed) }, content = content)
}

@Composable
private fun Likes(page: ClubThreadPage, send: (ClubThreadEvent) -> Unit) {
    val count = page.thread.likeCount
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (page.offersLike) {
            LikeButton(
                page.liked,
                stringResource(if (page.liked) Res.string.club_thread_unlike else Res.string.club_thread_like),
                onClick = { send(ClubThreadEvent.Like) },
            )
        }
        if (count > 0) {
            Text(
                pluralStringResource(Res.plurals.like_count, count.toInt(), count.toInt()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The comment field at the foot, over a hairline, above the keyboard and the navigation bar, as on the Comments screen. */
@Composable
private fun Composer(page: ClubThreadPage) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            CommentComposer(page.comments, Modifier.readableWidth().padding(horizontal = 16.dp, vertical = 8.dp))
        }
    }
}

/** The club's threads beside the open one in a wide window, the open one marked. */
@Composable
private fun ThreadsPane(state: ClubThreadState) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(Res.string.club_threads_heading), style = MaterialTheme.typography.titleSmall)
        state.threads.items.forEach { thread ->
            ClubThreadRow(
                thread,
                isNew = false,
                onClick = { state.eventSink(ClubThreadEvent.OpenThread(thread.uri.value)) },
                selected = state.isOpen(thread),
            )
        }
    }
}

private val AUTHOR_AVATAR = 28.dp
private const val DEFAULT_RATIO = 4f / 3f
