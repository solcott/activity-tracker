package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityBestEfforts
import io.github.solcott.activitytracker.appview.db.ActivityHighlightsBuilt
import io.github.solcott.activitytracker.appview.db.ActivityMembers
import io.github.solcott.activitytracker.appview.db.RouteTicks
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.ops.drainBatches
import io.github.solcott.activitytracker.appview.segments.lockBoardAuthors
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.HighlightKind
import org.jetbrains.exposed.v1.core.Key
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.notInSubQuery
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select

// Activity highlights (feed/activity-highlights): what each activity was to its athlete on its day. Derived here into
// `activity_highlights`, over all the athlete's own activities, for the subjects a change touches: a distance, a segment, a summit or pass,
// or their sends as a whole (`HighlightSubject.kt`). `api/HighlightViews.kt` serves them.

private val TOUCHED = Key<MutableMap<String, MutableSet<HighlightSubject>>>()

/**
 * Runs [block], in which every change to what highlights are judged over is touched, before it as after, then rederives each subject
 * touched once, holding every athlete named first and in DID order as [deferringGoalMarks] does. Nested calls join the outermost.
 */
internal fun <T> JdbcTransaction.rederivingHighlights(block: () -> T): T {
    if (getUserData(TOUCHED) != null) return block()
    val touched = linkedMapOf<String, MutableSet<HighlightSubject>>()
    putUserData(TOUCHED, touched)
    val result =
        try {
            block()
        } finally {
            removeUserData(TOUCHED)
        }
    lockBoardAuthors(touched.keys)
    touched.forEach { (author, subjects) -> rederiveHighlights(author, subjects) }
    return result
}

/** [rederivingHighlights] around a [change] that [touch]es the same subjects read before and after it. */
internal fun <T> JdbcTransaction.rederivingHighlights(touch: () -> Unit, change: () -> T): T = rederivingHighlights {
    touch()
    change().also { touch() }
}

private fun JdbcTransaction.touch(author: String, subject: HighlightSubject) {
    checkNotNull(getUserData(TOUCHED)) { "highlights touched outside rederivingHighlights" }.getOrPut(author) { linkedSetOf() } += subject
}

/** Everything [author]'s highlights are judged over. */
internal fun JdbcTransaction.touchHighlightsOf(author: String) = touch(author, ALL_HIGHLIGHTS)

/** The athletes and segments of the efforts [where] selects. */
internal fun JdbcTransaction.touchEfforts(where: SegmentEfforts.() -> Op<Boolean>) =
    SegmentEfforts.select(SegmentEfforts.authorDid, SegmentEfforts.segmentUri)
        .where { SegmentEfforts.where() }
        .withDistinct()
        .toList()
        .forEach { touch(it[SegmentEfforts.authorDid], HighlightSubject(HighlightKind.SEGMENT_PR, it[SegmentEfforts.segmentUri])) }

/** The athletes and sites of the visits [where] selects. */
internal fun JdbcTransaction.touchVisits(where: SiteVisits.() -> Op<Boolean>) =
    SiteVisits.select(SiteVisits.authorDid, SiteVisits.siteUri)
        .where { SiteVisits.where() }
        .withDistinct()
        .toList()
        .forEach { touch(it[SiteVisits.authorDid], HighlightSubject(HighlightKind.FIRST_VISIT, it[SiteVisits.siteUri])) }

/** The athletes with a send of one of [routes] or of a route duplicating it, whose grade it then takes. */
internal fun JdbcTransaction.touchSendsOf(routes: Collection<String>) =
    duplicatesResolving(routes)
        .keys
        .inChunks { chunk ->
            RouteTicks.select(RouteTicks.authorDid)
                .where { (RouteTicks.routeUri inList chunk) and (RouteTicks.isSend eq true) }
                .withDistinct()
                .map { it[RouteTicks.authorDid] }
        }
        .distinct()
        .forEach { touch(it, ALL_SENDS) }

/**
 * What [activity]'s highlights, and those it is compared in, are judged over: its own distances, segments, sites and sends, and those of
 * its recordings and the members it claims, which count or not by what it is.
 */
internal fun JdbcTransaction.touchActivity(activity: String) {
    val author = AtUri(activity).authority
    val recordings = Activities.select(Activities.uri).where { Activities.recordingOf eq activity }.map { it[Activities.uri] }
    val members =
        ActivityMembers.select(ActivityMembers.memberUri)
            .where { ActivityMembers.combinedUri eq activity }
            .map { it[ActivityMembers.memberUri] }
    val all = (recordings + members + activity).distinct()
    touchEfforts { (authorDid eq author) and (activityUri inList all) }
    touchVisits { (authorDid eq author) and (activityUri inList all) }
    ActivityBestEfforts.select(ActivityBestEfforts.distance)
        .where { (ActivityBestEfforts.authorDid eq author) and (ActivityBestEfforts.activityUri inList all) }
        .withDistinct()
        .toList()
        .forEach { touch(author, HighlightSubject(HighlightKind.DISTANCE_PR, it[ActivityBestEfforts.distance].toString())) }
    val sent =
        RouteTicks.select(RouteTicks.activityUri)
            .where { (RouteTicks.authorDid eq author) and (RouteTicks.activityUri inList all) and (RouteTicks.isSend eq true) }
            .any()
    if (sent) touch(author, ALL_SENDS)
}

/** Rederives what the activities a label among [subjects] names are judged in, since a taken-down activity isn't compared with. */
internal fun JdbcTransaction.rederiveHighlightsLabelled(subjects: Collection<String>) = rederivingHighlights {
    subjects
        .filter { subject -> runCatching { AtUri(subject) }.getOrNull()?.collection == Nsid.FEED_ACTIVITY }
        .forEach { touchActivity(it) }
}

/**
 * Derives the highlights of each athlete indexed before they were kept, one athlete per transaction, so a restart resumes with the athletes
 * left; indexing keeps them true after. Returns how many athletes it did.
 */
internal suspend fun fillHighlights(db: Database): Int =
    drainBatches(1) {
        val authors = db.tx {
            Activities.select(Activities.authorDid)
                .where { Activities.authorDid notInSubQuery ActivityHighlightsBuilt.select(ActivityHighlightsBuilt.did) }
                .withDistinct()
                .limit(FILL_BATCH)
                .map { it[Activities.authorDid] }
        }
        for (author in authors) {
            db.tx {
                rederivingHighlights { touchHighlightsOf(author) }
                ActivityHighlightsBuilt.insertIgnore { it[did] = author }
            }
        }
        authors.size
    }

private const val FILL_BATCH = 200
