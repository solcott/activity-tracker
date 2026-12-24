package io.github.solcott.activitytracker.data.auth

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpaceType

/** Whether the session's sign-in grants everything the app asks for now (auth/account-page). */
@Immutable
sealed interface GrantStatus {
    /** The grant covers every collection the athlete space declares, on a PDS not known to lack Spaces. */
    data object Current : GrantStatus

    /** The PDS can't host spaces, so signing in again wouldn't help. */
    data object SpacesUnsupported : GrantStatus

    /** The sign-in predates part of what the app asks for: signing in again picks up [missing]. */
    data class Outdated(val missing: Set<GrantFeature>) : GrantStatus
}

/** What a missing part of the grant stops the athlete doing, grouped as they'd recognise it rather than by collection. */
enum class GrantFeature {
    /**
     * Followers, Mutuals and Only me activities, their detail categories, tracks, originals, devices, invites, defaults, club feed choices
     * and sharing with other apps.
     */
    PrivateActivities,

    /** Privacy zones and the route trimming that follows them. */
    PrivacyZones,

    /** Profile details that aren't public, and declined follow requests. */
    PrivateProfile,

    /** Likes, comments and comment hides on activities that aren't public. */
    PrivateInteractions,

    /** Blocks and mutes. */
    BlocksAndMutes,

    /** Gear that isn't public, gear defaults and collections. */
    Gear,

    /**
     * Segment matching, leaderboards, brackets, grouping, stars, name votes, trail detail votes, sharing name proposals beyond Public, and
     * being shown on race results.
     */
    SegmentsAndGroups,

    /** Goals that aren't public and the notes on their pauses. */
    Goals,

    /** What the athlete has seen in their Inbox, kept on all their devices. */
    Inbox,

    /** Deleting the athlete's spaces, which leaving Activity Tracker needs (auth/leaving): the scope's `manage=delete`. */
    Leaving;

    companion object {
        /** The feature each collection the athlete space declares belongs to; `GrantStatusTest` checks it covers every one. */
        val byCollection: Map<String, GrantFeature> = buildMap {
            listOf(
                    Nsid.FEED_ACTIVITY,
                    Nsid.FEED_ACTIVITY_DETAILS,
                    Nsid.FEED_ACTIVITY_STREAMS,
                    Nsid.FEED_ACTIVITY_ZONES,
                    Nsid.FEED_ACTIVITY_TRACK,
                    Nsid.FEED_ACTIVITY_SOURCE,
                    Nsid.FEED_ACTIVITY_DEVICES,
                    Nsid.FEED_ACTIVITY_INVITE,
                    Nsid.FEED_ACTIVITY_INVITE_DECLINE,
                    Nsid.ACTOR_ACTIVITY_DEFAULTS,
                    Nsid.ACTOR_CLUB_PREFS,
                    Nsid.ACTOR_SHARE_PREFS,
                )
                .forEach { put(it, PrivateActivities) }
            listOf(Nsid.ACTOR_PRIVACY_ZONES, Nsid.ACTOR_ROUTE_TRIM).forEach { put(it, PrivacyZones) }
            listOf(Nsid.ACTOR_PRIVATE_DETAILS, Nsid.GRAPH_FOLLOW_DECLINE).forEach { put(it, PrivateProfile) }
            listOf(Nsid.FEED_LIKE, Nsid.FEED_COMMENT, Nsid.FEED_COMMENT_HIDE, Nsid.FEED_REPOST).forEach { put(it, PrivateInteractions) }
            listOf(Nsid.GRAPH_BLOCK, Nsid.GRAPH_MUTE).forEach { put(it, BlocksAndMutes) }
            listOf(Nsid.GEAR_ITEM, Nsid.GEAR_AUTO_ASSIGN, Nsid.GEAR_COLLECTION).forEach { put(it, Gear) }
            listOf(
                    Nsid.ACTOR_SEGMENT_PREFS,
                    Nsid.ACTOR_LEADERBOARD_BRACKETS,
                    Nsid.ACTOR_GROUP_PREFS,
                    Nsid.FEED_SEGMENT_TRACK,
                    Nsid.FEED_SEGMENT_STAR,
                    Nsid.FEED_SEGMENT_NAME_VOTE,
                    Nsid.FEED_TRAIL_DETAIL_VOTE,
                    Nsid.FEED_POST,
                    Nsid.FEED_RACE_RESULTS_OPT_IN,
                )
                .forEach { put(it, SegmentsAndGroups) }
            listOf(Nsid.GOAL_GOAL, Nsid.GOAL_PAUSE_NOTE).forEach { put(it, Goals) }
            put(Nsid.NOTIFICATION_SEEN, Inbox)
        }

        /** Every feature, for a session with no athlete-space grant at all. */
        val all: Set<GrantFeature> = entries.toSet()

        /** The features [collections] belong to. A collection with no feature counts as private activities, the widest loss. */
        fun of(collections: Iterable<String>): Set<GrantFeature> =
            collections.mapTo(mutableSetOf()) { byCollection[it] ?: PrivateActivities }
    }
}

/**
 * The grant status of a session with [hasSpacesScope] on a PDS whose Spaces support is [unsupported] or not, where [canWrite] says whether
 * the grant covers a collection and [canDeleteSpaces] whether it may delete the athlete's spaces. A PDS without Spaces wins: signing in
 * again can't fix it. Kept apart from `SessionClients` so it can be tested without a session.
 */
fun grantStatusOf(
    hasSpacesScope: Boolean,
    unsupported: Boolean,
    canDeleteSpaces: Boolean,
    canWrite: (String) -> Boolean,
): GrantStatus =
    when {
        unsupported -> GrantStatus.SpacesUnsupported
        !hasSpacesScope -> GrantStatus.Outdated(GrantFeature.all)
        else -> {
            val missing =
                GrantFeature.of(AthleteSpaceType.collections.filterNot(canWrite)) +
                    if (canDeleteSpaces) emptySet() else setOf(GrantFeature.Leaving)
            if (missing.isEmpty()) GrantStatus.Current else GrantStatus.Outdated(missing)
        }
    }
