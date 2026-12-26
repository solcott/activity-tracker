package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.interactions.CommentComposerBar
import io.github.solcott.activitytracker.app.interactions.CommentsTexts
import io.github.solcott.activitytracker.app.interactions.LoadMoreNearTheEnd
import io.github.solcott.activitytracker.app.interactions.commentNotThere
import io.github.solcott.activitytracker.app.interactions.comments
import io.github.solcott.activitytracker.app.interactions.landOnComment
import io.github.solcott.activitytracker.app.media.PhotoLabels
import io.github.solcott.activitytracker.app.mentions.LinkedText
import io.github.solcott.activitytracker.app.report.ReportingHost
import io.github.solcott.activitytracker.app.ui.AuthorHeader
import io.github.solcott.activitytracker.app.ui.CardAction
import io.github.solcott.activitytracker.app.ui.CardActionRow
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LikeAction
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppMoreMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.SelectableText
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.club_tab_discussions
import io.github.solcott.activitytracker.composeApp.resources.club_thread_delete
import io.github.solcott.activitytracker.composeApp.resources.club_thread_delete_detail
import io.github.solcott.activitytracker.composeApp.resources.club_thread_delete_question
import io.github.solcott.activitytracker.composeApp.resources.club_thread_menu
import io.github.solcott.activitytracker.composeApp.resources.club_thread_not_found
import io.github.solcott.activitytracker.composeApp.resources.club_thread_pin_sign_in
import io.github.solcott.activitytracker.composeApp.resources.club_threads_heading
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubThreadEmbedView
import kotlinx.collections.immutable.toImmutableList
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
    // Under its refresh line and the thread itself.
    val landing = landOnComment(listState, page?.comments, before = 2)
    val retry = { state.eventSink(ClubThreadEvent.Retry) }
    WithWindowWidth(modifier) { width ->
        ListScreen(
            // The bar says where the thread lives; its own title heads the post card (design D6).
            title = stringResource(Res.string.club_tab_discussions),
            onBack = { state.eventSink(ClubThreadEvent.Back) },
            content = state.content,
            errorKind = UiError.Kind.LoadClubThread,
            onRetry = retry,
            listState = listState,
            verticalPadding = 12.dp,
            notFound = if (state.notFound) stringResource(Res.string.club_thread_not_found) else null,
            actions = { page?.let { ThreadMenu(it, state.eventSink) } },
            bottomBar = {
                page
                    ?.takeIf { !it.comments.readOnly }
                    ?.let { CommentComposerBar(it.comments, hint = ClubPageTexts.replyHint(it.thread).string()) }
            },
            sidePane = if (width == WindowWidth.Expanded) ({ ThreadsPane(state) }) else null,
        ) { loaded ->
            item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadClubThread, retry) }
            commentNotThere(loaded.comments)
            body(loaded, state.eventSink)
            comments(
                loaded.comments,
                state.reporting,
                heading = ClubPageTexts.repliesHeading(loaded.comments),
                landing = landing,
            )
        }
    }
    ReportingHost(state.reporting)
    if (page?.appealing == true) {
        AppealSheet(
            state.appealNote,
            sending = page.sendingAppeal,
            onSend = { state.eventSink(ClubThreadEvent.SendAppeal) },
            onClose = { state.eventSink(ClubThreadEvent.CloseAppeal) },
        )
    }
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
    val menu = page.menuOptions
    if (menu.isEmpty()) return
    val items =
        menu.map { option -> AppMenuItem(option.label.string(), destructive = option.destructive) { send(option.event) } }.toImmutableList()
    AppMoreMenu(stringResource(Res.string.club_thread_menu), items, enabled = !page.acting)
}

/**
 * The thread as a post card (design D6): the author's person line (avatar, name with their role's badge, when), the pin and announcement
 * marks, the title in title-large, the text, its photos, what it shares, and its action row ([CardActionRow]). A thread the club took down
 * or hid keeps its place as the moderation parts draw it, with the author's notice and Appeal over it.
 */
