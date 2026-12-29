package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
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
import io.github.solcott.activitytracker.app.media.PhotoLabels
import io.github.solcott.activitytracker.app.mentions.FormSheetColumn
import io.github.solcott.activitytracker.app.mentions.MentionHost
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.mentions.MentionTextField
import io.github.solcott.activitytracker.app.mentions.MentionedText
import io.github.solcott.activitytracker.app.ui.ChoiceOptions
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.PhotoDescriptionSheet
import io.github.solcott.activitytracker.app.ui.PhotoReminderNote
import io.github.solcott.activitytracker.app.ui.PhotoTilesRow
import io.github.solcott.activitytracker.app.ui.SignInAgainNoticeUi
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppRowGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppUnreadDot
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.adaptive.sheetGround
import io.github.solcott.activitytracker.app.ui.pagedCard
import io.github.solcott.activitytracker.app.ui.rememberPhotoPicks
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.club_thread_photos
import io.github.solcott.activitytracker.composeApp.resources.club_thread_post
import io.github.solcott.activitytracker.composeApp.resources.club_thread_share
import io.github.solcott.activitytracker.composeApp.resources.club_thread_text
import io.github.solcott.activitytracker.composeApp.resources.club_thread_title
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
        item(key = "discussions-off") {
            ClubSpaceOff(
                note.string(),
                canTurnOn = state.canTurnOn,
                needsClubSignIn = state.turnOnNeedsClubSignIn,
                signingIn = state.signingInAsClub,
                turningOn = state.turningOn,
                turnOnLabel = ClubDiscussionTexts.turnOn.string(),
                onTurnOn = { state.eventSink(ClubEvent.TurnOnDiscussions) },
                onSignIn = { state.eventSink(ClubEvent.SignInAsClub) },
            )
        }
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
    // Rows on the page under "Threads (6)", split by hairlines.
    pagedCard(
        state.threads,
        UiError.Kind.LoadClubThreads,
        retry,
        key = "threads",
        empty = { EmptyListText(ClubDiscussionTexts.empty.string()) },
    ) { threads ->
        AppRowGroup(threads, title = ClubPageTexts.threadsHeading(threads.size).string(), top = PageRhythm.GroupGap) { _, thread ->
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

/**
 * A thread's row (design D5): the title over two lines at most, then, muted, the author and the start of the text; the reply count and the
 * last activity trailing as a small stat. A pinned thread leads with the Pin icon, an announcement carries its neutral badge, and an unread
 * one has its title in semibold after a 6px ink dot. The row reads as one element (design D9). [selected] marks the open thread in the
 * thread page's side pane.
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
            .clickable(role = Role.Button, onClick = onClick)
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
                if (isNew) AppUnreadDot()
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
            val line = ClubPageTexts.threadLine(thread).string()
            val words = ClubPageTexts.threadWords(thread)
            MentionedText(
                remember(line, words) { words?.within(line) ?: MentionText(line) },
                maxLines = 1,
                style = MaterialTheme.typography.bodySmall.copy(color = muted),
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

/**
 * The New thread sheet (clubs/club-discussions "Writing a thread"): the title and text fields, each counting near its limit and red past
 * it, then the photos and the activity it shares as summary strips; Post is enabled once the title isn't empty and nothing is over. A
 * refused post says why over the fields and keeps what was typed.
 */
@Composable
internal fun ClubThreadSheet(draft: ClubThreadDraft) {
    val send = draft.eventSink
    AppBottomSheet(onDismiss = { send(ClubThreadDraftEvent.Cancel) }, sheetState = rememberAppSheetState()) {
        ClubThreadForm(draft)
    }
}

/** What [ClubThreadSheet] holds, with the text's mentions (feed/mentions); the title takes none. */
@Composable
fun ClubThreadForm(draft: ClubThreadDraft, modifier: Modifier = Modifier) {
    val send = draft.eventSink
    MentionHost(draft.mentions, modifier, ground = sheetGround) {
        Column(Modifier.fillMaxWidth()) {
            AppSheetHeader(
                title = ClubDiscussionTexts.newThread.string(),
                cancelLabel = stringResource(Res.string.action_cancel),
                onCancel = { send(ClubThreadDraftEvent.Cancel) },
                confirmLabel = stringResource(Res.string.club_thread_post),
                onConfirm = { send(ClubThreadDraftEvent.Post) },
                confirmEnabled = draft.canPost,
            )
            FormSheetColumn(Modifier.fillMaxWidth(), padding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
                draft.signInNotice?.let { notice -> SignInAgainNoticeUi(notice, { send(ClubThreadDraftEvent.SignInAgain) }) }
                AppTextField(
                    draft.title,
                    label = stringResource(Res.string.club_thread_title),
                    isError = !draft.titleFits,
                    supportingText = ClubDiscussionTexts.titleCounter(draft)?.string(),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
                MentionTextField(
                    draft.text,
                    draft.mentions,
                    label = stringResource(Res.string.club_thread_text),
                    isError = !draft.textFits,
                    supportingText = ClubDiscussionTexts.textCounter(draft)?.string(),
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = TEXT_LINES),
                )
                DraftStrips(draft)
            }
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
    AppGroup(top = 0.dp, inset = 0.dp) {
        AppSummaryStrip(
            title = stringResource(Res.string.club_thread_photos),
            summary = ClubDiscussionTexts.photosSummary(draft).string(),
            isOpen = photosOpen,
            onToggle = { photosOpen = !photosOpen },
        ) {
            PhotoTilesRow(
                count = draft.photos.size,
                canAdd = draft.canAddPhotos,
                picks = picks,
                onRemove = { send(ClubThreadDraftEvent.RemovePhoto(it)) },
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                descriptions = draft.descriptions,
            ) { index ->
                AsyncImage(
                    draft.photos[index].bytes.toByteArray(),
                    PhotoLabels.of(draft.photos[index].alt, index, draft.photos.size).string(),
                    Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            // feed/photo-descriptions: the thread posts from its header, so the reminder sits under the strip.
            PhotoReminderNote(draft.descriptions, Modifier.padding(bottom = 12.dp))
            PhotoDescriptionSheet(draft.descriptions) { index ->
                draft.photos.getOrNull(index)?.let {
                    AsyncImage(it.bytes.toByteArray(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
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
