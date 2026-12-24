package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.ActivityDefaultsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityDevicesRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityInviteDeclineRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityInviteRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivitySourceRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityTrackRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityZonesRecord
import io.github.solcott.activitytracker.lexicon.app.AthleteSpaceType
import io.github.solcott.activitytracker.lexicon.app.BlockRecord
import io.github.solcott.activitytracker.lexicon.app.CheckDiveSite
import io.github.solcott.activitytracker.lexicon.app.CheckDiveSites
import io.github.solcott.activitytracker.lexicon.app.CheckSegment
import io.github.solcott.activitytracker.lexicon.app.CheckSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.CheckSite
import io.github.solcott.activitytracker.lexicon.app.CheckSites
import io.github.solcott.activitytracker.lexicon.app.ClubDiscussionSpaceType
import io.github.solcott.activitytracker.lexicon.app.ClubEventDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ClubGoalRecord
import io.github.solcott.activitytracker.lexicon.app.ClubPinKind
import io.github.solcott.activitytracker.lexicon.app.ClubPinRecord
import io.github.solcott.activitytracker.lexicon.app.ClubPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.ClubProfileRecord
import io.github.solcott.activitytracker.lexicon.app.ClubRsvpDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ClubSpaceType
import io.github.solcott.activitytracker.lexicon.app.ClubThreadRecord
import io.github.solcott.activitytracker.lexicon.app.CommentHideRecord
import io.github.solcott.activitytracker.lexicon.app.CommentRecord
import io.github.solcott.activitytracker.lexicon.app.DiveSiteRecord
import io.github.solcott.activitytracker.lexicon.app.FinishSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.FollowApprovalRecord
import io.github.solcott.activitytracker.lexicon.app.FollowDeclineRecord
import io.github.solcott.activitytracker.lexicon.app.FollowRecord
import io.github.solcott.activitytracker.lexicon.app.GearAutoAssignRecord
import io.github.solcott.activitytracker.lexicon.app.GearCollectionRecord
import io.github.solcott.activitytracker.lexicon.app.GearItemRecord
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetActivityInvite
import io.github.solcott.activitytracker.lexicon.app.GetActivityInvitees
import io.github.solcott.activitytracker.lexicon.app.GetActivityInvites
import io.github.solcott.activitytracker.lexicon.app.GetActivitySegments
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.GetActorGear
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivitiesByStart
import io.github.solcott.activitytracker.lexicon.app.GetAuthorPosts
import io.github.solcott.activitytracker.lexicon.app.GetBlocks
import io.github.solcott.activitytracker.lexicon.app.GetBlueskyMatches
import io.github.solcott.activitytracker.lexicon.app.GetCalendarFeed
import io.github.solcott.activitytracker.lexicon.app.GetClub
import io.github.solcott.activitytracker.lexicon.app.GetClubFeed
import io.github.solcott.activitytracker.lexicon.app.GetClubGoal
import io.github.solcott.activitytracker.lexicon.app.GetClubGoals
import io.github.solcott.activitytracker.lexicon.app.GetClubLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetClubSpanTotals
import io.github.solcott.activitytracker.lexicon.app.GetClubStats
import io.github.solcott.activitytracker.lexicon.app.GetClubViews
import io.github.solcott.activitytracker.lexicon.app.GetClubs
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.GetDiveSite
import io.github.solcott.activitytracker.lexicon.app.GetDiveSiteConditions
import io.github.solcott.activitytracker.lexicon.app.GetDiveSiteDives
import io.github.solcott.activitytracker.lexicon.app.GetDiveSiteRegulars
import io.github.solcott.activitytracker.lexicon.app.GetEvent
import io.github.solcott.activitytracker.lexicon.app.GetEventActivities
import io.github.solcott.activitytracker.lexicon.app.GetEvents
import io.github.solcott.activitytracker.lexicon.app.GetFollowRequests
import io.github.solcott.activitytracker.lexicon.app.GetFollowers
import io.github.solcott.activitytracker.lexicon.app.GetFollows
import io.github.solcott.activitytracker.lexicon.app.GetGear
import io.github.solcott.activitytracker.lexicon.app.GetGearActivities
import io.github.solcott.activitytracker.lexicon.app.GetHandoffs
import io.github.solcott.activitytracker.lexicon.app.GetImportBatch
import io.github.solcott.activitytracker.lexicon.app.GetLikes
import io.github.solcott.activitytracker.lexicon.app.GetMembers
import io.github.solcott.activitytracker.lexicon.app.GetModerationRole
import io.github.solcott.activitytracker.lexicon.app.GetMutes
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetPathConditions
import io.github.solcott.activitytracker.lexicon.app.GetPaths
import io.github.solcott.activitytracker.lexicon.app.GetPost
import io.github.solcott.activitytracker.lexicon.app.GetProfile
import io.github.solcott.activitytracker.lexicon.app.GetQuotes
import io.github.solcott.activitytracker.lexicon.app.GetReposts
import io.github.solcott.activitytracker.lexicon.app.GetRiddenSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.GetSegmentEfforts
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLines
import io.github.solcott.activitytracker.lexicon.app.GetSegmentMayors
import io.github.solcott.activitytracker.lexicon.app.GetSharedCoreDeletes
import io.github.solcott.activitytracker.lexicon.app.GetSite
import io.github.solcott.activitytracker.lexicon.app.GetSiteConditions
import io.github.solcott.activitytracker.lexicon.app.GetSiteRegulars
import io.github.solcott.activitytracker.lexicon.app.GetSiteVisits
import io.github.solcott.activitytracker.lexicon.app.GetSubject
import io.github.solcott.activitytracker.lexicon.app.GetThread
import io.github.solcott.activitytracker.lexicon.app.GetThreads
import io.github.solcott.activitytracker.lexicon.app.GetTimeline
import io.github.solcott.activitytracker.lexicon.app.GetTrailPhotos
import io.github.solcott.activitytracker.lexicon.app.GetTrailReports
import io.github.solcott.activitytracker.lexicon.app.GetUnreadCount
import io.github.solcott.activitytracker.lexicon.app.GetUpcomingEvents
import io.github.solcott.activitytracker.lexicon.app.GroupPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.LeaderboardBracketsRecord
import io.github.solcott.activitytracker.lexicon.app.LikeRecord
import io.github.solcott.activitytracker.lexicon.app.ListNotifications
import io.github.solcott.activitytracker.lexicon.app.MuteRecord
import io.github.solcott.activitytracker.lexicon.app.NotifyClub
import io.github.solcott.activitytracker.lexicon.app.NotifySpace
import io.github.solcott.activitytracker.lexicon.app.PathRecord
import io.github.solcott.activitytracker.lexicon.app.PostRecord
import io.github.solcott.activitytracker.lexicon.app.PrivacyZonesRecord
import io.github.solcott.activitytracker.lexicon.app.PrivateDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ProfileRecord
import io.github.solcott.activitytracker.lexicon.app.PutSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.RepostRecord
import io.github.solcott.activitytracker.lexicon.app.ResetCalendarFeed
import io.github.solcott.activitytracker.lexicon.app.RouteTrimRecord
import io.github.solcott.activitytracker.lexicon.app.SearchActors
import io.github.solcott.activitytracker.lexicon.app.SearchActorsTypeahead
import io.github.solcott.activitytracker.lexicon.app.SearchClubs
import io.github.solcott.activitytracker.lexicon.app.SearchDiveSiteNames
import io.github.solcott.activitytracker.lexicon.app.SearchDiveSites
import io.github.solcott.activitytracker.lexicon.app.SearchPathNames
import io.github.solcott.activitytracker.lexicon.app.SearchPlaces
import io.github.solcott.activitytracker.lexicon.app.SearchSegmentNames
import io.github.solcott.activitytracker.lexicon.app.SearchSegments
import io.github.solcott.activitytracker.lexicon.app.SearchSiteNames
import io.github.solcott.activitytracker.lexicon.app.SearchSites
import io.github.solcott.activitytracker.lexicon.app.SeenRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentNameProposalRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentNameVoteRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentStarRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentTrackRecord
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.TrailDetailSuggestionRecord
import io.github.solcott.activitytracker.lexicon.app.TrailDetailVoteRecord
import io.github.solcott.activitytracker.lexicon.app.TrailReportRecord
import io.github.solcott.activitytracker.lexicon.atgrp.InboxSpaceType
import io.github.solcott.activitytracker.lexicon.atgrp.MembersSpaceType
import io.github.solcott.activitytracker.lexicon.atgrp.MetaSpaceType
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.lexicon.community.CalendarCollectionSpaceType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The generated namespaces' names (graph, gear, importer, moderation, place, actor, space and club) (dev/lexicon-mirror): each record's
 * encoded `$type` and each query's NSID is the app's named constant, under [Nsid.NAMESPACE], so the lexicon ids and the namespace the
 * hand-written names use can't part.
 */
