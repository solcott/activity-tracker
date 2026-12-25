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
import androidx.compose.ui.layout.Layout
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
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.mentions.MentionedText
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.ClubAvatar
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
 * before that while it's new, up to two lines of its words, then where it was written and when. The whole row opens it there.
 */
@Composable
internal fun InboxCommentRow(state: InboxState, item: NotificationItem) {
    val now = LocalClock.current.now()
    val zone = LocalTimeZone.current
    val author = InboxTexts.author(item)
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
        val name = InboxTexts.writer(item).string()
        if (InboxTexts.isClubs(item)) {
            ClubAvatar(author.did.value, name, author.avatar, size = 40.dp)
        } else {
            Avatar(author.avatar, name, size = 40.dp, blur = ModerationDecision.mediaOf(null, author.labels), onReveal = open)
        }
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
            ModerationNotice(InboxTexts.moderation(item), isOwn = false)
            val words = InboxTexts.words(item, state.viewer)
            if (words.text.isNotBlank()) {
                MentionedText(words, maxLines = 2)
            }
            val inThread = InboxTexts.threadLine(item, state.viewer, now, zone)
            if (inThread != null) ThreadLine(inThread)
            else Text(InboxTexts.line(item, state.viewer, now, zone).string(), style = MaterialTheme.typography.bodySmall, color = muted)
        }
    }
}

/**
 * A discussion's [line]: the thread, then the club and the time, which are never cut. Too long for the row, the thread ends in an ellipsis;
 * where that would leave it less than [LEAST_THREAD] of its letters, as in large text, the club and the time go under it.
 */
@Composable
private fun ThreadLine(line: InboxThreadLine, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.bodySmall
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Layout(
        content = {
            Text(line.thread.string(), style = style, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(" · ", style = style, color = muted)
            Text(line.clubAndTime.string(), style = style, color = muted)
        },
        modifier = modifier,
    ) { (thread, dot, rest), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val whole = thread.maxIntrinsicWidth(constraints.maxHeight)
        val after = dot.maxIntrinsicWidth(constraints.maxHeight) + rest.maxIntrinsicWidth(constraints.maxHeight)
        val beside = constraints.maxWidth - after
        val least = minOf(whole, (style.fontSize * LEAST_THREAD).roundToPx())
        if (beside >= least) {
            val placed = listOf(thread.measure(loose.copy(maxWidth = beside)), dot.measure(loose), rest.measure(loose))
            layout(constraints.constrainWidth(placed.sumOf { it.width }), placed.maxOf { it.height }) {
                var x = 0
                placed.forEach {
                    it.placeRelative(x, 0)
                    x += it.width
                }
            }
        } else {
            val placed = listOf(thread.measure(loose), rest.measure(loose))
            layout(constraints.constrainWidth(placed.maxOf { it.width }), placed.sumOf { it.height }) {
                placed[0].placeRelative(0, 0)
                placed[1].placeRelative(0, placed[0].height)
            }
        }
    }
}

/** The least a cut thread keeps on its line, in ems: "In Saturday…". */
private const val LEAST_THREAD = 6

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
