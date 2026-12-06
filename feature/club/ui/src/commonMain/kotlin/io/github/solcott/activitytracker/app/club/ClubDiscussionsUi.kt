package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.AddPhotosTile
import io.github.solcott.activitytracker.app.ui.ChoiceOptions
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.RemovablePhotoTile
import io.github.solcott.activitytracker.app.ui.SignInAgainNoticeUi
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.rememberPhotoPicks
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.club_thread_photos
import io.github.solcott.activitytracker.composeApp.resources.club_thread_post
import io.github.solcott.activitytracker.composeApp.resources.club_thread_share
import io.github.solcott.activitytracker.composeApp.resources.club_thread_text
import io.github.solcott.activitytracker.composeApp.resources.club_thread_title
import io.github.solcott.activitytracker.composeApp.resources.details_add_photos
import io.github.solcott.activitytracker.composeApp.resources.details_remove_photo
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import org.jetbrains.compose.resources.stringResource

// The club page's Discussions (clubs/club-discussions): New thread, the threads as rows, and the New thread sheet.

/**
 * Discussions under the control: New thread for members, then the threads (pinned first with the Pin icon, announcements with their neutral
 * badge), paged as every list is; or, for a club without discussions, what a member is told and what an owner or admin may do.
 */
internal fun LazyListScope.discussions(state: ClubState) {
    val note = state.discussionsNote
    if (note != null) {
        item(key = "discussions-off") { DiscussionsOff(state, note.string()) }
        return
    }
    if (state.canPost) {
        item(key = "new-thread") {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                AppButton(onClick = { state.eventSink(ClubEvent.NewThread) }) { Text(ClubDiscussionTexts.newThread.string()) }
            }
        }
    }
    val retry = { state.eventSink(ClubEvent.RetryThreads) }
    pagedRefreshStatus(state.threads, UiError.Kind.LoadClubThreads, retry)
    val threads = state.threads.items
    if (threads.isNotEmpty()) {
        // One card of rows under "Threads (6)", split by hairlines (DESIGN.md "Card rows").
        item(key = "threads", contentType = "threads") {
            ClubSection(ClubPageTexts.threadsHeading(threads.size).string()) {
                AppStripCard(threads) { _, thread ->
                    ClubThreadRow(
                        thread,
                        isNew = state.isNew(thread),
                        onClick = { state.eventSink(ClubEvent.OpenThread(thread.uri.value)) },
                        shown = state.threadShown(thread),
                        clubName = state.content.data?.basic?.displayName.orEmpty(),
                    )
                }
            }
        }
    }
    pagedFooter(state.threads, UiError.Kind.LoadClubThreads, onRetry = retry) { EmptyListText(ClubDiscussionTexts.empty.string()) }
}

/** A member's line for a club without discussions, or an owner's or admin's with Turn on discussions (and sign in as the club first). */
@Composable
private fun DiscussionsOff(state: ClubState, note: String) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (state.canTurnOn) {
            if (state.turnOnNeedsClubSignIn) {
                // Turning discussions on is done as the club, whose session here predates them.
                ErrorText(UiError(UiError.Kind.ClubSessionMissing))
                AppButton(onClick = { state.eventSink(ClubEvent.SignInAsClub) }, enabled = !state.signingInAsClub) {
                    Text(ClubSettingsTexts.signIn(state.signingInAsClub).string())
                }
            } else {
                AppButton(onClick = { state.eventSink(ClubEvent.TurnOnDiscussions) }, enabled = !state.turningOn) {
                    Text(ClubDiscussionTexts.turnOn.string())
                }
            }
        }
    }
}

/**
 * A thread's row in its card of rows (design D5): the title over two lines at most, then, muted, the author and the start of the text; the
 * reply count and the last activity trailing as a small stat. A pinned thread leads with the Pin icon, an announcement carries its neutral
 * badge, and an unread one has its title in semibold after a 6px ink dot. The row reads as one element (design D9). [selected] marks the
 * open thread in the thread page's side pane.
 */
@Composable
@Suppress("LongMethod", "LongParameterList") // One row's parts in reading order; the thread, its marks and how it's listed.
internal fun ClubThreadRow(
    thread: ClubThreadView,
    isNew: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    shown: ClubThreadShown = ClubThreadShown.Whole,
    clubName: String = "",
) {
    // A thread the club took down keeps its place with nothing of what it said; one it hid is collapsed, Show opening it.
    when (shown) {
        ClubThreadShown.TakenDown ->
            return TakenDownPlaceholder(ClubModerationTexts.takenDownBy(clubName).string(), modifier.padding(vertical = 12.dp))
        ClubThreadShown.Hidden -> return HiddenCollapse(onShow = onClick, modifier = modifier)
        ClubThreadShown.Whole -> Unit
    }
    val now = LocalClock.current.now()
    val zone = LocalTimeZone.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val spoken = ClubPageTexts.threadSpoken(thread, isNew, now, zone).string()
    Row(
        modifier
            .fillMaxWidth()
            .highlight(selected = selected, placement = HighlightPlacement.Fill)
            .clickable(onClick = onClick)
            .highlightInset(placement = HighlightPlacement.Fill)
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
            },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isNew) Box(Modifier.size(UNREAD_DOT).background(MaterialTheme.colorScheme.onSurface, CircleShape))
                if (thread.pin != null) PlatformIcon(AppIcon.Pin, null, size = 16.dp, tint = muted)
                Text(
                    thread.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isNew) FontWeight.SemiBold else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            ClubDiscussionTexts.badge(thread)?.let { MarkBadge(it.string()) }
            Text(
                ClubPageTexts.threadLine(thread).string(),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                PlatformIcon(AppIcon.Comment, null, size = 14.dp, tint = muted)
                Text(ClubPageTexts.replyCount(thread).string(), style = MaterialTheme.typography.labelLarge)
            }
            Text(
                ClubDiscussionTexts.lastActivityShort(thread, now, zone).string(),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
        }
    }
}