class GeneratedNsidTest {
    private val bob = Did("did:plc:bob")
    private val at = Instant.parse("2026-12-05T09:00:00Z")

    private fun <T> typeOf(serializer: KSerializer<T>, value: T): String? =
        AtJson.encodeToJsonElement(serializer, value).jsonObject["\$type"]?.jsonPrimitive?.content

    @Test
    fun recordsEncodeTheirNamedType() {
        assertEquals(Nsid.GRAPH_FOLLOW, typeOf(FollowRecord.serializer(), FollowRecord(bob, createdAt = at)))
        assertEquals(Nsid.GRAPH_FOLLOW_APPROVAL, typeOf(FollowApprovalRecord.serializer(), FollowApprovalRecord(bob, createdAt = at)))
        assertEquals(Nsid.GRAPH_FOLLOW_DECLINE, typeOf(FollowDeclineRecord.serializer(), FollowDeclineRecord(bob, createdAt = at)))
        assertEquals(Nsid.GRAPH_BLOCK, typeOf(BlockRecord.serializer(), BlockRecord(bob, createdAt = at)))
        assertEquals(Nsid.GRAPH_MUTE, typeOf(MuteRecord.serializer(), MuteRecord(bob, createdAt = at)))
    }

    @Test
    fun queriesUseTheirNamedNsid() {
        assertEquals(Nsid.GRAPH_GET_FOLLOWERS, GetFollowers.method.nsid)
        assertEquals(Nsid.GRAPH_GET_FOLLOWS, GetFollows.method.nsid)
        assertEquals(Nsid.GRAPH_GET_FOLLOW_REQUESTS, GetFollowRequests.method.nsid)
        assertEquals(Nsid.GRAPH_GET_BLOCKS, GetBlocks.method.nsid)
        assertEquals(Nsid.GRAPH_GET_BLUESKY_MATCHES, GetBlueskyMatches.method.nsid)
        assertEquals(Nsid.GRAPH_GET_MUTES, GetMutes.method.nsid)
    }

