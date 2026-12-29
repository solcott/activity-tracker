package io.github.solcott.activitytracker.app.detail

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.SignInAgainNoticeUi
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.string

/**
 * The races the athlete's own activity finished (segments/race-boards, design 3B), under a "Race" heading: two rows per race, its first
 * naming the race and the time ("Corner Canyon Classic", "Finished in 1:58:30") and opening the race page, its second "Show me on this
 * race's results", the same choice as the race page's RSVP bar and the board's notice. While the session can't make the choice, the
 * sign-in-again note sits over the races and the switches don't take a tap. Nothing on anyone else's activity.
 */
@Composable
internal fun RaceCards(state: ActivityDetailPage, modifier: Modifier = Modifier) {
    val races = state.shownRaces
    val first = races.firstOrNull() ?: return
    AppGroup(modifier, title = first.heading.string(), top = PageRhythm.GroupGap, inset = 0.dp) {
        state.raceSignInNotice?.let { SignInAgainNoticeUi(it, onSignInAgain = { state.eventSink(ActivityDetailEvent.SignInAgain) }) }
        AppStripRows(races) { _, race ->
            AppListRow(
                race.name,
                summary = race.finished.string(),
                onClick = { state.eventSink(ActivityDetailEvent.OpenRace(race.event)) },
                placement = HighlightPlacement.Fill,
            ) {
                PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AppStripDivider()
            AppSwitchRow(
                race.showMe.string(),
                race.shown,
                { state.eventSink(ActivityDetailEvent.ShowOnResults(race.event, it)) },
                enabled = state.canSwitch(race),
                placement = HighlightPlacement.Fill,
            )
        }
        state.raceError?.let { ErrorText(it) }
    }
}
