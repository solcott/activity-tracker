package io.github.solcott.activitytracker.app.inbox

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.mentions.mentionString
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.ModerationNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppUnreadDot
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.lexicon.app.NotificationItem

/**
 * A comment, reply or mention that reached the athlete (graph/inbox-updates; DESIGN.md, Inbox): who wrote it and why it's here, a dot
 * before that while it's new, up to two lines of its words, then where it was written and when. The whole row opens the comment there.
 */
@Composable
internal fun InboxCommentRow(state: InboxState, item: NotificationItem) {
    val now = LocalClock.current.now()
    val zone = LocalTimeZone.current
    val author = item.comment.author
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val spoken = InboxTexts.spoken(item, state.viewer, now, zone).string()
    val open = { state.eventSink(InboxEvent.OpenComment(item)) }
    val opens = InboxTexts.opens(item)
    Row(
        Modifier.fillMaxWidth()
            .then(
                if (opens) Modifier.highlight(placement = HighlightPlacement.Fill).clickable(role = Role.Button, onClick = open)
                else Modifier,
            )
            .highlightInset(placement = HighlightPlacement.Fill)
            .clearAndSetSemantics {
                contentDescription = spoken
                if (opens) role = Role.Button
            },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Avatar(
            author.avatar,
            InboxTexts.writer(item).string(),
            size = 40.dp,
            blur = ModerationDecision.mediaOf(null, author.labels),
            onReveal = open,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                val style = MaterialTheme.typography.bodyLarge
                if (item.isNew == true) {
                    // As tall as one line, so the dot stays by the first when a long name or large text wraps.
                    Box(Modifier.height(with(LocalDensity.current) { style.lineHeight.toDp() }), contentAlignment = Alignment.Center) {
                        AppUnreadDot()
                    }
                }
                Text(whyString(item), style = style)
            }
            ModerationNotice(ModerationDecision.of(item.comment.labels, author.labels, isOwn = false), isOwn = false)
            if (item.comment.text.isNotBlank()) {
                Text(
                    mentionString(InboxTexts.words(item)),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(InboxTexts.line(item, state.viewer, now, zone).string(), style = MaterialTheme.typography.bodySmall, color = muted)
        }
    }
}

/** Why [item] is listed ("Carol mentioned you"), its writer's name set apart wherever the language puts it. */
@Composable
private fun whyString(item: NotificationItem): AnnotatedString {
    val why = InboxTexts.why(item).string()
    val writer = InboxTexts.writer(item).string()
    val start = why.indexOf(writer)
    return buildAnnotatedString {
        append(why)
        if (start >= 0) addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), start, start + writer.length)
    }
}
