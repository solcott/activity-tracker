package io.github.solcott.activitytracker.app.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.BlueskyGlimpseCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_clear_filters
import org.jetbrains.compose.resources.stringResource

/** The empty feed's message and, in an empty Following feed, who the athlete follows on Bluesky (graph/bluesky-suggestions). */
internal fun LazyListScope.emptyFeed(state: FeedState) {
    FeedTexts.empty(state)?.let { empty -> item { EmptyFeed(empty, state) } }
    if (FeedTexts.emptyOffersFind(state) && state.bluesky.shows)
        item(key = "bluesky") { BlueskyGlimpseCard(state.bluesky, Modifier.padding(top = 12.dp)) }
}

/** The empty feed's message, with Find athletes in Following and Clear filters while the filters left nothing. */
@Composable
private fun EmptyFeed(message: AppText, state: FeedState, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(message.string())
        if (FeedTexts.emptyOffersFind(state)) {
            AppTextButton(onClick = { state.eventSink(FeedEvent.OpenFind) }) { Text(FeedSideTexts.findAthletes().string()) }
        }
        if (FeedTexts.emptyOffersClear(state)) {
            AppTextButton(onClick = { state.eventSink(FeedEvent.ClearFilters) }) { Text(stringResource(Res.string.action_clear_filters)) }
        }
    }
}