    @Test
    fun generatedNamesSitUnderTheNamespace() {
        val names =
            listOf(Nsid.GRAPH_FOLLOW, Nsid.GRAPH_FOLLOW_APPROVAL, Nsid.GRAPH_FOLLOW_DECLINE, Nsid.GRAPH_BLOCK, Nsid.GRAPH_MUTE) +
                listOf(
                    Nsid.GRAPH_GET_FOLLOWERS,
                    Nsid.GRAPH_GET_FOLLOWS,
                    Nsid.GRAPH_GET_FOLLOW_REQUESTS,
                    Nsid.GRAPH_GET_BLOCKS,
                    Nsid.GRAPH_GET_BLUESKY_MATCHES,
                    Nsid.GRAPH_GET_MUTES,
                )
        names.forEach { assertEquals("${Nsid.NAMESPACE}.graph", it.substringBeforeLast('.'), it) }
    }

    @Test
    fun smallNamespacesUseTheirNamedNsids() {
        assertEquals(Nsid.GEAR_ITEM, GearItemRecord.TYPE)
        assertEquals(Nsid.GEAR_AUTO_ASSIGN, GearAutoAssignRecord.TYPE)
        assertEquals(Nsid.GEAR_COLLECTION, GearCollectionRecord.TYPE)
        assertEquals(Nsid.GEAR_GET_GEAR, GetGear.method.nsid)
        assertEquals(Nsid.GEAR_GET_ACTOR_GEAR, GetActorGear.method.nsid)
        assertEquals(Nsid.GEAR_GET_GEAR_ACTIVITIES, GetGearActivities.method.nsid)
        assertEquals(Nsid.IMPORTER_PUT_SEGMENT_CANDIDATES, PutSegmentCandidates.method.nsid)
        assertEquals(Nsid.IMPORTER_FINISH_SEGMENT_CANDIDATES, FinishSegmentCandidates.method.nsid)
        assertEquals(Nsid.IMPORTER_GET_RIDDEN_SEGMENT_CANDIDATES, GetRiddenSegmentCandidates.method.nsid)
        assertEquals(Nsid.IMPORTER_CHECK_SEGMENT_CANDIDATES, CheckSegmentCandidates.method.nsid)
        assertEquals(Nsid.IMPORTER_CHECK_DIVE_SITES, CheckDiveSites.method.nsid)
        assertEquals(Nsid.IMPORTER_CHECK_SITES, CheckSites.method.nsid)
        assertEquals(Nsid.IMPORTER_GET_HANDOFFS, GetHandoffs.method.nsid)
        assertEquals(Nsid.IMPORTER_GET_SEGMENT_LINES, GetSegmentLines.method.nsid)
        assertEquals(Nsid.MODERATION_GET_SUBJECT, GetSubject.method.nsid)
        assertEquals(Nsid.MODERATION_GET_ROLE, GetModerationRole.method.nsid)
        assertEquals(Nsid.NOTIFICATION_SEEN, SeenRecord.TYPE)
        assertEquals(Nsid.NOTIFICATION_LIST_NOTIFICATIONS, ListNotifications.method.nsid)
        assertEquals(Nsid.NOTIFICATION_GET_UNREAD_COUNT, GetUnreadCount.method.nsid)
        assertEquals(Nsid.PLACE_SEARCH_PLACES, SearchPlaces.method.nsid)
        val byNamespace =
            mapOf(
                "gear" to
                    listOf(
                        Nsid.GEAR_ITEM,
                        Nsid.GEAR_AUTO_ASSIGN,
                        Nsid.GEAR_COLLECTION,
                        Nsid.GEAR_GET_GEAR,
                        Nsid.GEAR_GET_ACTOR_GEAR,
                        Nsid.GEAR_GET_GEAR_ACTIVITIES,
                    ),
                "importer" to
                    listOf(
                        Nsid.IMPORTER_PUT_SEGMENT_CANDIDATES,
                        Nsid.IMPORTER_FINISH_SEGMENT_CANDIDATES,
                        Nsid.IMPORTER_GET_RIDDEN_SEGMENT_CANDIDATES,
                        Nsid.IMPORTER_CHECK_SEGMENT_CANDIDATES,
                        Nsid.IMPORTER_CHECK_DIVE_SITES,
                        Nsid.IMPORTER_CHECK_SITES,
                        Nsid.IMPORTER_GET_HANDOFFS,
                        Nsid.IMPORTER_GET_SEGMENT_LINES,
                    ),
                "moderation" to listOf(Nsid.MODERATION_GET_SUBJECT, Nsid.MODERATION_GET_ROLE),
                "notification" to listOf(Nsid.NOTIFICATION_SEEN, Nsid.NOTIFICATION_LIST_NOTIFICATIONS, Nsid.NOTIFICATION_GET_UNREAD_COUNT),
                "place" to listOf(Nsid.PLACE_SEARCH_PLACES),
            )
        byNamespace.forEach { (namespace, names) ->
            names.forEach { assertEquals("${Nsid.NAMESPACE}.$namespace", it.substringBeforeLast('.'), it) }
        }
    }

