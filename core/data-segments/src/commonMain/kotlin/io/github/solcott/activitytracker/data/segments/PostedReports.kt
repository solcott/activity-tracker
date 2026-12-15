package io.github.solcott.activitytracker.data.segments

import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * This session's [posted] reports on one place against the AppView's conditions, whose newest counted report is [latestAt]: [pending] are
 * those posted within [POSTED_GRACE] of [now] and newer than that (by more than [SKEW], since the device's clock may run ahead), oldest
 * first, and [authorCounted] says whether one the AppView already counts ([counts], not [deleted]) has counted the athlete already, so a
 * second report doesn't count them twice. Trail, crag and spot conditions all lay their reports over the served ones this way.
 */
internal class PostedReports<R>(val pending: List<R>, val authorCounted: Boolean)

@Suppress("LongParameterList") // The reports and how to read each, shared by trail, crag and spot conditions.
internal fun <R> postedReports(
    posted: List<R>,
    deleted: Set<String>,
    latestAt: Instant?,
    now: Instant,
    indexedAt: (R) -> Instant,
    uri: (R) -> String,
    counts: (R) -> Boolean,
): PostedReports<R> {
    val pending = posted.filter { now - indexedAt(it) < POSTED_GRACE && (latestAt?.let { at -> at < indexedAt(it) - SKEW } ?: true) }
    val counted = posted.any { counts(it) && it !in pending && uri(it) !in deleted }
    return PostedReports(pending.sortedBy(indexedAt), counted)
}

/** How long a posted report shows before the AppView counts it: Jetstream takes seconds, so one still uncounted was dropped. */
internal val POSTED_GRACE = 5.minutes

/** How far the device's clock may run ahead of the AppView's when judging whether it counted a report. */
private val SKEW = 1.minutes
