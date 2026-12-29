package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.people.BlueskyGlimpse
import io.github.solcott.activitytracker.app.people.BlueskyGlimpseEvent
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.bluesky_suggestions_dismiss
import io.github.solcott.activitytracker.composeApp.resources.bluesky_suggestions_see_all
import io.github.solcott.activitytracker.composeApp.resources.bluesky_suggestions_title
import org.jetbrains.compose.resources.stringResource

/**
 * A few people the athlete follows on Bluesky who use the app (graph/bluesky-suggestions), as the empty feed and Search show them: a
 * [PeopleCard] headed "People you follow on Bluesky" with See all beside the heading, each row following from its button, and Dismiss under
 * the card. Draws nothing while [glimpse] holds no one.
 */
@Composable
fun BlueskyGlimpseCard(glimpse: BlueskyGlimpse, modifier: Modifier = Modifier) {
    if (!glimpse.shows) return
    Column(modifier.fillMaxWidth()) {
        PeopleCard(
            stringResource(Res.string.bluesky_suggestions_title),
            glimpse.accounts,
            trailing = {
                AppGroupAction(
                    stringResource(Res.string.bluesky_suggestions_see_all),
                    onClick = { glimpse.eventSink(BlueskyGlimpseEvent.SeeAll) },
                )
            },
        ) { account ->
            PersonRow(account, onClick = { glimpse.eventSink(BlueskyGlimpseEvent.Open(account.did)) }) {
                PersonFollowButton(account, glimpse.follows)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.End) {
            AppTextButton(onClick = { glimpse.eventSink(BlueskyGlimpseEvent.Dismiss) }) {
                Text(stringResource(Res.string.bluesky_suggestions_dismiss))
            }
        }
    }
}