    @Test
    fun actorAndSpaceUseTheirNamedNsids() {
        val records =
            mapOf(
                Nsid.ACTOR_PROFILE to ProfileRecord.TYPE,
                Nsid.ACTOR_PRIVATE_DETAILS to PrivateDetailsRecord.TYPE,
                Nsid.ACTOR_ACTIVITY_DEFAULTS to ActivityDefaultsRecord.TYPE,
                Nsid.ACTOR_PRIVACY_ZONES to PrivacyZonesRecord.TYPE,
                Nsid.ACTOR_ROUTE_TRIM to RouteTrimRecord.TYPE,
                Nsid.ACTOR_SEGMENT_PREFS to SegmentPrefsRecord.TYPE,
                Nsid.ACTOR_LEADERBOARD_BRACKETS to LeaderboardBracketsRecord.TYPE,
                Nsid.ACTOR_GROUP_PREFS to GroupPrefsRecord.TYPE,
                Nsid.ACTOR_CLUB_PREFS to ClubPrefsRecord.TYPE,
            )
        records.forEach { (name, type) -> assertEquals(name, type) }
        assertEquals(Nsid.ACTOR_PROFILE, typeOf(ProfileRecord.serializer(), ProfileRecord()))
        assertEquals(Nsid.ACTOR_GET_PROFILE, GetProfile.method.nsid)
        assertEquals(Nsid.ACTOR_SEARCH_ACTORS, SearchActors.method.nsid)
        assertEquals(Nsid.ACTOR_SEARCH_ACTORS_TYPEAHEAD, SearchActorsTypeahead.method.nsid)
        assertEquals(Nsid.SPACE_NOTIFY_SPACE, NotifySpace.method.nsid)
        val spaces =
            mapOf(
                Nsid.SPACE_ATHLETE to AthleteSpaceType.NSID,
                Nsid.SPACE_CLUB to ClubSpaceType.NSID,
                Nsid.SPACE_CLUB_DISCUSSION to ClubDiscussionSpaceType.NSID,
            )
        spaces.forEach { (name, type) -> assertEquals(name, type) }
        (records.keys + Nsid.ACTOR_GET_PROFILE + Nsid.ACTOR_SEARCH_ACTORS).forEach {
            assertEquals("${Nsid.NAMESPACE}.actor", it.substringBeforeLast('.'), it)
        }
        (spaces.keys + Nsid.SPACE_NOTIFY_SPACE).forEach { assertEquals("${Nsid.NAMESPACE}.space", it.substringBeforeLast('.'), it) }
    }

