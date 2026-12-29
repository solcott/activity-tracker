package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.club.ClubEventTexts
import io.github.solcott.activitytracker.app.club.EventDateText
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.isLargeText
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.cancelled
import kotlinx.collections.immutable.toImmutableList

/**
 * An event's date (clubs/club-events, DESIGN.md "Event date block"): weekday over the day number over the month, the number largest, on a
 * 56dp tonal tile; muted for a past event. It reads to a screen reader as one phrase ("Saturday, December 6"). iOS draws the same as
 * `EventDateBlock`.
 */
@Composable
fun EventDateBlock(date: EventDateText, modifier: Modifier = Modifier, muted: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val ink = if (muted) colors.onSurfaceVariant else colors.onSecondaryContainer
    val phrase = date.phrase.string()
    Column(
        modifier
            .sizeIn(minWidth = DATE_BLOCK, minHeight = DATE_BLOCK)
            .background(if (muted) colors.surfaceContainerHighest else colors.secondaryContainer, RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .clearAndSetSemantics { contentDescription = phrase },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(date.weekday.string().uppercase(), style = MaterialTheme.typography.labelSmall, color = ink, maxLines = 1)
        Text(date.day.string(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ink, maxLines = 1)
        Text(date.month.string().uppercase(), style = MaterialTheme.typography.labelSmall, color = ink, maxLines = 1)
    }
}

/**
 * A club event in a list (the Events tab, Clubs home's Coming up; DESIGN.md "Event row"): its [EventDateBlock], the name (two lines at
 * most, dimmed when cancelled) with its badges, its time on its own clock and, muted, on the viewer's when their zone differs, the meeting
 * place (or, given [club], the club in its place), and for a series its repeat line with [onMoreDates] as "7 more dates"; trailing, the
 * Going count and the viewer's own answer. The card opens the event on [onClick] and holds no other action but the dates link. At large
 * text the date block stacks above the title instead of shrinking. It is a row on the page, which its list splits from the next by a
 * hairline (`AppGroupRow`). iOS draws the same as `ClubEventCard`.
 */
@Composable
@Suppress("LongParameterList") // The event, its opens and where it's listed.
fun ClubEventCard(
    event: ClubEventView,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    past: Boolean = false,
    club: ClubViewBasic? = null,
    onMoreDates: (() -> Unit)? = null,
) {
    ClubEventCardBody(
        event,
        modifier
            .fillMaxWidth()
            .highlight(placement = HighlightPlacement.Fill)
            .clickable(role = Role.Button, onClick = onClick)
            .highlightInset(placement = HighlightPlacement.Fill),
        past = past,
        club = club,
        onMoreDates = onMoreDates,
    )
}

/**
 * What a [ClubEventCard] holds: the date block, the name, time, place or club, series line, and the Going count with the viewer's answer.
 */
@Composable
@Suppress("LongMethod") // One card's parts, in reading order.
private fun ClubEventCardBody(
    event: ClubEventView,
    modifier: Modifier = Modifier,
    past: Boolean = false,
    club: ClubViewBasic? = null,
    onMoreDates: (() -> Unit)? = null,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val stacked = isLargeText()
    run {
        val block = @Composable { EventDateBlock(ClubEventTexts.dateBlock(event), muted = past || event.cancelled) }
        val body =
            @Composable { bodyModifier: Modifier ->
                Column(bodyModifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        event.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (event.cancelled) muted else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    EventMarks(event)
                    Text(ClubEventTexts.timeSpan(event).string(), style = MaterialTheme.typography.bodyMedium)
                    ClubEventTexts.ownTime(event, LocalTimeZone.current)?.let {
                        Text(it.string(), style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                    EventWhere(event, club, muted)
                    ClubEventTexts.seriesEvery(event)?.let { every ->
                        SeriesLine(every, ClubEventTexts.moreDates(event)?.string(), onMoreDates, muted)
                    }
                }
            }
        val trailing =
            @Composable {
                val going: @Composable () -> Unit = {
                    if (!event.cancelled) {
                        AppStat(
                            ClubEventTexts.goingCount(event).string(),
                            ClubEventTexts.going.string(),
                            horizontalAlignment = if (stacked) Alignment.Start else Alignment.End,
                        )
                    }
                    ClubEventTexts.answerBadge(event, past)?.let { MarkBadge(it.string()) }
                }
                // At the largest text the count and the answer sit start-aligned in one row under the rest; else stacked at the end.
                if (stacked) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { going() }
                } else {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) { going() }
                }
            }
        if (stacked) {
            Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                block()
                body(Modifier)
                trailing()
            }
        } else {
            Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                block()
                body(Modifier.weight(1f))
                // End-aligned whatever its width, so a card with an answer badge keeps its count at the same edge as one without.
                Column(Modifier.widthIn(min = 48.dp), horizontalAlignment = Alignment.End) { trailing() }
            }
        }
    }
}

