package io.github.solcott.activitytracker.appview.loadtest

import java.sql.Connection

/**
 * The viewers and subjects the harness reads with, picked from the seeded data so each viewer kind is what its name says: an average
 * athlete (about the median number of follows), a heavy follower (2,000 follows), a sparse follower (200 athletes who post little), the
 * athlete following the most importers (feed/import-cards), and a stranger, a follower and a mutual of the most followed athlete, none of
 * them in a block, a mute or a label.
 */
data class Subjects(
    val popular: String,
    val popularFollowers: Int,
    val average: String,
    val averageFollows: Int,
    val heavy: String,
    val heavyFollows: Int,
    val sparse: String,
    val sparseFollows: Int,
    /** The ordinary athlete who follows the most athletes with imported history, and how many of those they follow. */
    val importerFollower: String,
    val importersFollowed: Int,
    val stranger: String,
    val follower: String,
    val mutual: String,
    /** Someone [average] follows, with activities. */
    val followedByAverage: String,
    /** [popular]'s most-liked public activity that has details and gear. */
    val publicActivity: String,
    /** [popular]'s most-liked Followers activity. */
    val followersActivity: String,
    /** The activity with the most top-level comments. */
    val commentedActivity: String,
    val commentCount: Int,
    val likedActivity: String,
    val likeCount: Int,
    val hotSegment: String,
    val hotSegmentEfforts: Int,
    /** An activity with many efforts, and its author. */
    val effortActivity: String,
    val effortAuthor: String,
    val club: String,
    val clubMember: String,
    /** The newest thread of [club], which has comments. */
    val clubThread: String,
    val medianFollows: Int,
) {
    companion object {
        fun pick(connection: Connection, popular: String = Seeder.didOf(1), heavy: String, sparse: String): Subjects {
            val picker = Picker(connection)
            val people = picker.people(popular)
            val importers = picker.importerFollower()
            val content = picker.content(popular)
            return Subjects(
                popular = popular,
                popularFollowers = picker.count(popular, "subject_did"),
                average = people.average,
                averageFollows = people.averageFollows,
                heavy = heavy,
                heavyFollows = picker.count(heavy, "author_did"),
                sparse = sparse,
                sparseFollows = picker.count(sparse, "author_did"),
                importerFollower = importers[0],
                importersFollowed = importers[1].toInt(),
                stranger = people.stranger,
                follower = people.follower,
                mutual = people.mutual,
                followedByAverage = people.followedByAverage,
                publicActivity = content.publicActivity,
                followersActivity = content.followersActivity,
                commentedActivity = content.commented[0],
                commentCount = content.commented[1].toInt(),
                likedActivity = content.liked[0],
                likeCount = content.liked[1].toInt(),
                hotSegment = content.hot[0],
                hotSegmentEfforts = content.hot[1].toInt(),
                effortActivity = content.efforts[0],
                effortAuthor = content.efforts[1],
                club = Seeder.FIRST_CLUB,
                clubMember = picker.clubMember(Seeder.FIRST_CLUB),
                clubThread = picker.clubThread(Seeder.FIRST_CLUB),
                medianFollows = people.medianFollows,
            )
        }
    }
}

@Suppress("LongParameterList") // One field per viewer kind.
private class People(
    val medianFollows: Int,
    val average: String,
    val averageFollows: Int,
    val stranger: String,
    val follower: String,
    val mutual: String,
    val followedByAverage: String,
)

private class Content(
    val publicActivity: String,
    val followersActivity: String,
    val commented: List<String>,
    val liked: List<String>,
    val hot: List<String>,
    val efforts: List<String>,
)

/** The queries [Subjects.pick] runs, each taking the first row. */
private class Picker(private val connection: Connection) {
    /** Ordinary athletes: not among the popular or the heavy followers, and in no block, mute or label. */
    private val ordinary = "a.did > '${Seeder.didOf(TOP)}' AND a.did < '${Seeder.didOf(LAST_ORDINARY)}' AND $CLEAN"