    @Test
    fun feedRecordsUseTheirNamedNsids() {
        val records =
            mapOf(
                Nsid.FEED_LIKE to LikeRecord.TYPE,
                Nsid.FEED_REPOST to RepostRecord.TYPE,
                Nsid.FEED_COMMENT to CommentRecord.TYPE,
                Nsid.FEED_COMMENT_HIDE to CommentHideRecord.TYPE,
                Nsid.FEED_SEGMENT_STAR to SegmentStarRecord.TYPE,
                Nsid.FEED_SEGMENT_NAME_PROPOSAL to SegmentNameProposalRecord.TYPE,
                Nsid.FEED_SEGMENT_NAME_VOTE to SegmentNameVoteRecord.TYPE,
                Nsid.FEED_TRAIL_DETAIL_SUGGESTION to TrailDetailSuggestionRecord.TYPE,
                Nsid.FEED_TRAIL_DETAIL_VOTE to TrailDetailVoteRecord.TYPE,
                Nsid.FEED_TRAIL_REPORT to TrailReportRecord.TYPE,
                Nsid.FEED_ACTIVITY_INVITE to ActivityInviteRecord.TYPE,
                Nsid.FEED_ACTIVITY_INVITE_DECLINE to ActivityInviteDeclineRecord.TYPE,
                Nsid.FEED_POST to PostRecord.TYPE,
                Nsid.FEED_SEGMENT to SegmentRecord.TYPE,
                Nsid.FEED_PATH to PathRecord.TYPE,
                Nsid.FEED_DIVE_SITE to DiveSiteRecord.TYPE,
                Nsid.FEED_SITE to SiteRecord.TYPE,
                Nsid.FEED_SEGMENT_TRACK to SegmentTrackRecord.TYPE,
                Nsid.FEED_ACTIVITY to ActivityRecord.TYPE,
                Nsid.FEED_ACTIVITY_DETAILS to ActivityDetailsRecord.TYPE,
                Nsid.FEED_ACTIVITY_STREAMS to ActivityStreamsRecord.TYPE,
                Nsid.FEED_ACTIVITY_TRACK to ActivityTrackRecord.TYPE,
                Nsid.FEED_ACTIVITY_SOURCE to ActivitySourceRecord.TYPE,
                Nsid.FEED_ACTIVITY_DEVICES to ActivityDevicesRecord.TYPE,
                Nsid.FEED_ACTIVITY_ZONES to ActivityZonesRecord.TYPE,
            )
        records.forEach { (name, type) -> assertEquals(name, type) }
        records.values.forEach { assertTrue(it.startsWith("${Nsid.NAMESPACE}.feed."), it) }
    }