/**
 * An event's marks under its name: a race's Race mark, then its status badges (Live while a race is open by the device's clock, then
 * Cancelled, Time changed and Full), in one row that wraps (clubs/race-events).
 */
@Composable
private fun EventMarks(event: ClubEventView) {
    val race = ClubEventTexts.raceMark(event)
    val marks = (listOfNotNull(ClubEventTexts.liveMark(event, LocalClock.current.now())) + ClubEventTexts.badges(event)).toImmutableList()
    if (race == null && marks.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        race?.let { MarkBadge(it.string()) }
        marks.forEach { StatusBadge(it) }
    }
}

/**
 * A series' "Every Tuesday · 7 more dates" as one text, the link an inline link whose words never part, so it wraps under the repeat whole
 * and lines up with it rather than sitting in a button's padding.
 */
@Composable
private fun SeriesLine(every: AppText, more: String?, onMoreDates: (() -> Unit)?, muted: Color) {
    val shown = more?.takeIf { onMoreDates != null }
    val repeats = every.string()
    val link = MaterialTheme.colorScheme.primary
    val line = buildAnnotatedString {
        append(repeats)
        if (shown != null && onMoreDates != null) {
            append(" · ")
            withLink(
                LinkAnnotation.Clickable(
                    "more",
                    TextLinkStyles(SpanStyle(color = link, fontWeight = FontWeight.SemiBold)),
                ) {
                    onMoreDates()
                },
            ) {
                append(shown.replace(' ', '\u00A0'))
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Top) {
        PlatformIcon(AppIcon.Series, null, size = 14.dp, tint = muted, modifier = Modifier.padding(top = 2.dp))
        Text(line, style = MaterialTheme.typography.bodySmall, color = muted)
    }
}

/**
 * A series date in its dates sheet: a small date block, the time, the Going count and the viewer's answer; Cancelled stays with its badge.
 * The row opens that date's event.
 */
@Composable
fun ClubEventDateRow(
    event: ClubEventView,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    placement: HighlightPlacement = HighlightPlacement.Fill,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    AppItemRow(
        title = { Text(ClubEventTexts.timeSpan(event).string(), style = MaterialTheme.typography.bodyLarge) },
        modifier = modifier,
        onClick = onClick,
        placement = placement,
        leading = { EventDateBlock(ClubEventTexts.dateBlock(event), Modifier.size(DATE_BLOCK), muted = event.cancelled) },
        trailing = {
            ClubEventTexts.answerBadge(event)?.let { MarkBadge(it.string()) }
            if (!event.cancelled) {
                AppStat(ClubEventTexts.goingCount(event).string(), ClubEventTexts.going.string(), horizontalAlignment = Alignment.End)
            }
        },
    ) {
        StatusBadges(ClubEventTexts.badges(event).toImmutableList())
        ClubEventTexts.ownTime(event, LocalTimeZone.current)?.let {
            Text(it.string(), style = MaterialTheme.typography.bodySmall, color = muted)
        }
    }
}

private val DATE_BLOCK = 56.dp

/** Where [event] is: the meeting place with its pin, or on Coming up the [club] with its avatar in its place. */
@Composable
private fun EventWhere(event: ClubEventView, club: ClubViewBasic?, muted: Color) {
    if (club != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            ClubAvatar(club, 20.dp)
            Text(
                club.displayName,
                style = MaterialTheme.typography.bodySmall,
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        event.meetingPoint?.name?.let {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                PlatformIcon(AppIcon.Place, null, size = 14.dp, tint = muted)
                Text(it, style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
