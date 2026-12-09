package io.github.solcott.activitytracker.app.moderation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.ui.ActivityCard
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.VisibilityBadge
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppExplanation
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.moderation_open
import io.github.solcott.activitytracker.composeApp.resources.moderation_title
import io.github.solcott.activitytracker.composeApp.resources.moderation_uri
import io.github.solcott.activitytracker.composeApp.resources.moderation_uri_placeholder
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.stringResource

/**
 * The Moderation page (moderation/private-subjects): the subject field with its one line of help (More for the rest) and Open, then the
 * subject as a card (its author, a badge naming who may see it, the activity's map and figures or the comment's text) with a notice under
 * it saying who may see it and, for a subject that isn't public, that this look was recorded; or the not under review notice.
 */
@CircuitInject(ModerationScreen::class, SessionScope::class)
@Composable
fun ModerationUi(state: ModerationState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.moderation_title),
                onBack = { state.eventSink(ModerationEvent.Back) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppTextField(
                state = state.uri,
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(Res.string.moderation_uri),
                placeholder = stringResource(Res.string.moderation_uri_placeholder),
                lineLimits = TextFieldLineLimits.SingleLine,
                onKeyboardAction = { state.eventSink(ModerationEvent.Open) },
            )
            AppExplanation(ModerationSubjectTexts.help.string(), more = ModerationSubjectTexts.helpMore.string())
            AppButton(onClick = { state.eventSink(ModerationEvent.Open) }, enabled = ModerationSubjectTexts.canOpen(state)) {
                Text(stringResource(Res.string.moderation_open))
            }
            if (state.loading) AppProgressIndicator()
            state.error?.let { ErrorText(it) }
            state.subject?.let { Subject(it) }
        }
    }
}

@Composable
private fun Subject(subject: ModerationSubject, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (subject) {
            ModerationSubject.NotUnderReview -> Unit

            is ModerationSubject.Activity -> {
                VisibilityBadge(subject.visibility, includePublic = true)
                ActivityCard(subject.activity, onClick = {}, onAuthorClick = null, onLike = null, onOpenMedia = {}, showActions = false)
            }

            is ModerationSubject.Comment -> {
                AppCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                ModerationSubjectTexts.commentAuthor(subject.comment).string(),
                                Modifier.weight(1f, fill = false),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            VisibilityBadge(subject.visibility, includePublic = true)
                        }
                        Text(subject.comment.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        AppNotice(
            title = ModerationSubjectTexts.noticeTitle(subject).string(),
            line = ModerationSubjectTexts.noticeLine(subject).string(),
        )
    }
}
