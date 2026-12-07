package io.github.solcott.activitytracker.app.interactions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.detail_no_likes
import io.github.solcott.activitytracker.lexicon.Did
import org.jetbrains.compose.resources.stringResource

/**
 * Who liked or reposted an activity or a post, under its toggle: a spinner, why it failed with Retry, the empty state, or a [PersonRow] per
 * athlete opening their profile.
 */
@Composable
fun LikersList(list: LikesList, onOpenProfile: (Did) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        ContentStateLayout(list.content, list.errorKind, onRetry = { list.eventSink(LikesListEvent.Retry) }) { athletes ->
            Column(Modifier.fillMaxWidth()) {
                if (athletes.isEmpty()) {
                    Text(stringResource(Res.string.detail_no_likes), style = MaterialTheme.typography.bodyMedium)
                } else {
                    athletes.forEach { athlete ->
                        PersonRow(athlete, onClick = { onOpenProfile(athlete.did) }, placement = HighlightPlacement.Bleed)
                    }
                }
            }
        }
    }
}