    @Test
    fun feedQueriesUseTheirNamedNsids() {
        val queries =
            mapOf(
                Nsid.FEED_GET_REPOSTS to GetReposts.method.nsid,
                Nsid.FEED_GET_QUOTES to GetQuotes.method.nsid,
                Nsid.FEED_GET_AUTHOR_POSTS to GetAuthorPosts.method.nsid,
                Nsid.FEED_GET_POST to GetPost.method.nsid,
                Nsid.FEED_GET_TIMELINE to GetTimeline.method.nsid,
                Nsid.FEED_GET_AUTHOR_ACTIVITIES to GetAuthorActivities.method.nsid,
                Nsid.FEED_GET_AUTHOR_ACTIVITIES_BY_START to GetAuthorActivitiesByStart.method.nsid,
                Nsid.FEED_GET_IMPORT_BATCH to GetImportBatch.method.nsid,
                Nsid.FEED_GET_ACTIVITY to GetActivity.method.nsid,
                Nsid.FEED_GET_LIKES to GetLikes.method.nsid,
                Nsid.FEED_GET_COMMENTS to GetComments.method.nsid,
                Nsid.FEED_GET_ACTIVITY_INVITES to GetActivityInvites.method.nsid,
                Nsid.FEED_GET_SHARED_CORE_DELETES to GetSharedCoreDeletes.method.nsid,
                Nsid.FEED_GET_ACTIVITY_INVITE to GetActivityInvite.method.nsid,
                Nsid.FEED_GET_ACTIVITY_INVITEES to GetActivityInvitees.method.nsid,
                Nsid.FEED_GET_TRAIL_REPORTS to GetTrailReports.method.nsid,
                Nsid.FEED_GET_TRAIL_PHOTOS to GetTrailPhotos.method.nsid,
                Nsid.FEED_GET_PATH_CONDITIONS to GetPathConditions.method.nsid,
                Nsid.FEED_GET_SEGMENT to GetSegment.method.nsid,
                Nsid.FEED_SEARCH_SEGMENTS to SearchSegments.method.nsid,
                Nsid.FEED_SEARCH_SEGMENT_NAMES to SearchSegmentNames.method.nsid,
                Nsid.FEED_GET_ACTIVITY_SEGMENTS to GetActivitySegments.method.nsid,
                Nsid.FEED_GET_SEGMENT_EFFORTS to GetSegmentEfforts.method.nsid,
                Nsid.FEED_GET_SEGMENT_LEADERBOARD to GetSegmentLeaderboard.method.nsid,
                Nsid.FEED_GET_SEGMENT_MAYORS to GetSegmentMayors.method.nsid,
                Nsid.FEED_CHECK_SEGMENT to CheckSegment.method.nsid,
                Nsid.FEED_GET_PATH to GetPath.method.nsid,
                Nsid.FEED_GET_PATHS to GetPaths.method.nsid,
                Nsid.FEED_SEARCH_PATH_NAMES to SearchPathNames.method.nsid,
                Nsid.FEED_GET_DIVE_SITE to GetDiveSite.method.nsid,
                Nsid.FEED_SEARCH_DIVE_SITES to SearchDiveSites.method.nsid,
                Nsid.FEED_SEARCH_DIVE_SITE_NAMES to SearchDiveSiteNames.method.nsid,
                Nsid.FEED_CHECK_DIVE_SITE to CheckDiveSite.method.nsid,
                Nsid.FEED_GET_DIVE_SITE_DIVES to GetDiveSiteDives.method.nsid,
                Nsid.FEED_GET_DIVE_SITE_CONDITIONS to GetDiveSiteConditions.method.nsid,
                Nsid.FEED_GET_DIVE_SITE_REGULARS to GetDiveSiteRegulars.method.nsid,
                Nsid.FEED_GET_SITE to GetSite.method.nsid,
                Nsid.FEED_SEARCH_SITES to SearchSites.method.nsid,
                Nsid.FEED_SEARCH_SITE_NAMES to SearchSiteNames.method.nsid,
                Nsid.FEED_CHECK_SITE to CheckSite.method.nsid,
                Nsid.FEED_GET_SITE_VISITS to GetSiteVisits.method.nsid,
                Nsid.FEED_GET_SITE_CONDITIONS to GetSiteConditions.method.nsid,
                Nsid.FEED_GET_SITE_REGULARS to GetSiteRegulars.method.nsid,
                Nsid.FEED_GET_ACTIVITY_STREAMS to GetActivityStreams.method.nsid,
            )
        assertEquals(44, queries.size)
        queries.forEach { (name, nsid) -> assertEquals(name, nsid) }
        queries.values.forEach { assertTrue(it.startsWith("${Nsid.NAMESPACE}.feed."), it) }
    }