private val UNREAD_DOT = 6.dp

/**
 * The New thread sheet (clubs/club-discussions "Writing a thread"): the title and text fields, each counting near its limit and red past
 * it, then the photos and the activity it shares as summary strips; Post is enabled once the title isn't empty and nothing is over. A
 * refused post says why over the fields and keeps what was typed.
 */
@Composable
internal fun ClubThreadSheet(draft: ClubThreadDraft) {
    val send = draft.eventSink
    AppBottomSheet(onDismiss = { send(ClubThreadDraftEvent.Cancel) }, sheetState = rememberAppSheetState()) {
        AppSheetHeader(
            title = ClubDiscussionTexts.newThread.string(),
            cancelLabel = stringResource(Res.string.action_cancel),
            onCancel = { send(ClubThreadDraftEvent.Cancel) },
            confirmLabel = stringResource(Res.string.club_thread_post),
            onConfirm = { send(ClubThreadDraftEvent.Post) },
            confirmEnabled = draft.canPost,
        )
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            draft.signInNotice?.let { notice -> SignInAgainNoticeUi(notice, { send(ClubThreadDraftEvent.SignInAgain) }) }
            AppTextField(
                draft.title,
                label = stringResource(Res.string.club_thread_title),
                isError = !draft.titleFits,
                supportingText = ClubDiscussionTexts.titleCounter(draft)?.string(),
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            AppTextField(
                draft.text,
                label = stringResource(Res.string.club_thread_text),
                isError = !draft.textFits,
                supportingText = ClubDiscussionTexts.textCounter(draft)?.string(),
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = TEXT_LINES),
                modifier = Modifier.fillMaxWidth(),
            )
            DraftStrips(draft)
        }
    }
}

@Composable
private fun DraftStrips(draft: ClubThreadDraft) {
    val send = draft.eventSink
    var photosOpen by rememberSaveable { mutableStateOf(false) }
    // Open from the start only for a draft that already shares something (a sheet restored with its choice), so it shows where it is.
    var embedOpen by rememberSaveable { mutableStateOf(draft.embed != null) }
    val picks = rememberPhotoPicks(maxItems = draft.photosLeft.coerceAtLeast(1)) { send(ClubThreadDraftEvent.PhotosPicked(it)) }
    AppStripCard {
        AppSummaryStrip(
            title = stringResource(Res.string.club_thread_photos),
            summary = ClubDiscussionTexts.photosSummary(draft).string(),
            isOpen = photosOpen,
            onToggle = { photosOpen = !photosOpen },
        ) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                draft.photos.forEachIndexed { index, photo ->
                    RemovablePhotoTile(stringResource(Res.string.details_remove_photo), { send(ClubThreadDraftEvent.RemovePhoto(index)) }) {
                        // Previews and screenshots draw the tile alone, as the activity form's do.
                        if (!LocalInspectionMode.current) {
                            AsyncImage(photo.bytes.toByteArray(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                    }
                }
                if (draft.canAddPhotos) {
                    AddPhotosTile(stringResource(Res.string.details_add_photos), picks::choose, preparing = picks.preparing)
                }
            }
        }
        AppStripDivider()
        AppSummaryStrip(
            title = stringResource(Res.string.club_thread_share),
            summary = ClubDiscussionTexts.embedSummary(draft).string(),
            isOpen = embedOpen,
            onToggle = { embedOpen = !embedOpen },
        ) {
            // One picker, grouped by kind under each group's title: only the chosen one is marked, whichever group it's in.
            val groups = ClubDiscussionTexts.embedGroups(draft, LocalClock.current.now(), LocalTimeZone.current)
            Column(Modifier.padding(bottom = 12.dp)) {
                groups.forEach { group ->
                    group.title?.let {
                        Text(
                            it.string(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp).semantics { heading() },
                        )
                    }
                    ChoiceOptions(
                        group.options,
                        selected = ClubDiscussionTexts.chosenEmbed(draft),
                        onSelect = { send(ClubDiscussionTexts.chooseEmbed(it)) },
                    )
                }
            }
        }
    }
}

private const val TEXT_LINES = 4
