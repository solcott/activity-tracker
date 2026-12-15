package io.github.solcott.activitytracker.appview.db

import org.jetbrains.exposed.v1.core.Table

/**
 * Public `feed.route` records (climbing/route-records), from repos only, each under its crag. [status] and [duplicateOf] are derived, never
 * read from the record; [nameKey] is `RouteRecord.normalizedName`, which duplicates are checked by within one crag; [gradeIndex] is the
 * grade's place in its system's scale (`GradeScale.index`), null when the scale doesn't hold it. A route is served only while its crag is
 * an indexed crag served to the viewer.
 */
object Routes : Table("routes") {
    val uri = varchar("uri", 512)
    val cid = varchar("cid", 255)
    val authorDid = varchar("author_did", 255)
    val cragUri = varchar("crag_uri", 512)
    val cragCid = varchar("crag_cid", 255)
    val name = varchar("route_name", 1000)
    val nameKey = varchar("name_key", 1000)
    val style = varchar("route_style", 32)
    val grade = varchar("grade", 16).nullable()
    val gradeSystem = varchar("grade_system", 32).nullable()
    val gradeIndex = integer("grade_index").nullable()
    val lengthM = integer("length_m").nullable()
    val pitches = integer("pitches").nullable()
    /** A [io.github.solcott.activitytracker.lexicon.app.SegmentStatus] value. */
    val status = varchar("status", 16)
    /** The earlier route at the same crag this one duplicates, when [status] is duplicate. */
    val duplicateOf = varchar("duplicate_of", 512).nullable()
    /** The record as indexed: the shared `AtJson` model, re-encoded with only the fields it knows. */
    val record = text("record")
    /** When the route was first indexed, never changed by an edit: which of two routes came first, and when a proposed one archives. */
    val firstIndexedAt = long("first_indexed_at")
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri)
}

/** A creator's new routes, for the daily limit; a delete doesn't touch it. */
object RouteCreations : Table("route_creations") {
    val authorDid = varchar("author_did", 255)
    val routeUri = varchar("route_uri", 512)
    val createdAt = long("created_at")
}

/**
 * An activity's ticks (climbing/route-ticks) by the record listing them ([listedIn]: its activity record, [SOURCE_RECORD], or a details
 * record, [SOURCE_DETAILS]) at [origin], each at [tickIndex] in the order climbed, served at [visibility], that record's tier: the
 * narrowest of the activity's and its Ticks category's. Only read together with the activity's row, so its tier, take-down, recording and
 * combined-member rules and its sport (an outdoor climb) apply too. [routeUri] is the route as the tick names it; a tick of a duplicate
 * counts for its original when read.
 */
object RouteTicks : Table("route_ticks"), ListedTierRow {
    override val activityUri = varchar("activity_uri", 512)
    override val origin = varchar("origin", 512)
    override val listedIn = varchar("listed_in", 16)
    val tickIndex = integer("tick_index")
    override val authorDid = varchar("author_did", 255)
    val routeUri = varchar("route_uri", 512)
    val routeCid = varchar("route_cid", 255)
    val result = varchar("tick_result", 32)
    val isSend = bool("is_send")
    val feltGrade = varchar("felt_grade", 16).nullable()
    val note = text("note").nullable()
    override val visibility = varchar("visibility", 16)
    override val primaryKey = PrimaryKey(activityUri, origin, listedIn, tickIndex)

    const val SOURCE_RECORD = ListedTierRow.RECORD
    const val SOURCE_DETAILS = ListedTierRow.DETAILS
}