    @Test
    fun clubUsesItsNamedNsids() {
        val records =
            mapOf(
                Nsid.CLUB_PROFILE to ClubProfileRecord.TYPE,
                Nsid.CLUB_GOAL to ClubGoalRecord.TYPE,
                Nsid.CLUB_THREAD to ClubThreadRecord.TYPE,
                Nsid.CLUB_PIN to ClubPinRecord.TYPE,
                Nsid.CLUB_EVENT_DETAILS to ClubEventDetailsRecord.TYPE,
                Nsid.CLUB_RSVP_DETAILS to ClubRsvpDetailsRecord.TYPE,
            )
        records.forEach { (name, type) -> assertEquals(name, type) }
        val methods =
            mapOf(
                Nsid.CLUB_GET_CLUB to GetClub.method.nsid,
                Nsid.CLUB_GET_CLUBS to GetClubs.method.nsid,
                Nsid.CLUB_GET_CLUB_VIEWS to GetClubViews.method.nsid,
                Nsid.CLUB_SEARCH_CLUBS to SearchClubs.method.nsid,
                Nsid.CLUB_GET_MEMBERS to GetMembers.method.nsid,
                Nsid.CLUB_GET_CLUB_FEED to GetClubFeed.method.nsid,
                Nsid.CLUB_GET_CLUB_STATS to GetClubStats.method.nsid,
                Nsid.CLUB_GET_CLUB_LEADERBOARD to GetClubLeaderboard.method.nsid,
                Nsid.CLUB_GET_CLUB_GOALS to GetClubGoals.method.nsid,
                Nsid.CLUB_GET_CLUB_GOAL to GetClubGoal.method.nsid,
                Nsid.CLUB_GET_CLUB_SPAN_TOTALS to GetClubSpanTotals.method.nsid,
                Nsid.CLUB_NOTIFY_CLUB to NotifyClub.method.nsid,
                Nsid.CLUB_GET_THREADS to GetThreads.method.nsid,
                Nsid.CLUB_GET_THREAD to GetThread.method.nsid,
                Nsid.CLUB_GET_EVENTS to GetEvents.method.nsid,
                Nsid.CLUB_GET_EVENT to GetEvent.method.nsid,
                Nsid.CLUB_GET_EVENT_ACTIVITIES to GetEventActivities.method.nsid,
                Nsid.CLUB_GET_UPCOMING_EVENTS to GetUpcomingEvents.method.nsid,
                Nsid.CLUB_GET_CALENDAR_FEED to GetCalendarFeed.method.nsid,
                Nsid.CLUB_RESET_CALENDAR_FEED to ResetCalendarFeed.method.nsid,
            )
        methods.forEach { (name, nsid) -> assertEquals(name, nsid) }
        (records.keys + methods.keys).forEach { assertEquals("${Nsid.NAMESPACE}.club", it.substringBeforeLast('.'), it) }
        val pin =
            ClubPinRecord(
                subject = StrongRef(uri = AtUri("at://did:plc:club/x/y"), cid = Cid("c")),
                kind = ClubPinKind.PIN,
                createdAt = Instant.fromEpochSeconds(0),
            )
        assertEquals(Nsid.CLUB_PIN, typeOf(ClubPinRecord.serializer(), pin))
    }

