package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import kotlin.time.Instant

/** The AppView's views of activities as the viewer left them this session, which the feed serves and the activity domain reads. */
interface ActivityViews {
    /** [uri] as the viewer left it, its comment count included. */
    suspend fun activity(uri: AtUri): ActivityView

    /** [uri]'s streams, or null when it has none or the viewer may not see them. */
    suspend fun streams(uri: AtUri): GetActivityStreams.Output?

    /** The signed-in athlete's own activities that started in [since, until), oldest first, without those deleted this session. */
    suspend fun ownViewsStartedBetween(since: Instant, until: Instant): List<ActivityView>
}
