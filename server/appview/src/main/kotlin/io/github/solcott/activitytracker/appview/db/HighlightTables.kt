package io.github.solcott.activitytracker.appview.db

import org.jetbrains.exposed.v1.core.Table

/**
 * What an athlete accomplished on each activity (feed/activity-highlights), derived by `index/Highlights.kt` and read by
 * `api/HighlightViews.kt`, which serves each row only where its viewer may see the row it is on.
 */
object ActivityHighlights : Table("activity_highlights") {
    val activityUri = varchar("activity_uri", 512)
    /** A `HighlightKind`. */
    val kind = varchar("kind", 32)
    /** The distance in meters, the route's, the segment's or the site's URI. */
    val subject = varchar("subject", 512)
    val authorDid = varchar("author_did", 255)
    /** A distance PR's time. */
    val seconds = integer("seconds").nullable()
    /** A hardest send's place among its activity's ticks. */
    val tickIndex = integer("tick_index").nullable()
    override val primaryKey = PrimaryKey(activityUri, kind, subject)
}

/** The athletes whose highlights were derived once from all their activities, so the one-time fill skips them. */
object ActivityHighlightsBuilt : Table("activity_highlights_built") {
    val did = varchar("did", 255)
    override val primaryKey = PrimaryKey(did)
}
