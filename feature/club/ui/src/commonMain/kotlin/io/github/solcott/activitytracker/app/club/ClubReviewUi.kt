@file:Suppress("TooManyFunctions") // The review page, its answer bar, its sheets and its side pane.

package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.ContentShown
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoice
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoiceList
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppDestructiveButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.action_done
import io.github.solcott.activitytracker.data.clubs.ReviewAnswer
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * A club's review (clubs/club-moderation): one open report at a time, the muted line saying where and how long ago, the reported thing as
 * the club draws it, its reasons with their counts and the rule reporters cited, and the subject's earlier answers in one card, then the
 * reporters' notes, over the answer bar pinned at the foot: Keep, Hide, Take down (outlined in the error colour), and ⋯ with Remove and Ban
 * for someone in the club; Skip is in the top bar beside the position. Answering moves straight to the next; after the last the page says
 * All reviewed. From 840dp the open reports sit in a 400dp side pane, the current one marked.
 */
@CircuitInject(ClubReviewScreen::class, SessionScope::class)
@Composable
fun ClubReviewUi(state: ClubReviewState, modifier: Modifier = Modifier) {
    val send = state.eventSink
    WithWindowWidth(modifier) { width ->
        ListScreen(
            title = ClubModerationTexts.reviewTitle.string(),
            onBack = { send(ClubReviewEvent.Back) },
            content = state.queue,
            errorKind = UiError.Kind.LoadClubReports,
            onRetry = { send(ClubReviewEvent.Retry) },
            verticalPadding = 12.dp,
            actions = {
                state.position?.let {
                    Text(
                        it.string(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
                if (state.offersAnswers) {
                    AppTextButton(onClick = { send(ClubReviewEvent.Skip) }, enabled = state.canAnswer) {
                        Text(ClubModerationTexts.skip.string())
                    }
                }
            },
            bottomBar = {
                if (state.offersAnswers) {
                    AnswerBar(state, endInset = if (width == WindowWidth.Expanded) SIDE_PANE else 0.dp)
                }
            },
            sidePane = if (width == WindowWidth.Expanded) ({ reports -> ReportsPane(state, reports) }) else null,
        ) {
            item(key = "refresh") { RefreshStatus(state.queue, UiError.Kind.LoadClubReports, { send(ClubReviewEvent.Retry) }) }
            review(state)
        }
    }
    state.confirming?.let { Confirmation(state, it) }
    if (state.notesOpen) NotesSheet(state)
}

private fun LazyListScope.review(state: ClubReviewState) {
    val send = state.eventSink
    state.error?.let { error ->
        item(key = "error") {
            Column {
                ErrorText(error)
                AppTextButton(onClick = { send(ClubReviewEvent.DismissError) }) { Text(stringResource(Res.string.action_cancel)) }
            }
        }
    }
    when {
        !state.canReview -> {
            item(key = "signIn") {
                AppNotice(
                    ClubModerationTexts.review.string(),
                    ClubSettingsTexts.signIn(state.signingIn).string(),
                    action = {
                        AppButton(onClick = { send(ClubReviewEvent.SignInAsClub) }, enabled = !state.signingIn) {
                            Text(ClubSettingsTexts.signIn(state.signingIn).string())
                        }
                    },
                )
            }
        }
        state.done -> item(key = "done") { Done(state) }
        else -> state.current?.let { current(state, it) }
    }
}

/** The report under review: where and when it was reported, then its detail once loaded. */
private fun LazyListScope.current(state: ClubReviewState, report: OpenReport) {
    val send = state.eventSink
    item(key = "line:${report.subject}") {
        Text(
            ClubModerationTexts.reportedIn(state.clubName, report.firstReportedAt, LocalClock.current.now()).string(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    when (val shown = state.detailShown) {
        is ContentShown.Content -> state.shownDetail?.let { detail(state, it) }
        else ->
            item(key = "detailStatus") {
                if (shown == ContentShown.Progress) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        AppProgressIndicator(Modifier.testTag(TestTags.LOADING), small = true)
                    }
                } else {
                    (shown as? ContentShown.Failure)?.let { ErrorRetryRow(it.error, { send(ClubReviewEvent.Retry) }) }
                }
            }
    }
}

private fun LazyListScope.detail(state: ClubReviewState, detail: ReviewDetail) {
    val send = state.eventSink
    item(key = "report") { ReportCard(state, detail, Modifier.padding(top = 8.dp)) }
    if (detail.notes.isNotEmpty()) {
        item(key = "notes") {
            AppCard(Modifier.padding(top = 12.dp)) {
                StripRow(
                    ClubModerationTexts.notes(detail.notes.size).string(),
                    preview = detail.notes.first().text,
                    onClick = { send(ClubReviewEvent.ShowNotes) },
                )
            }
        }
    }
}

/**
 * The report in one card: the subject as the club shows it, then why it was reported with the rule the reporters cite, then the earlier
 * answers, in brief and all of them once opened in place.
 */
@Composable
private fun ReportCard(state: ClubReviewState, detail: ReviewDetail, modifier: Modifier = Modifier) {
    val zone = LocalTimeZone.current
    AppCard(modifier) {
        Column {
            Subject(detail.subject)
            detail.appeal?.let { appeal ->
                AppStripDivider()
                Appeal(appeal)
            }
            if (detail.reasons.isNotEmpty() || detail.citedRule != null) {
                AppStripDivider()
                Reasons(detail)
            }
            ClubModerationTexts.historySummary(detail.history, zone)?.string()?.let { summary ->
                AppStripDivider()
                StripRow(summary, onClick = { state.eventSink(ClubReviewEvent.ToggleHistory) })
                if (state.historyOpen) {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        detail.history.forEach { entry ->
                            Text(
                                ClubModerationTexts.historyLine(entry, zone).string(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** That the author appealed the club's last answer, and when, then their note. */
@Composable
private fun Appeal(appeal: ReviewAppeal) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).semantics(mergeDescendants = true) {}) {
        Text(ClubModerationTexts.appealed(appeal, LocalClock.current.now()).string(), style = MaterialTheme.typography.bodyLarge)
        ClubModerationTexts.appealQuote(appeal)?.let { note ->
            Text(
                note.string(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** Each reason with how many reported it so, spoken as one sentence, then the rule the reporters cite. */
@Composable
private fun Reasons(detail: ReviewDetail) {
    val spoken = ClubModerationTexts.reasonsSpoken(detail.reasons)?.string().orEmpty()
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Column(Modifier.clearAndSetSemantics { contentDescription = spoken }) {
            detail.reasons.forEach { reason ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        ClubModerationTexts.reason(reason.reasonType).string(),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        ClubModerationTexts.reportCount(reason.count).string(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        detail.citedRule?.let { rule ->
            Text(
                ClubModerationTexts.cited(rule).string(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** A row of a card that opens something: [text], the start of what it opens under it ([preview], quoted), and a chevron. */
@Composable
private fun StripRow(text: String, onClick: () -> Unit, preview: String? = null) {
    Row(
        Modifier.fillMaxWidth().highlight().clickable(onClick = onClick).highlightInset(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            preview?.let {
                Text(
                    "“$it”",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        PlatformIcon(AppIcon.Chevron, null, size = 20.dp)
    }
}

/** The reported thing as it shows in the club: a post under its author's small avatar and name, a member as a person row. */
@Composable
private fun Subject(subject: ReviewSubject) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (subject) {
            is ReviewSubject.Thread -> {
                subject.author?.let { Byline(it) }
                Text(subject.title, style = MaterialTheme.typography.titleMedium)
                subject.text?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            }
            is ReviewSubject.Comment -> {
                subject.author?.let { Byline(it) }
                Text(subject.text, style = MaterialTheme.typography.bodyLarge)
                subject.threadTitle?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            is ReviewSubject.Event -> {
                Text(subject.name, style = MaterialTheme.typography.titleMedium)
                subject.place?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            is ReviewSubject.Member ->
                subject.actor?.let { PersonRow(it, onClick = null) } ?: Text(subject.did, style = MaterialTheme.typography.bodyLarge)
            is ReviewSubject.Unavailable ->
                Text(
                    ClubModerationTexts.unavailable(subject.kind).string(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
        }
    }
}

/** A post's author as the club's discussions name them: a small avatar and the name. */
@Composable
private fun Byline(author: ProfileViewBasic) {
    val name = author.displayName ?: author.handle.value
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Avatar(author.avatar, name, BYLINE_AVATAR)
        Text(name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The answer bar, on Surface Variant at the foot: Keep, Hide, Take down and ⋯ (Skip is in the top bar); nothing filled. */
@Composable
private fun AnswerBar(state: ClubReviewState, endInset: Dp) {
    val send = state.eventSink
    val enabled = state.canAnswer
    var menuOpen by remember { mutableStateOf(false) }
    // Under the review's column only: a wide window's side pane keeps its own ground.
    Row(
        Modifier.fillMaxWidth()
            .padding(end = endInset)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.offersReverse) {
            // On an appeal: Reverse, then Keep naming what it keeps; the other label waits in the ⋯ menu.
            AppSecondaryButton(onClick = { send(ClubReviewEvent.Answer(ReviewAnswer.REVERSE)) }, Modifier.weight(1f), enabled = enabled) {
                Text(ClubModerationTexts.answer(ReviewAnswer.REVERSE).string())
            }
            AppSecondaryButton(onClick = { send(ClubReviewEvent.Answer(ReviewAnswer.KEEP)) }, Modifier.weight(1.4f), enabled = enabled) {
                Text(state.keepText.string(), maxLines = 1, softWrap = false)
            }
        } else {
            // Keep and Hide share what Take down, kept on one line, leaves of the bar's width.
            val share = if (state.offersLabels) Modifier.weight(1f) else Modifier
            AppSecondaryButton(onClick = { send(ClubReviewEvent.Answer(ReviewAnswer.KEEP)) }, share, enabled = enabled) {
                Text(state.keepText.string())
            }
            if (state.offersLabels) {
                AppSecondaryButton(onClick = { send(ClubReviewEvent.Answer(ReviewAnswer.HIDE)) }, Modifier.weight(1f), enabled = enabled) {
                    Text(ClubModerationTexts.answer(ReviewAnswer.HIDE).string())
                }
                AppDestructiveButton(
                    onClick = { send(ClubReviewEvent.Answer(ReviewAnswer.TAKE_DOWN)) },
                    enabled = enabled,
                ) {
                    Text(ClubModerationTexts.answer(ReviewAnswer.TAKE_DOWN).string(), maxLines = 1, softWrap = false)
                }
            }
        }
        if (state.offersMenu) {
            val items: ImmutableList<AppMenuItem> =
                ReviewAnswer.entries
                    .filter(state::inMenu)
                    .map { answer ->
                        AppMenuItem(ClubModerationTexts.answer(answer).string(), destructive = answer != ReviewAnswer.HIDE) {
                            send(ClubReviewEvent.Answer(answer))
                        }
                    }
                    .toImmutableList()
            Box {
                AppIconButton(AppIcon.More, ClubModerationTexts.more.string(), onClick = { menuOpen = true }, enabled = enabled)
                AppMenu(expanded = menuOpen, onDismiss = { menuOpen = false }, items = items)
            }
        }
    }
}

/** Take down asks which rule was broken; Reverse, Remove and Ban ask to be sure. */
@Composable
private fun Confirmation(state: ClubReviewState, confirm: ReviewConfirm) {
    val send = state.eventSink
    val kind = state.current?.kind ?: ReviewSubjectKind.Other
    val name = subjectName(state.shownDetail?.subject)
    val title = ClubModerationTexts.confirmTitle(confirm, kind, name).string()
    if (confirm.answer != ReviewAnswer.TAKE_DOWN) {
        AppConfirmDialog(
            title = title,
            message = ClubModerationTexts.confirmMessage(confirm, null).string(),
            confirmLabel = ClubModerationTexts.confirmButton(confirm.answer).string(),
            destructive = confirm.destructive,
            onConfirm = { send(ClubReviewEvent.Confirm) },
            onDismiss = { send(ClubReviewEvent.CancelConfirm) },
        )
        return
    }
    val ruleTitle = state.rules.firstOrNull { state.isChosenRule(it) }?.title
    AppBottomSheet(onDismiss = { send(ClubReviewEvent.CancelConfirm) }, sheetState = rememberAppSheetState()) {
        AppSheetHeader(
            title = title,
            cancelLabel = stringResource(Res.string.action_cancel),
            onCancel = { send(ClubReviewEvent.CancelConfirm) },
            confirmLabel = ClubModerationTexts.confirmButton(confirm.answer).string(),
            onConfirm = { send(ClubReviewEvent.Confirm) },
            confirmEnabled = !state.answering,
            destructive = true,
        )
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(ClubModerationTexts.confirmMessage(confirm, ruleTitle).string(), style = MaterialTheme.typography.bodyMedium)
            if (state.rules.isNotEmpty()) {
                Text(
                    ClubModerationTexts.whichRule.string(),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.semantics { heading() },
                )
                val choices =
                    (state.rules.mapIndexed { index, rule ->
                            AppChoice(rule.uri, ClubModerationTexts.numberedRule(index + 1, rule.title).string())
                        } + AppChoice(NO_RULE, ClubModerationTexts.noRule.string()))
                        .toImmutableList()
                AppChoiceList(
                    choices,
                    selected = confirm.rule ?: NO_RULE,
                    onSelect = { key ->
                        send(ClubReviewEvent.PickRule(key.takeUnless { it == NO_RULE }))
                    },
                )
            }
        }
    }
}

private fun subjectName(subject: ReviewSubject?): String =
    when (subject) {
        is ReviewSubject.Member -> subject.actor?.let { it.displayName ?: it.handle.value } ?: subject.did
        is ReviewSubject.Thread -> subject.author?.let { it.displayName ?: it.handle.value }.orEmpty()
        is ReviewSubject.Comment -> subject.author?.let { it.displayName ?: it.handle.value }.orEmpty()
        else -> ""
    }

/** The reporters' notes, oldest first. */
@Composable
private fun NotesSheet(state: ClubReviewState) {
    val notes = state.shownDetail?.notes.orEmpty()
    AppBottomSheet(onDismiss = { state.eventSink(ClubReviewEvent.HideNotes) }, sheetState = rememberAppSheetState()) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                ClubModerationTexts.notes(notes.size).string(),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            notes.forEach { Text(it.text, style = MaterialTheme.typography.bodyLarge) }
        }
    }
}

/** After the last report: All reviewed, how many were answered and skipped, and Done back to where the review was opened. */
@Composable
private fun Done(state: ClubReviewState) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(ClubModerationTexts.allReviewed.string(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        if (state.answered + state.skipped > 0) {
            Text(
                ClubModerationTexts.doneSummary(state.answered, state.skipped).string(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AppSecondaryButton(onClick = { state.eventSink(ClubReviewEvent.Back) }, Modifier.padding(top = 16.dp)) {
            Text(stringResource(Res.string.action_done))
        }
    }
}

/**
 * The open reports beside the review in a wide window, the current one marked and those answered in this pass marked Answered; any opens
 * it.
 */
@Composable
private fun ReportsPane(state: ClubReviewState, reports: ImmutableList<OpenReport>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppSectionHeader(ClubModerationTexts.toReview(state.waitingCount).string())
        reports.forEach { report ->
            AppCard(onClick = { state.eventSink(ClubReviewEvent.Select(report.subject)) }) {
                Column(
                    Modifier.fillMaxWidth().highlight(selected = state.isCurrent(report)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(ClubModerationTexts.kindLabel(report.kind).string(), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        state.paneLine(report).string(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private const val NO_RULE = "none"
private val BYLINE_AVATAR = 24.dp

/** The side pane's width (DESIGN.md "Wide windows"), which the answer bar stays clear of. */
private val SIDE_PANE = 400.dp