    @Test
    fun spaceTypesHoldTheirKeysAndCollections() {
        assertEquals("any", AthleteSpaceType.KEY)
        listOf(ClubSpaceType.KEY, ClubDiscussionSpaceType.KEY).forEach { assertEquals("literal:self", it) }
        assertEquals(Nsid.ACTOR_PRIVATE_DETAILS, AthleteSpaceType.collections.first())
        assertEquals(listOf(Nsid.CLUB_PROFILE, Nsid.CLUB_STEWARDSHIP_APPLICATION, Nsid.CLUB_GOAL), ClubSpaceType.collections)
    }

    @Test
    fun atgrpSpaceTypeNsidsAreTheGeneratedOnes() {
        assertEquals(MetaSpaceType.NSID, Nsid.ATGRP_META)
        assertEquals(MembersSpaceType.NSID, Nsid.ATGRP_MEMBERS)
        assertEquals(InboxSpaceType.NSID, Nsid.ATGRP_INBOX)
        assertEquals(listOf(Nsid.ATGRP_INVITE), InboxSpaceType.collections)
    }

    @Test
    fun calendarCollectionSpaceTypeIsTheCommunityOne() {
        assertEquals("community.lexicon.calendar.collection", Nsid.SPACE_CALENDAR_COLLECTION)
        assertEquals(CalendarCollectionSpaceType.NSID, Nsid.SPACE_CALENDAR_COLLECTION)
        assertEquals("any", CalendarCollectionSpaceType.KEY)
        assertEquals(listOf(Nsid.CALENDAR_EVENT, Nsid.CALENDAR_RSVP), CalendarCollectionSpaceType.collections)
        assertEquals(CalendarCollectionSpaceType.NSID, Nsid.SPACE_CLUB_EVENTS, "a club's events space is the community calendar's")
    }
}
