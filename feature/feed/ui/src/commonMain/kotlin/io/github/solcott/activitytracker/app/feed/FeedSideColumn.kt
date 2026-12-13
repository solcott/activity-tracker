package io.github.solcott.activitytracker.app.feed

import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ContentShown
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.shell.ShellAddChoices
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.ClubAvatar
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.YourWeekCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import kotlinx.collections.immutable.toImmutableList

/**
 * The wide feed's side column (feed/feed-cards): Coming up, while the athlete has clubs, then Find athletes. On the web ([web]) Your week
 * and Your clubs head it (ui/web-shell), since the web's header has neither. Cards 12dp apart, as the feed's are.
 */
@Composable
internal fun FeedSideColumn(state: FeedState, web: Boolean, modifier: Modifier = Modifier) {
    val side = state.side
    Column(modifier.testTag(FeedSideTags.COLUMN), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (web) {
            state.week?.let { week ->
                val items =
                    ShellAddChoices.choices(state.canRecord)
                        .map { choice ->
                            AppMenuItem(choice.label.string(), addIcon(choice.kind.feedKind)) {
                                state.eventSink(FeedEvent.Add(choice.kind))
                            }
                        }
                        .toImmutableList()
                YourWeekCard(
                    week,
                    ShellAddChoices.label().string(),
                    items,
                    compact = true,
                    onClick = { state.eventSink(FeedEvent.OpenGoals) },
                )
            }
            if (side.showsClubs) YourClubs(side, state.eventSink)
        }
        if (side.showsComingUp) ComingUp(side, state.eventSink)
        FindAthletes(side, state.eventSink)
    }
}

/** A side card: its title inside it, as a card's own name sits (DESIGN.md "Section headings"), over [content]. */
@Composable
private fun SideCard(title: AppText, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    AppCard(modifier) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Text(
                title.string(),
                Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp).semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
            )
            content()
        }
    }
}

/** The next events across the athlete's clubs, each opening its page; none coming up, or the failure with Retry. */
@Composable
private fun ComingUp(side: FeedSide, eventSink: (FeedEvent) -> Unit) {
    val zone = LocalTimeZone.current
    SideCard(FeedSideTexts.comingUp()) {
        // A Fill row reaches out to the card's edges from the card's padding.
        Column(Modifier.padding(horizontal = 16.dp)) {
            side.events.forEach { upcoming ->
                AppListRow(
                    upcoming.event.name,
                    summary = FeedSideTexts.summary(upcoming, zone).string(),
                    onClick = { eventSink(side.openEvent(upcoming)) },
                    placement = HighlightPlacement.Fill,
                )
            }
        }
        if (side.noneComingUp) {
            Text(
                FeedSideTexts.noEvents().string(),
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (side.upcomingShown !is ContentShown.Content || side.upcoming.data.isEmpty()) {
            RefreshStatus(
                side.upcoming,
                UiError.Kind.LoadUpcomingEvents,
                onRetry = { eventSink(FeedEvent.RetrySide) },
                Modifier.padding(16.dp),
            )
        }
    }
}

/** A search field for athletes: Return opens Search with what was typed. */
@Composable
private fun FindAthletes(side: FeedSide, eventSink: (FeedEvent) -> Unit) {
    SideCard(FeedSideTexts.findAthletes()) {
        Column(Modifier.padding(horizontal = 16.dp).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(
                side.find,
                Modifier.fillMaxWidth().testTag(FeedSideTags.FIND),
                placeholder = FeedSideTexts.findHint().string(),
                leadingIcon = { PlatformIcon(AppIcon.Search, null) },
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = { eventSink(FeedEvent.Find) },
            )
            Text(
                FeedSideTexts.findLine().string(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The athlete's clubs, each its logo and name, opening its page (the web's column). */
@Composable
private fun YourClubs(side: FeedSide, eventSink: (FeedEvent) -> Unit) {
    SideCard(FeedSideTexts.yourClubs()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            side.clubs.data.forEach { club -> ClubLine(club) { eventSink(FeedEvent.OpenClub(club.did.value)) } }
        }
    }
}

@Composable
private fun ClubLine(club: ClubViewBasic, onClick: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    Row(
        Modifier.fillMaxWidth()
            .highlight(hovered = hovered, placement = HighlightPlacement.Fill)
            .hoverable(interactions)
            .clickable(onClick = onClick)
            .highlightInset(placement = HighlightPlacement.Fill),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ClubAvatar(club, 28.dp)
        Text(
            club.displayName,
            // The list row's title, as Coming up's rows have it, so the column reads as one list style.
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
