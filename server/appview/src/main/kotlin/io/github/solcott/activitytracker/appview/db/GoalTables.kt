package io.github.solcott.activitytracker.appview.db

import org.jetbrains.exposed.v1.core.Table

/**
 * `goal.goal` records (goals/goal-records), from repos and tier spaces, placed by origin like [GearItems]: one row per goal at its
 * canonical URI, the narrower copy mid-move, the other in [RecordShadows]. Served with progress counted live for the viewer
 * (`api/GoalViews.kt`); nothing derived from activities is stored.
 */
object Goals : Table("goals"), TierRow, PlacedRow {
    val uri = varchar("uri", 512)
    /** As [Activities.origin]. */
    override val origin = varchar("origin", 512)
    val cid = varchar("cid", 255)
    override val authorDid = varchar("author_did", 255)
    override val visibility = varchar("visibility", 16)
    val kind = varchar("goal_kind", 32)
    /** The first date it counts (`YYYY-MM-DD`), so a viewer's goals read only the activities since. */
    val firstDay = varchar("first_day", 10)
    val endedAt = long("ended_at").nullable()
    val createdAt = long("created_at")
    /** For a club-kind goal, the `club.goal` it follows (goals/club-goals): served only as a count of who joined (`privacy-model.md`). */
    val clubGoalUri = varchar("club_goal_uri", 512).nullable()
    /** The raw record JSON: what views serve, and what the row becomes as a [RecordShadows] copy mid-move. */
    val record = text("record")
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri)

    override val servedRecord
        get() = uri

    override val servedCid
        get() = cid
}

/**
 * The athlete's private notes on their goals' pauses (`goal.pauseNote`, goals/goal-pauses), indexed from their `self` space only, keyed by
 * the goal's rkey, and served only to them.
 */
object GoalPauseNotes : Table("goal_pause_notes") {
    val uri = varchar("uri", 512)
    val origin = varchar("origin", 512)
    val authorDid = varchar("author_did", 255)
    /** The goal it belongs to: its canonical URI. */
    val goalUri = varchar("goal_uri", 512)
    val note = varchar("note", 1000)
    /** The first date of the pause it belongs to. */
    val fromDay = varchar("from_day", 10)
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri)
}

/**
 * The activity that met each period of a goal with sayWhenMet (goals/goal-met-marks), derived from the athlete's own progress and replaced
 * whole for an athlete whenever what decides it changes. Served with the activity as [kind], [measure] and [every] only.
 */
object GoalMetMarks : Table("goal_met_marks") {
    /** The goal's canonical URI: never served. */
    val goalUri = varchar("goal_uri", 512)
    /** The met period's first date (`YYYY-MM-DD`); an event's date. */
    val periodStart = varchar("period_start", 10)
    val authorDid = varchar("author_did", 255)
    /** The activity it shows on: a combined activity's own URI, never a member's. */
    val activityUri = varchar("activity_uri", 512)
    val kind = varchar("goal_kind", 32)
    val measure = varchar("goal_measure", 32).nullable()
    val every = varchar("goal_every", 16).nullable()
    /** A mark goal's subject: `segmentTime` or `distanceTime` (goals/goal-marks). */
    val subject = varchar("goal_subject", 32).nullable()
    override val primaryKey = PrimaryKey(goalUri, periodStart)
}

/**
 * An activity's best times over the standard distances (goals/goal-marks), from the record that lists them ([listedIn]: its activity
 * record, [SOURCE_RECORD], or a details record, [SOURCE_DETAILS]) at [origin], served at [visibility], that record's tier, so a Pace/Speed
 * narrower than the activity keeps them at the narrower tier only. Counted only through mark progress, never served as rows.
 */
object ActivityBestEfforts : Table("activity_best_efforts"), ListedTierRow {
    override val activityUri = varchar("activity_uri", 512)
    override val origin = varchar("origin", 512)
    override val listedIn = varchar("listed_in", 16)
    val distance = integer("distance_m")
    val seconds = integer("seconds")
    override val authorDid = varchar("author_did", 255)
    override val visibility = varchar("visibility", 16)
    override val primaryKey = PrimaryKey(activityUri, origin, listedIn, distance)

    const val SOURCE_RECORD = ListedTierRow.RECORD
    const val SOURCE_DETAILS = ListedTierRow.DETAILS
}

/**
 * An athlete's FTP entries (goals/goal-marks): from their public profile's training at origin `repo`, and from each tier space's
 * `actor.privateDetails` at that space, its FTP entries alone. Served only through an FTP mark's progress, to viewers [visibility] admits.
 */
object AthleteFtp : Table("athlete_ftp") {
    val authorDid = varchar("author_did", 255)
    val origin = varchar("origin", 512)
    val position = integer("sort_index")
    val watts = integer("watts")
    /** Epoch milliseconds. */
    val setAt = long("set_at")
    val visibility = varchar("visibility", 16)
    override val primaryKey = PrimaryKey(authorDid, origin, position)
}

/**
 * A club's goals (goals/club-goals), from the club's own copy of its club space, keyed by their repo-style URI. Progress is summed live
 * from [AthleteDayTotals] over [startDay]..[endDay] for each viewer, never stored. [targetAtEnd] is the target the record had once its span
 * passed, frozen there (`index/ClubGoalIndex.kt`). Who is served what of it: `privacy-model.md`'s Goals.
 */
object ClubGoals : Table("club_goals") {
    val uri = varchar("uri", 512)
    val clubDid = varchar("club_did", 255)
    val rkey = varchar("rkey", 64)
    val cid = varchar("cid", 255)
    val name = varchar("goal_name", 1000)
    val measure = varchar("measure", 32)
    /** A club stat sport; null for every one of the club's sports. */
    val sport = varchar("sport", 16).nullable()
    val target = long("target")
    val targetAtEnd = long("target_at_end").nullable()
    /** Local epoch days, as [AthleteDayTotals.day]. */
    val startDay = long("start_day")
    val endDay = long("end_day")
    val endedAt = long("ended_at").nullable()
    val createdAt = long("created_at")
    /** The raw record JSON, which views serve. */
    val record = text("record")
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri)
}