private fun LazyListScope.body(page: ClubThreadPage, send: (ClubThreadEvent) -> Unit) {
    item(key = "thread") {
        val thread = page.thread
        val now = LocalClock.current.now()
        val zone = LocalTimeZone.current
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            page.error?.let { ErrorText(it) }
            page.notice?.let { ModerationNoticeCard(it, onAppeal = { send(ClubThreadEvent.Appeal) }) }
            when (page.shown) {
                ClubThreadShown.TakenDown -> return@Column TakenDownPlaceholder(page.takenDownLine.string())
                ClubThreadShown.Hidden -> return@Column AppCard { HiddenCollapse(onShow = { send(ClubThreadEvent.ShowHidden) }) }
                ClubThreadShown.Whole -> Unit
            }
            if (page.pinNeedsClubSignIn) {
                Text(stringResource(Res.string.club_thread_pin_sign_in), style = MaterialTheme.typography.bodyMedium, color = muted)
                AppTextButton(onClick = { send(ClubThreadEvent.SignInAsClub) }, enabled = !page.signingInAsClub) {
                    Text(ClubSettingsTexts.signIn(page.signingInAsClub).string())
                }
            }
            AppCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        AuthorHeader(
                            thread.author,
                            Modifier.weight(1f),
                            avatarSize = AUTHOR_AVATAR,
                            beside = { page.authorRole?.let { MarkBadge(it.string()) } },
                        ) {
                            Text(
                                CommentsTexts.posted(thread.createdAt, now, zone).string(),
                                style = MaterialTheme.typography.bodySmall,
                                color = muted,
                            )
                        }
                        if (thread.pin != null) PlatformIcon(AppIcon.Pin, ClubDiscussionTexts.pinned.string(), size = 18.dp, tint = muted)
                        ClubDiscussionTexts.badge(thread)?.let { MarkBadge(it.string()) }
                    }
                    SelectableText {
                        Text(thread.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    }
                    page.text?.let {
                        LinkedText(
                            it,
                            onOpen = { target -> send(ClubThreadEvent.OpenMention(target)) },
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    Photos(page)
                    thread.embed?.let { Embed(it, send) }
                    Actions(page, send)
                }
            }
        }
    }
}

@Composable
private fun Photos(page: ClubThreadPage) {
    val photos = page.photos
    if (photos.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        photos.forEachIndexed { index, photo ->
            Box(
                Modifier.fillMaxWidth()
                    .aspectRatio(photo.ratio)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                if (!LocalInspectionMode.current) {
                    AsyncImage(
                        photo.url,
                        PhotoLabels.of(photo.alt, index, photos.size).string(),
                        Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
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

/**
 * The thread's action row (DESIGN.md "Action row"): Like with its count, a button on someone else's thread and amber once given, then the
 * reply count. Flush, so the like icon lines up with the thread's text.
 */
@Composable
private fun Actions(page: ClubThreadPage, send: (ClubThreadEvent) -> Unit) {
    val thread = page.thread
    CardActionRow(
        like = {
            LikeAction(
                CommentsTexts.likes(thread.likeCount),
                CommentsTexts.like.string(),
                ({ send(ClubThreadEvent.Like) }).takeIf { page.offersLike },
                liked = page.liked,
            )
        },
        comment = { CardAction(AppIcon.Comment, ClubPageTexts.replies(page.comments), ClubPageTexts.repliesLabel.string(), null) },
        flush = true,
    )
}

/** The club's threads beside the open one in a wide window, the open one marked. */
@Composable
private fun ThreadsPane(state: ClubThreadState) {
    val threads = state.threads.items
    ClubSection(stringResource(Res.string.club_threads_heading)) {
        AppStripCard(threads) { _, thread ->
            ClubThreadRow(
                thread,
                isNew = false,
                onClick = { state.eventSink(ClubThreadEvent.OpenThread(thread.uri.value)) },
                selected = state.isOpen(thread),
                shown = ClubLabels.shown(thread, state.page?.viewerDid?.value.orEmpty()),
                clubName = state.page?.clubName.orEmpty(),
            )
        }
    }
}

private val AUTHOR_AVATAR = 40.dp
