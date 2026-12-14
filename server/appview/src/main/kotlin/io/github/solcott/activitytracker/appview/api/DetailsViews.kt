package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityDetails
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.DetailsView
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.takesTicks
import io.github.solcott.activitytracker.lexicon.app.widestFirst
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

// Serving `feed.activityDetails` records in `activityView.details`, which `Views.hydrate` asks for a page at a time.

/**
 * The details records of [activities] (each one [viewer] may see) from the tiers [viewer] is admitted to, widest first, in one query. A
 * details record in a tier the viewer isn't admitted to is never read.
 */
internal fun JdbcTransaction.detailsOf(activities: List<String>, viewer: Did?): Map<String, List<DetailsView>> =
    ActivityDetails.join(Activities, JoinType.LEFT, ActivityDetails.activityUri, Activities.uri)
        .select(ActivityDetails.activityUri, ActivityDetails.visibility, ActivityDetails.record, Activities.sport, Activities.subSport)
        .where { (ActivityDetails.activityUri inList activities) and ActivityDetails.rowsVisibleTo(viewer) }
        .mapNotNull { row ->
            val record = runCatching {
                AtJson.decodeFromString(ActivityDetailsRecord.serializer(), row[ActivityDetails.record])
            }
                .getOrNull()
            // Ticks are kept whatever the activity (it may be indexed later), served only on one that takes them (climbing/route-ticks).
            val takesTicks = ActivityRecord.takesTicks(row.getOrNull(Activities.sport), row.getOrNull(Activities.subSport))
            record
                ?.let { if (takesTicks || it.ticks == null) it else it.copy(ticks = null) }
                ?.let { row[ActivityDetails.activityUri] to DetailsView(row[ActivityDetails.visibility], record = it) }
        }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, views) -> Visibility.widestFirst(views) { it.visibility } }