    fun people(popular: String): People {
        val p = quote(popular)
        val median =
            one("SELECT percentile_disc(0.5) WITHIN GROUP (ORDER BY n) FROM (SELECT count(*) n FROM follows GROUP BY author_did) x")[0]
        val average =
            one(
                "SELECT a.did, count(*) FROM actors a JOIN follows f ON f.author_did = a.did WHERE $ordinary " +
                    "GROUP BY a.did ORDER BY abs(count(*) - $median), a.did LIMIT 1",
            )
        val followed =
            one(
                "SELECT f.subject_did FROM follows f JOIN activities x ON x.author_did = f.subject_did " +
                    "WHERE f.author_did = ${quote(average[0])} GROUP BY f.subject_did ORDER BY count(*) DESC LIMIT 1",
            )
        fun athlete(followsPopular: Boolean, followedBack: Boolean): String {
            val a = if (followsPopular) follows("a.did", p) else "NOT ${follows("a.did", p)}"
            val b = if (followedBack) follows(p, "a.did") else "NOT ${follows(p, "a.did")}"
            return one("SELECT a.did FROM actors a WHERE $ordinary AND $a AND $b LIMIT 1")[0]
        }
        return People(
            medianFollows = median.toInt(),
            average = average[0],
            averageFollows = average[1].toInt(),
            stranger = athlete(followsPopular = false, followedBack = false),
            follower = athlete(followsPopular = true, followedBack = false),
            mutual = athlete(followsPopular = true, followedBack = true),
            followedByAverage = followed[0],
        )
    }

    fun content(popular: String): Content {
        val p = quote(popular)
        val likeCount = "(SELECT count(*) FROM likes l WHERE l.subject_uri = x.uri)"
        return Content(
            publicActivity =
                one(
                    "SELECT x.uri FROM activities x WHERE x.author_did = $p AND x.visibility = 'public' AND " +
                        "EXISTS (SELECT 1 FROM activity_details d WHERE d.activity_uri = x.uri) AND " +
                        "EXISTS (SELECT 1 FROM activity_gear g WHERE g.activity_uri = x.uri) ORDER BY $likeCount DESC LIMIT 1",
                )[0],
            followersActivity =
                one(
                    "SELECT x.uri FROM activities x WHERE x.author_did = $p AND x.visibility = 'followers' " +
                        "ORDER BY $likeCount DESC LIMIT 1",
                )[0],
            commented = mostOnPublic("comments"),
            liked = mostOnPublic("likes"),
            hot = one("SELECT segment_uri, count(*) FROM segment_efforts GROUP BY segment_uri ORDER BY count(*) DESC LIMIT 1"),
            efforts =
                one(
                    "SELECT e.activity_uri, e.author_did FROM segment_efforts e JOIN activities x ON x.uri = e.activity_uri AND " +
                        "x.visibility = 'public' GROUP BY e.activity_uri, e.author_did ORDER BY count(*) DESC LIMIT 1",
                ),
        )
    }

    fun clubMember(club: String): String =
        one(
            "SELECT a.did FROM actors a JOIN club_members m ON m.member_did = a.did AND m.club_did = ${quote(club)} " +
                "WHERE $ordinary LIMIT 1",
        )[0]

    /** [club]'s newest thread, the one the seed gave comments. */
    fun clubThread(club: String): String =
        one("SELECT uri FROM club_threads WHERE club_did = ${quote(club)} ORDER BY indexed_at DESC, uri LIMIT 1")[0]

    /** The ordinary athlete following the most athletes who imported history, and how many. */
    fun importerFollower(): List<String> =
        one(
            "SELECT a.did, count(*) FROM actors a JOIN follows f ON f.author_did = a.did WHERE $ordinary AND f.subject_did IN " +
                "(SELECT DISTINCT author_did FROM activities WHERE import_batch IS NOT NULL) " +
                "GROUP BY a.did ORDER BY count(*) DESC, a.did LIMIT 1",
        )

    fun count(did: String, column: String): Int = one("SELECT count(*) FROM follows WHERE $column = ${quote(did)}")[0].toInt()

    /** The public activity with the most rows in [table] (likes or comments), and how many. */
    private fun mostOnPublic(table: String): List<String> =
        one(
            "SELECT t.subject_uri, count(*) FROM $table t JOIN activities x ON x.uri = t.subject_uri AND x.visibility = 'public' " +
                "GROUP BY t.subject_uri ORDER BY count(*) DESC LIMIT 1",
        )

    private fun one(sql: String): List<String> =
        connection.createStatement().use { s ->
            s.executeQuery(sql).use { r ->
                check(r.next()) { "nothing for: $sql" }
                (1..r.metaData.columnCount).map { r.getString(it) }
            }
        }

    private fun quote(v: String) = "'${v.replace("'", "''")}'"

    private fun follows(a: String, b: String) = "EXISTS (SELECT 1 FROM follows WHERE author_did = $a AND subject_did = $b)"

    companion object {
        /** The popular athletes, who follow and block differently. */
        private const val TOP = 300

        /** The last athlete before the heavy followers. */
        private const val LAST_ORDINARY = 9000

        private const val CLEAN =
            "a.did NOT IN (SELECT author_did FROM blocks UNION SELECT subject_did FROM blocks UNION SELECT author_did FROM mutes " +
                "UNION SELECT subject_did FROM mutes UNION SELECT uri FROM labels) AND a.follow_policy IS NULL"
    }
}
