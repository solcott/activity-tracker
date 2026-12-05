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
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.ContentShown
import io.github.solcott.activitytracker.app.UiError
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
import io.github.solcott.activitytracker.data.clubs.ReviewAnswer
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * A club's review (clubs/club-moderation): one open report at a time, the muted line saying where and how long ago, the reported thing as
 * the club draws it, its reasons with their counts, the rule reporters cited, the reporters' notes and the subject's earlier answers, over
 * the answer bar pinned at the foot: Keep, Hide, Take down (outlined in the error colour), ⋯ with Remove and Ban for someone in the club,
 * and Skip. Answering moves straight to the next; after the last the page says All reviewed. From 840dp the open reports sit in a 400dp
 * side pane, the current one marked.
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
                if (state.current != null && state.canReview && !state.done) {
                    AppTextButton(onClick = { send(ClubReviewEvent.Skip) }, enabled = state.canAnswer) {
                        Text(ClubModerationTexts.skip.string())
                    }
                }
            },
            bottomBar = { if (state.current != null && state.canReview && !state.done) AnswerBar(state) },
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
    if (!state.canReview) {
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
        return
    }
    if (state.done) {
        item(key = "done") { Done(state) }
        return
    }
    val report = state.current ?: return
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
    item(key = "subject") { Box(Modifier.padding(top = 8.dp)) { Subject(detail.subject) } }
    if (detail.reasons.isNotEmpty()) {
        item(key = "reasons") {
            val spoken = ClubModerationTexts.reasonsSpoken(detail.reasons)?.string().orEmpty()
            AppCard(Modifier.padding(top = 12.dp)) {
                Column(Modifier.padding(16.dp).clearAndSetSemantics { contentDescription = spoken }) {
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
                    detail.citedRule?.let { rule ->
                        Text(
                            ClubModerationTexts.cited(rule).string(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }
    if (detail.notes.isNotEmpty()) {
        item(key = "notes") {
            Box(Modifier.padding(top = 12.dp)) {
                StripRow(ClubModerationTexts.notes(detail.notes.size).string(), onClick = { send(ClubReviewEvent.ShowNotes) })
            }
        }
    }
    if (detail.history.isNotEmpty()) item(key = "history") { History(state, detail) }
}

/** The earlier answers: the newest in brief, all of them once opened in place. */
@Composable
private fun History(state: ClubReviewState, detail: ReviewDetail) {
    val zone = LocalTimeZone.current
    val summary = ClubModerationTexts.historySummary(detail.history, zone)?.string() ?: return
    AppCard(Modifier.padding(top = 12.dp)) {
        Column {
            StripRow(summary, onClick = { state.eventSink(ClubReviewEvent.ToggleHistory) }, inCard = true)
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

/** A row that opens something: [text] and a chevron. */
@Composable
private fun StripRow(text: String, onClick: () -> Unit, inCard: Boolean = false) {
    val row: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().highlight().clickable(onClick = onClick).highlightInset(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            PlatformIcon(AppIcon.Chevron, null, size = 20.dp)
        }
    }
    if (inCard) row() else AppCard { row() }
}

/** The reported thing as it shows in the club. */
@Composable
private fun Subject(subject: ReviewSubject) {
    AppCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (subject) {
                is ReviewSubject.Thread -> {
                    subject.author?.let { PersonRow(it, onClick = null) }
                    Text(subject.title, style = MaterialTheme.typography.titleMedium)
                    subject.text?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                }
                is ReviewSubject.Comment -> {
                    subject.author?.let { PersonRow(it, onClick = null) }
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
}

/** The answer bar, on Surface Variant at the foot: Keep, Hide, Take down and ⋯ (Skip is in the top bar); nothing filled. */
@Composable
private fun AnswerBar(state: ClubReviewState) {
    val send = state.eventSink
    val enabled = state.canAnswer
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppSecondaryButton(onClick = { send(ClubReviewEvent.Answer(ReviewAnswer.KEEP)) }, enabled = enabled) {
            Text(ClubModerationTexts.answer(ReviewAnswer.KEEP).string())
        }
        if (state.offersLabels) {
            AppSecondaryButton(onClick = { send(ClubReviewEvent.Answer(ReviewAnswer.HIDE)) }, enabled = enabled) {
                Text(ClubModerationTexts.answer(ReviewAnswer.HIDE).string())
            }
            AppDestructiveButton(onClick = { send(ClubReviewEvent.Answer(ReviewAnswer.TAKE_DOWN)) }, enabled = enabled) {
                Text(ClubModerationTexts.answer(ReviewAnswer.TAKE_DOWN).string())
            }
        }
        if (state.offersMemberActions) {
            val items: ImmutableList<AppMenuItem> =
                persistentListOf(
                    AppMenuItem(ClubModerationTexts.answer(ReviewAnswer.REMOVE).string(), destructive = true) {
                        send(ClubReviewEvent.Answer(ReviewAnswer.REMOVE))
                    },
                    AppMenuItem(ClubModerationTexts.answer(ReviewAnswer.BAN).string(), destructive = true) {
                        send(ClubReviewEvent.Answer(ReviewAnswer.BAN))
                    },
                )
            Box {
                AppIconButton(AppIcon.More, ClubModerationTexts.more.string(), onClick = { menuOpen = true }, enabled = enabled)
                AppMenu(expanded = menuOpen, onDismiss = { menuOpen = false }, items = items)
            }
        }
    }
}

/** Take down asks which rule was broken; Remove and Ban ask to be sure. */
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
            destructive = true,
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

/** After the last report: All reviewed, and how many were answered and skipped. */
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
    }
}

/** The open reports beside the review in a wide window, the current one marked; any opens it. */
@Composable
private fun ReportsPane(state: ClubReviewState, reports: ImmutableList<OpenReport>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppSectionHeader(ClubModerationTexts.toReview(reports.size).string())
        reports.forEach { report ->
            AppCard(onClick = { state.eventSink(ClubReviewEvent.Select(report.subject)) }) {
                Column(
                    Modifier.fillMaxWidth().highlight(selected = state.isCurrent(report)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(ClubModerationTexts.kindLabel(report.kind).string(), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        ClubModerationTexts.reportCount(report.reportCount).string(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private const val NO_RULE = "none"
