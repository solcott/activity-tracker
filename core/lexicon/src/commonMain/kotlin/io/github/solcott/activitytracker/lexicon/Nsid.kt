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
import io.github.solcott.activitytracker.lexicon.app.CheckName
import io.github.solcott.activitytracker.lexicon.app.CheckRoute
import io.github.solcott.activitytracker.lexicon.app.CheckRoutes
import io.github.solcott.activitytracker.lexicon.app.CheckSegment
import io.github.solcott.activitytracker.lexicon.app.CheckSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.CheckSite
import io.github.solcott.activitytracker.lexicon.app.CheckSites
import io.github.solcott.activitytracker.lexicon.app.ClubDiscussionSpaceType
import io.github.solcott.activitytracker.lexicon.app.ClubEventDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ClubGoalRecord
import io.github.solcott.activitytracker.lexicon.app.ClubPinRecord
import io.github.solcott.activitytracker.lexicon.app.ClubPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.ClubProfileRecord
import io.github.solcott.activitytracker.lexicon.app.ClubRsvpDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ClubSpaceType
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipApplicationRecord
import io.github.solcott.activitytracker.lexicon.app.ClubThreadRecord
import io.github.solcott.activitytracker.lexicon.app.ClubTrailUpdateRecord
import io.github.solcott.activitytracker.lexicon.app.ClubTrailsSpaceType
import io.github.solcott.activitytracker.lexicon.app.CommentHideRecord
import io.github.solcott.activitytracker.lexicon.app.CommentRecord
import io.github.solcott.activitytracker.lexicon.app.DiveSiteRecord
import io.github.solcott.activitytracker.lexicon.app.FinishAmenities
import io.github.solcott.activitytracker.lexicon.app.FinishBoundaries
import io.github.solcott.activitytracker.lexicon.app.FinishSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.FollowApprovalRecord
import io.github.solcott.activitytracker.lexicon.app.FollowDeclineRecord
import io.github.solcott.activitytracker.lexicon.app.FollowRecord
import io.github.solcott.activitytracker.lexicon.app.GearAutoAssignRecord
import io.github.solcott.activitytracker.lexicon.app.GearCollectionRecord
import io.github.solcott.activitytracker.lexicon.app.GearItemRecord
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetActivityCrags
import io.github.solcott.activitytracker.lexicon.app.GetActivityInvite
import io.github.solcott.activitytracker.lexicon.app.GetActivityInvitees
import io.github.solcott.activitytracker.lexicon.app.GetActivityInvites
import io.github.solcott.activitytracker.lexicon.app.GetActivitySegments
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.GetActivityVenues
import io.github.solcott.activitytracker.lexicon.app.GetActorGear
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivitiesByStart
import io.github.solcott.activitytracker.lexicon.app.GetAuthorPosts
import io.github.solcott.activitytracker.lexicon.app.GetBlocks
import io.github.solcott.activitytracker.lexicon.app.GetCalendarFeed
import io.github.solcott.activitytracker.lexicon.app.GetClub
import io.github.solcott.activitytracker.lexicon.app.GetClubFeed
import io.github.solcott.activitytracker.lexicon.app.GetClubGoal
import io.github.solcott.activitytracker.lexicon.app.GetClubGoals
import io.github.solcott.activitytracker.lexicon.app.GetClubLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetClubSpanTotals
import io.github.solcott.activitytracker.lexicon.app.GetClubStats
import io.github.solcott.activitytracker.lexicon.app.GetClubTrails
import io.github.solcott.activitytracker.lexicon.app.GetClubViews
import io.github.solcott.activitytracker.lexicon.app.GetClubs
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.GetCourseCrossings
import io.github.solcott.activitytracker.lexicon.app.GetCragRoutes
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
import io.github.solcott.activitytracker.lexicon.app.GetGoal
import io.github.solcott.activitytracker.lexicon.app.GetGoalHistoryPreview
import io.github.solcott.activitytracker.lexicon.app.GetGoals
import io.github.solcott.activitytracker.lexicon.app.GetHandoffs
import io.github.solcott.activitytracker.lexicon.app.GetImportBatch
import io.github.solcott.activitytracker.lexicon.app.GetLikes
import io.github.solcott.activitytracker.lexicon.app.GetMembers
import io.github.solcott.activitytracker.lexicon.app.GetModerationRole
import io.github.solcott.activitytracker.lexicon.app.GetMutes
import io.github.solcott.activitytracker.lexicon.app.GetOwnVouches
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetPathConditions
import io.github.solcott.activitytracker.lexicon.app.GetPaths
import io.github.solcott.activitytracker.lexicon.app.GetPlaceAmenities
import io.github.solcott.activitytracker.lexicon.app.GetPost
import io.github.solcott.activitytracker.lexicon.app.GetProfile
import io.github.solcott.activitytracker.lexicon.app.GetPyramid
import io.github.solcott.activitytracker.lexicon.app.GetQuotes
import io.github.solcott.activitytracker.lexicon.app.GetRaceBoard
import io.github.solcott.activitytracker.lexicon.app.GetRaces
import io.github.solcott.activitytracker.lexicon.app.GetReposts
import io.github.solcott.activitytracker.lexicon.app.GetRiddenSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.GetRoute
import io.github.solcott.activitytracker.lexicon.app.GetRouteAscents
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.GetSegmentEfforts
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLines
import io.github.solcott.activitytracker.lexicon.app.GetSegmentMayors
import io.github.solcott.activitytracker.lexicon.app.GetSharedCoreDeletes
import io.github.solcott.activitytracker.lexicon.app.GetSite
import io.github.solcott.activitytracker.lexicon.app.GetSiteConditions
import io.github.solcott.activitytracker.lexicon.app.GetSiteRegulars
import io.github.solcott.activitytracker.lexicon.app.GetSiteReports
import io.github.solcott.activitytracker.lexicon.app.GetSiteVisits
import io.github.solcott.activitytracker.lexicon.app.GetSubject
import io.github.solcott.activitytracker.lexicon.app.GetThread
import io.github.solcott.activitytracker.lexicon.app.GetThreads
import io.github.solcott.activitytracker.lexicon.app.GetTimeline
import io.github.solcott.activitytracker.lexicon.app.GetTrailPhotos
import io.github.solcott.activitytracker.lexicon.app.GetTrailReports
import io.github.solcott.activitytracker.lexicon.app.GetUpcomingEvents
import io.github.solcott.activitytracker.lexicon.app.GetVouched
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GroupPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.LeaderboardBracketsRecord
import io.github.solcott.activitytracker.lexicon.app.LikeRecord
import io.github.solcott.activitytracker.lexicon.app.MuteRecord
import io.github.solcott.activitytracker.lexicon.app.NotifyClub
import io.github.solcott.activitytracker.lexicon.app.NotifySpace
import io.github.solcott.activitytracker.lexicon.app.OrganizationRecord
import io.github.solcott.activitytracker.lexicon.app.PathRecord
import io.github.solcott.activitytracker.lexicon.app.PauseNoteRecord
import io.github.solcott.activitytracker.lexicon.app.PostRecord
import io.github.solcott.activitytracker.lexicon.app.PrivacyZonesRecord
import io.github.solcott.activitytracker.lexicon.app.PrivateDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ProfileRecord
import io.github.solcott.activitytracker.lexicon.app.PutAmenities
import io.github.solcott.activitytracker.lexicon.app.PutBoundaries
import io.github.solcott.activitytracker.lexicon.app.PutSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.RaceResultsOptInRecord
import io.github.solcott.activitytracker.lexicon.app.RepostRecord
import io.github.solcott.activitytracker.lexicon.app.ResetCalendarFeed
import io.github.solcott.activitytracker.lexicon.app.RouteRecord
import io.github.solcott.activitytracker.lexicon.app.RouteTrimRecord
import io.github.solcott.activitytracker.lexicon.app.SearchActors
import io.github.solcott.activitytracker.lexicon.app.SearchAmenities
import io.github.solcott.activitytracker.lexicon.app.SearchClubs
import io.github.solcott.activitytracker.lexicon.app.SearchDiveSiteNames
import io.github.solcott.activitytracker.lexicon.app.SearchDiveSites
import io.github.solcott.activitytracker.lexicon.app.SearchPathNames
import io.github.solcott.activitytracker.lexicon.app.SearchPlaces
import io.github.solcott.activitytracker.lexicon.app.SearchRoutes
import io.github.solcott.activitytracker.lexicon.app.SearchSegmentNames
import io.github.solcott.activitytracker.lexicon.app.SearchSegments
import io.github.solcott.activitytracker.lexicon.app.SearchSiteNames
import io.github.solcott.activitytracker.lexicon.app.SearchSites
import io.github.solcott.activitytracker.lexicon.app.SearchVouchable
import io.github.solcott.activitytracker.lexicon.app.SegmentNameProposalRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentNameVoteRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentStarRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentTrackRecord
import io.github.solcott.activitytracker.lexicon.app.SharePrefsRecord
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteReportRecord
import io.github.solcott.activitytracker.lexicon.app.TrailDetailSuggestionRecord
import io.github.solcott.activitytracker.lexicon.app.TrailDetailVoteRecord
import io.github.solcott.activitytracker.lexicon.app.TrailReportRecord
import io.github.solcott.activitytracker.lexicon.app.VouchRecord
import io.github.solcott.activitytracker.lexicon.atgrp.InboxSpaceType
import io.github.solcott.activitytracker.lexicon.atgrp.MembersSpaceType
import io.github.solcott.activitytracker.lexicon.atgrp.MetaSpaceType
import io.github.solcott.activitytracker.lexicon.community.CalendarCollectionSpaceType
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord

/**
 * Every NSID this app defines. [NAMESPACE] is a placeholder: rename it here (and the `lexicons/` directory + `id` fields) before any real
 * records are written to a public PDS.
 */
object Nsid {
    const val NAMESPACE = "app.activitytracker"

    const val ACTOR_PROFILE = ProfileRecord.TYPE
    /**
     * A record kept only in an athlete's tier space ([SPACE_ATHLETE]), so it never reaches the firehose; the AppView indexes its FTP
     * entries alone from each tier, for mark goals (goals/goal-marks).
     */
    const val ACTOR_PRIVATE_DETAILS = PrivateDetailsRecord.TYPE
    /**
     * A record kept only in an athlete's `self` tier space ([SPACE_ATHLETE]): the visibilities new activities start with. Never indexed.
     */
    const val ACTOR_ACTIVITY_DEFAULTS = ActivityDefaultsRecord.TYPE
    /** A record kept only in an athlete's `self` tier space ([SPACE_ATHLETE]): the places hidden from their routes. Never indexed. */
    const val ACTOR_PRIVACY_ZONES = PrivacyZonesRecord.TYPE
    /**
     * A record kept only in an athlete's `self` tier space ([SPACE_ATHLETE]): which [ACTOR_PRIVACY_ZONES] save their polylines were trimmed
     * by. Never indexed.
     */
    const val ACTOR_ROUTE_TRIM = RouteTrimRecord.TYPE
    /**
     * A record kept only in an athlete's `self` tier space ([SPACE_ATHLETE]): whether segment matching is on. Indexed from `self` only,
     * through the space, never from the firehose.
     */
    const val ACTOR_SEGMENT_PREFS = SegmentPrefsRecord.TYPE
    /**
     * A record kept only in an athlete's `self` tier space ([SPACE_ATHLETE]), only while they've chosen age, weight and gender
     * leaderboards: their brackets. Indexed from `self` only, through the space, never from the firehose.
     */
    const val ACTOR_LEADERBOARD_BRACKETS = LeaderboardBracketsRecord.TYPE
    /**
     * A record kept only in an athlete's `self` tier space ([SPACE_ATHLETE]), one per race they chose to be shown on the results of
     * (segments/race-boards). Indexed from `self` only, through the space, never from the firehose.
     */
    const val FEED_RACE_RESULTS_OPT_IN = RaceResultsOptInRecord.TYPE
    /**
     * A record kept only in an athlete's `self` tier space ([SPACE_ATHLETE]): whether and with whom their activities may be grouped with
     * other athletes'. Indexed from `self` only, through the space, never from the firehose.
     */
    const val ACTOR_GROUP_PREFS = GroupPrefsRecord.TYPE
    /**
     * A record kept only in an athlete's `self` tier space ([SPACE_ATHLETE]): whether club feeds show their activities by default, and the
     * clubs whose feeds leave them out. Indexed from `self` only, through the space, never from the firehose.
     */
    const val ACTOR_CLUB_PREFS = ClubPrefsRecord.TYPE
    /**
     * A record kept only in an athlete's `self` tier space ([SPACE_ATHLETE]): whether their Public activities are also shared as
     * `space.for-my.activity` records. Never indexed.
     */
    const val ACTOR_SHARE_PREFS = SharePrefsRecord.TYPE
    /**
     * An account's public declaration that it is an organization (clubs/organization-accounts), indexed from the repo: its kind and the
     * club that acts for it, a link that counts only while that club's profile names the account back.
     */
    const val ACTOR_ORGANIZATION = OrganizationRecord.TYPE
    const val ACTOR_GET_PROFILE = GetProfile.NSID
    const val ACTOR_SEARCH_ACTORS = SearchActors.NSID
    const val ACTOR_CHECK_NAME = CheckName.NSID
    /**
     * An organization's public vouch for another organization it knows (clubs/delegated-verification), keyed by the subject's DID and
     * indexed from the repo only while its author is an organization.
     */
    const val ACTOR_VOUCH = VouchRecord.TYPE
    const val ACTOR_GET_VOUCHED = GetVouched.NSID
    const val ACTOR_GET_OWN_VOUCHES = GetOwnVouches.NSID
    const val ACTOR_SEARCH_VOUCHABLE = SearchVouchable.NSID

    const val FEED_ACTIVITY = ActivityRecord.TYPE
    const val FEED_LIKE = LikeRecord.TYPE
    const val FEED_COMMENT = CommentRecord.TYPE
    /** The athlete hid a comment on their own activity; keyed by the comment (`commentHideRkey` in `core/atproto`). */
    const val FEED_COMMENT_HIDE = CommentHideRecord.TYPE
    /**
     * A post in the feed (feed/posts): in the author's repo when public, else in their followers or mutuals space ([SPACE_ATHLETE]).
     * Indexed from both.
     */
    const val FEED_POST = PostRecord.TYPE
    /**
     * A repost of someone else's [FEED_POST] (feed/reposts): in the reposter's repo when the post is public, else in their interactions
     * space ([SPACE_ATHLETE]). Indexed from both.
     */
    const val FEED_REPOST = RepostRecord.TYPE
    const val FEED_GET_REPOSTS = GetReposts.NSID
    const val FEED_GET_QUOTES = GetQuotes.NSID
    const val FEED_GET_AUTHOR_POSTS = GetAuthorPosts.NSID
    const val FEED_GET_POST = GetPost.NSID
    const val FEED_GET_TIMELINE = GetTimeline.NSID
    const val FEED_GET_AUTHOR_ACTIVITIES = GetAuthorActivities.NSID
    const val FEED_GET_AUTHOR_ACTIVITIES_BY_START = GetAuthorActivitiesByStart.NSID
    const val FEED_GET_IMPORT_BATCH = GetImportBatch.NSID
    const val FEED_GET_ACTIVITY = GetActivity.NSID
    const val FEED_GET_LIKES = GetLikes.NSID
    const val FEED_GET_COMMENTS = GetComments.NSID
    const val FEED_ACTIVITY_STREAMS = ActivityStreamsRecord.TYPE
    /**
     * An activity's summary fields in a detail category narrower than the activity, kept only in the athlete's tier space for that
     * category's visibility ([SPACE_ATHLETE]).
     */
    const val FEED_ACTIVITY_DETAILS = ActivityDetailsRecord.TYPE
    /** An activity's zone snapshots, apart from its streams because they can be narrower (the training's visibility). */
    const val FEED_ACTIVITY_ZONES = ActivityZonesRecord.TYPE
    /** An activity's full-resolution track, kept only in the athlete's `self` tier space ([SPACE_ATHLETE]) and never indexed. */
    const val FEED_ACTIVITY_TRACK = ActivityTrackRecord.TYPE

    /**
     * An activity's track trimmed by the athlete's privacy zones, for segment matching and grouping, kept only in the athlete's `self` tier
     * space ([SPACE_ATHLETE]) while either is on. Indexed from `self` only, through the space, never from the firehose.
     */
    const val FEED_SEGMENT_TRACK = SegmentTrackRecord.TYPE
    /** A public segment, kept only in its creator's repo and indexed from the firehose; a copy in a space is ignored. */
    const val FEED_SEGMENT = SegmentRecord.TYPE
    /**
     * The athlete starred a segment, kept only in their `self` tier space ([SPACE_ATHLETE]) and never indexed; keyed by the segment
     * (`segmentStarRkey` in `core/atproto`).
     */
    const val FEED_SEGMENT_STAR = SegmentStarRecord.TYPE
    /**
     * The athlete added a follower to one of their activities (feed/activity-invites), kept only in their `self` tier space
     * ([SPACE_ATHLETE]). Indexed from `self` only, through the space, never from the firehose.
     */
    const val FEED_ACTIVITY_INVITE = ActivityInviteRecord.TYPE
    /** The athlete declined a [FEED_ACTIVITY_INVITE], kept only in their `self` tier space ([SPACE_ATHLETE]) and never indexed. */
    const val FEED_ACTIVITY_INVITE_DECLINE = ActivityInviteDeclineRecord.TYPE
    /** Query: the caller's pending invites. */
    const val FEED_GET_ACTIVITY_INVITES = GetActivityInvites.NSID
    /** Query: the caller's activities whose rkey lost another app's for-my record (feed/formy-adoption). */
    const val FEED_GET_SHARED_CORE_DELETES = GetSharedCoreDeletes.NSID
    /** Query: one invite naming the caller, with what it lets them copy. */
    const val FEED_GET_ACTIVITY_INVITE = GetActivityInvite.NSID
    /** Query: the invitees of one of the caller's activities. */
    const val FEED_GET_ACTIVITY_INVITEES = GetActivityInvitees.NSID
    /**
     * A proposed new name for a segment (segments/segment-names) or a [FEED_SITE] (sites/site-names), kept only in the proposer's repo and
     * indexed from the firehose; a copy in a space is ignored.
     */
    const val FEED_SEGMENT_NAME_PROPOSAL = SegmentNameProposalRecord.TYPE
    /**
     * A vote on a [FEED_SEGMENT_NAME_PROPOSAL], kept only in the voter's `interactions` space ([SPACE_ATHLETE]) and indexed only from
     * there, so it isn't in [indexedCollections].
     */
    const val FEED_SEGMENT_NAME_VOTE = SegmentNameVoteRecord.TYPE
    /**
     * A suggested value for one trail detail of a segment (segments/trail-detail-suggestions), kept only in the author's repo and indexed
     * from the firehose; a copy in a space is ignored.
     */
    const val FEED_TRAIL_DETAIL_SUGGESTION = TrailDetailSuggestionRecord.TYPE
    /**
     * A vote on a [FEED_TRAIL_DETAIL_SUGGESTION] or a confirmation of a trail detail, kept only in the voter's `interactions` space
     * ([SPACE_ATHLETE]) and indexed only from there, so it isn't in [indexedCollections].
     */
    const val FEED_TRAIL_DETAIL_VOTE = TrailDetailVoteRecord.TYPE
    /**
     * A rider's report of a segment's conditions, with photos (segments/trail-reports), kept only in the author's repo and indexed from the
     * firehose; a copy in a space is ignored.
     */
    const val FEED_TRAIL_REPORT = TrailReportRecord.TYPE
    const val FEED_GET_TRAIL_REPORTS = GetTrailReports.NSID
    const val FEED_GET_TRAIL_PHOTOS = GetTrailPhotos.NSID
    const val FEED_GET_PATH_CONDITIONS = GetPathConditions.NSID
    const val FEED_GET_SEGMENT = GetSegment.NSID
    const val FEED_SEARCH_SEGMENTS = SearchSegments.NSID
    const val FEED_SEARCH_SEGMENT_NAMES = SearchSegmentNames.NSID
    const val FEED_GET_ACTIVITY_SEGMENTS = GetActivitySegments.NSID
    const val FEED_GET_SEGMENT_EFFORTS = GetSegmentEfforts.NSID
    const val FEED_GET_SEGMENT_LEADERBOARD = GetSegmentLeaderboard.NSID
    const val FEED_GET_SEGMENT_MAYORS = GetSegmentMayors.NSID
    const val FEED_CHECK_SEGMENT = CheckSegment.NSID
    /**
     * A trail or road that segments lie on (segments/segment-paths), kept only in the segment importer's repo and indexed only from there;
     * a copy anywhere else is ignored.
     */
    const val FEED_PATH = PathRecord.TYPE
    const val FEED_GET_PATH = GetPath.NSID
    const val FEED_GET_PATHS = GetPaths.NSID
    const val FEED_SEARCH_PATH_NAMES = SearchPathNames.NSID
    /**
     * A public site of one kind (sites/site-records, sites/site-kinds), kept only in its creator's repo and indexed from the firehose; a
     * copy in a space is ignored. Renamed through [FEED_SEGMENT_NAME_PROPOSAL] and [FEED_SEGMENT_NAME_VOTE], whose subject may be a site.
     */
    const val FEED_SITE = SiteRecord.TYPE
    const val FEED_GET_SITE = GetSite.NSID
    const val FEED_SEARCH_SITES = SearchSites.NSID
    const val FEED_SEARCH_SITE_NAMES = SearchSiteNames.NSID
    const val FEED_CHECK_SITE = CheckSite.NSID
    const val FEED_GET_SITE_VISITS = GetSiteVisits.NSID
    const val FEED_GET_SITE_CONDITIONS = GetSiteConditions.NSID
    const val FEED_GET_SITE_REGULARS = GetSiteRegulars.NSID
    /** The OpenStreetMap amenities along a path or segment, or near a site (places/amenities). */
    const val FEED_GET_PLACE_AMENITIES = GetPlaceAmenities.NSID
    /** The OpenStreetMap amenities of given kinds in a street-level box (places/amenities). */
    const val FEED_SEARCH_AMENITIES = SearchAmenities.NSID
    /**
     * A climber's report of a crag's conditions, with photos (sites/crags), kept only in the author's repo and indexed from the firehose; a
     * copy in a space is ignored.
     */
    const val FEED_SITE_REPORT = SiteReportRecord.TYPE
    const val FEED_GET_SITE_REPORTS = GetSiteReports.NSID
    const val FEED_GET_ACTIVITY_CRAGS = GetActivityCrags.NSID
    /** The venues an activity's owner may pick in its Venue strip (sites/venues), served to the owner alone. */
    const val FEED_GET_ACTIVITY_VENUES = GetActivityVenues.NSID
    /**
     * A climbing route under its crag (climbing/route-records), kept only in its creator's repo and indexed from the firehose; a copy in a
     * space is ignored.
     */
    const val FEED_ROUTE = RouteRecord.TYPE
    const val FEED_GET_ROUTE = GetRoute.NSID
    const val FEED_GET_CRAG_ROUTES = GetCragRoutes.NSID
    const val FEED_SEARCH_ROUTES = SearchRoutes.NSID
    const val FEED_CHECK_ROUTE = CheckRoute.NSID
    const val FEED_GET_ROUTE_ASCENTS = GetRouteAscents.NSID
    const val FEED_GET_PYRAMID = GetPyramid.NSID
    /**
     * A dive site written before sites had kinds: still indexed as a [FEED_SITE] of kind dive until its creator moves it to one under the
     * same rkey (sites/site-moves). The dive-named queries below answer for kind dive only, kept for released apps.
     */
    const val FEED_DIVE_SITE = DiveSiteRecord.TYPE
    const val FEED_GET_DIVE_SITE = GetDiveSite.NSID
    const val FEED_SEARCH_DIVE_SITES = SearchDiveSites.NSID
    const val FEED_SEARCH_DIVE_SITE_NAMES = SearchDiveSiteNames.NSID
    const val FEED_CHECK_DIVE_SITE = CheckDiveSite.NSID
    const val FEED_GET_DIVE_SITE_DIVES = GetDiveSiteDives.NSID
    const val FEED_GET_DIVE_SITE_CONDITIONS = GetDiveSiteConditions.NSID
    const val FEED_GET_DIVE_SITE_REGULARS = GetDiveSiteRegulars.NSID

    /**
     * The collections a site's record may be in: a [FEED_SITE], the one new sites are written in, first, or a [FEED_DIVE_SITE] not yet
     * moved to one (sites/site-moves).
     */
    val SITE_COLLECTIONS: List<String> = listOf(FEED_SITE, FEED_DIVE_SITE)

    /** The file an activity was imported from, kept only in the athlete's `self` tier space ([SPACE_ATHLETE]) and never indexed. */
    const val FEED_ACTIVITY_SOURCE = ActivitySourceRecord.TYPE
    /**
     * An imported activity's devices and their serial numbers, kept only in the athlete's `self` tier space ([SPACE_ATHLETE]) and never
     * indexed.
     */
    const val FEED_ACTIVITY_DEVICES = ActivityDevicesRecord.TYPE
    /** Not a record or a query: the views' definitions, named in a union member's `$type`. */
    const val FEED_DEFS = "$NAMESPACE.feed.defs"
    const val FEED_GET_ACTIVITY_STREAMS = GetActivityStreams.NSID
    const val MODERATION_GET_SUBJECT = GetSubject.NSID
    const val MODERATION_GET_ROLE = GetModerationRole.NSID

    /** Procedure: the segment importer stages candidate segments in the AppView. Not a record; only the configured importer may call it. */
    const val IMPORTER_PUT_SEGMENT_CANDIDATES = PutSegmentCandidates.NSID
    /** Procedure: the segment importer ends an import run, removing the region's candidates it didn't stage. */
    const val IMPORTER_FINISH_SEGMENT_CANDIDATES = FinishSegmentCandidates.NSID

    /** The importer's staging of a boundary dataset's boundaries, for the land-manager boundary picker (clubs/organization-accounts). */
    const val IMPORTER_PUT_BOUNDARIES = PutBoundaries.NSID

    /** Ends a boundary dataset's import run, removing its boundaries of other runs. */
    const val IMPORTER_FINISH_BOUNDARIES = FinishBoundaries.NSID

    /** The importer's staging of a region's OpenStreetMap amenities, AppView reference data in no repo (places/amenities). */
    const val IMPORTER_PUT_AMENITIES = PutAmenities.NSID

    /** Ends a region's amenity import run, removing its amenities of other runs. */
    const val IMPORTER_FINISH_AMENITIES = FinishAmenities.NSID
    /** Query: the segment importer lists a region's ridden candidates. */
    const val IMPORTER_GET_RIDDEN_SEGMENT_CANDIDATES = GetRiddenSegmentCandidates.NSID
    /** Procedure: the segment importer checks staged candidates for duplicates of live segments, writing nothing. */
    const val IMPORTER_CHECK_SEGMENT_CANDIDATES = CheckSegmentCandidates.NSID
    /** Procedure: checks extracted sites of one kind for duplicates of live ones before the segment importer publishes them. */
    const val IMPORTER_CHECK_SITES = CheckSites.NSID
    /** Procedure: the segment importer lists which of its routes are already published, with their CIDs and their crags'. */
    const val IMPORTER_CHECK_ROUTES = CheckRoutes.NSID
    /** Procedure: [IMPORTER_CHECK_SITES] for kind dive, kept for older importers. */
    const val IMPORTER_CHECK_DIVE_SITES = CheckDiveSites.NSID
    /** Query: the segment importer lists removed active segments and sites to republish (segments/segment-handoffs). */
    const val IMPORTER_GET_HANDOFFS = GetHandoffs.NSID
    /** Query: the segment importer lists the live segments in a box with their lines, to publish the paths they lie on. */
    const val IMPORTER_GET_SEGMENT_LINES = GetSegmentLines.NSID

    /** One piece of an athlete's gear: in their repo when Public, else in their tier space for its visibility ([SPACE_ATHLETE]). */
    const val GEAR_ITEM = GearItemRecord.TYPE
    /** The gear each activity type starts with, kept only in an athlete's `self` tier space ([SPACE_ATHLETE]); never indexed. */
    const val GEAR_AUTO_ASSIGN = GearAutoAssignRecord.TYPE
    /** Query: one gear item and its usage for the viewer. */
    const val GEAR_GET_GEAR = GetGear.NSID
    /** Query: an athlete's gear items the viewer may see, each with its totals. */
    const val GEAR_GET_ACTOR_GEAR = GetActorGear.NSID
    /** Query: the activities counted in an item's usage for the viewer, newest first. */
    const val GEAR_GET_GEAR_ACTIVITIES = GetGearActivities.NSID
    /** A named group of the athlete's gear items, kept only in their `self` tier space ([SPACE_ATHLETE]); never indexed. */
    const val GEAR_COLLECTION = GearCollectionRecord.TYPE

    /** One of an athlete's goals: in their repo when Public, else in their tier space for its visibility ([SPACE_ATHLETE]). */
    const val GOAL_GOAL = GoalRecord.TYPE
    /**
     * The athlete's private note on a goal's latest pause, kept only in their `self` tier space ([SPACE_ATHLETE]) and indexed only from
     * there, so it isn't in [indexedCollections].
     */
    const val GOAL_PAUSE_NOTE = PauseNoteRecord.TYPE
    /** Query: an athlete's goals the viewer may see, each with its current period counted for the viewer. */
    const val GOAL_GET_GOALS = GetGoals.NSID
    /** Query: one goal with its history counted for the viewer. */
    const val GOAL_GET_GOAL = GetGoal.NSID
    /** Query: what a goal of the viewer's own would have counted in their last periods. */
    const val GOAL_GET_GOAL_HISTORY_PREVIEW = GetGoalHistoryPreview.NSID

    // The generated namespaces' names (graph, gear, importer, moderation, place; dev/lexicon-mirror) come from the lexicon ids, through
    // the generated types.
    const val GRAPH_FOLLOW = FollowRecord.TYPE
    const val GRAPH_GET_FOLLOWERS = GetFollowers.NSID
    const val GRAPH_GET_FOLLOWS = GetFollows.NSID
    /** An athlete's public approval of one follower, keyed by the follower's DID. */
    const val GRAPH_FOLLOW_APPROVAL = FollowApprovalRecord.TYPE
    /** A record kept only in an athlete's `self` tier space ([SPACE_ATHLETE]), so it never reaches the firehose and isn't indexed. */
    const val GRAPH_FOLLOW_DECLINE = FollowDeclineRecord.TYPE
    const val GRAPH_GET_FOLLOW_REQUESTS = GetFollowRequests.NSID
    /** An athlete's block of one account, kept only in their `interactions` space ([SPACE_ATHLETE]) and keyed by the subject's DID. */
    const val GRAPH_BLOCK = BlockRecord.TYPE
    /** An athlete's mute of one account, kept only in their `interactions` space ([SPACE_ATHLETE]) and keyed by the subject's DID. */
    const val GRAPH_MUTE = MuteRecord.TYPE
    const val GRAPH_GET_BLOCKS = GetBlocks.NSID
    const val GRAPH_GET_MUTES = GetMutes.NSID

    /**
     * Bluesky's public block record. The AppView honors an athlete's Bluesky blocks as blocks here too; clients never write `app.bsky.*`
     * records.
     */
    const val BSKY_GRAPH_BLOCK = "app.bsky.graph.block"

    /**
     * Bluesky's public profile record. The AppView reads only its self-labels, and only for athletes, to honour `!no-unauthenticated`
     * (profile/signed-out-visibility); clients never write `app.bsky.*` records.
     */
    const val BSKY_ACTOR_PROFILE = "app.bsky.actor.profile"

    /**
     * Bluesky's public verification record, in the verifier's repo. The AppView indexes it only from operator-trusted outside verifiers
     * (identity/outside-verifications) and never writes one.
     */
    const val BSKY_GRAPH_VERIFICATION = "app.bsky.graph.verification"

    /** Bluesky's rich text facet, which a club thread's text uses for links and tags. Not ours: its features keep Bluesky's names. */
    const val BSKY_RICHTEXT_FACET = "app.bsky.richtext.facet"

    /**
     * The space type holding an athlete's permissioned data (`lexicons/.../space/athlete.json`). Not a record collection, so it's never
     * indexed; the local PDS resolves its declaration from the lexicon authority account (`docker/scripts/publish-lexicons.sh`).
     */
    const val SPACE_ATHLETE = AthleteSpaceType.NSID
    /** Procedure: an athlete tells the AppView one of their [SPACE_ATHLETE] spaces exists, so it syncs it. */
    const val SPACE_NOTIFY_SPACE = NotifySpace.NSID

    /**
     * A club's sports, home, cover and kind (clubs/club-records), written as the club in its [SPACE_CLUB] space and indexed only from
     * there, so it isn't in [indexedCollections].
     */
    const val CLUB_PROFILE = ClubProfileRecord.TYPE

    /**
     * A goal a club sets for its members (goals/club-goals), written as the club by its owners or admins in its [SPACE_CLUB] space and
     * indexed only from there, so it isn't in [indexedCollections].
     */
    const val CLUB_GOAL = ClubGoalRecord.TYPE
    const val PLACE_SEARCH_PLACES = SearchPlaces.NSID
    const val CLUB_GET_CLUB = GetClub.NSID
    const val CLUB_GET_CLUBS = GetClubs.NSID
    const val CLUB_GET_CLUB_VIEWS = GetClubViews.NSID
    const val CLUB_SEARCH_CLUBS = SearchClubs.NSID
    const val CLUB_GET_MEMBERS = GetMembers.NSID
    const val CLUB_GET_CLUB_FEED = GetClubFeed.NSID
    const val CLUB_GET_CLUB_STATS = GetClubStats.NSID
    const val CLUB_GET_CLUB_LEADERBOARD = GetClubLeaderboard.NSID
    const val CLUB_GET_CLUB_GOALS = GetClubGoals.NSID
    const val CLUB_GET_CLUB_GOAL = GetClubGoal.NSID
    const val CLUB_GET_CLUB_SPAN_TOTALS = GetClubSpanTotals.NSID
    /** Procedure: a club exists or changed, so the AppView syncs it and asks to join it as a reader. */
    const val CLUB_NOTIFY_CLUB = NotifyClub.NSID
    /** Space type: a club's own details beside its `org.atgrp.meta` ([CLUB_PROFILE]), key `self`. */
    const val SPACE_CLUB = ClubSpaceType.NSID

    /**
     * A thread in a club's discussions (clubs/club-discussions), written by a member into their copy of the club's [SPACE_CLUB_DISCUSSION]
     * space and indexed only from there, so it isn't in [indexedCollections].
     */
    const val CLUB_THREAD = ClubThreadRecord.TYPE

    /** A thread the club pinned, written as the club into its [SPACE_CLUB_DISCUSSION] space and indexed only from there. */
    const val CLUB_PIN = ClubPinRecord.TYPE

    /** Not a record or a query: the club views' definitions, named in a union member's `$type`. */
    const val CLUB_DEFS = "$NAMESPACE.club.defs"
    const val CLUB_GET_THREADS = GetThreads.NSID
    const val CLUB_GET_THREAD = GetThread.NSID

    /**
     * Space type: a club's discussions ([CLUB_THREAD], [FEED_COMMENT], [FEED_LIKE] and [CLUB_PIN]), key `self`. Created by the club;
     * members write into their own copies of it.
     */
    const val SPACE_CLUB_DISCUSSION = ClubDiscussionSpaceType.NSID

    /**
     * What a club event needs beyond the community calendar's event (clubs/club-events), written as the club into its [SPACE_CLUB_EVENTS]
     * space with the event's key and indexed only from there, so it isn't in [indexedCollections].
     */
    const val CLUB_EVENT_DETAILS = ClubEventDetailsRecord.TYPE

    /**
     * A member's pace group for their [CALENDAR_RSVP], in their copy of the club's [SPACE_CLUB_EVENTS] space and indexed only from there.
     */
    const val CLUB_RSVP_DETAILS = ClubRsvpDetailsRecord.TYPE
    const val CLUB_GET_EVENTS = GetEvents.NSID
    const val CLUB_GET_EVENT = GetEvent.NSID
    const val CLUB_GET_EVENT_ACTIVITIES = GetEventActivities.NSID
    const val CLUB_GET_COURSE_CROSSINGS = GetCourseCrossings.NSID
    const val CLUB_GET_RACE_BOARD = GetRaceBoard.NSID
    const val CLUB_GET_RACES = GetRaces.NSID
    const val CLUB_GET_UPCOMING_EVENTS = GetUpcomingEvents.NSID
    const val CLUB_GET_CALENDAR_FEED = GetCalendarFeed.NSID
    const val CLUB_RESET_CALENDAR_FEED = ResetCalendarFeed.NSID

    /**
     * Space type of a club's events space (clubs/club-events): the Lexicon Community's calendar space ([SPACE_CALENDAR_COLLECTION]), key
     * `self`, so other calendar apps find the club's events there. Besides the [CALENDAR_EVENT]s the club writes and members'
     * [CALENDAR_RSVP]s, it holds our [CLUB_EVENT_DETAILS] and the club's [LABEL_RECORD]s in the club's own copy and [CLUB_RSVP_DETAILS] in
     * members' copies: collections its declaration doesn't list, so every grant for it names the collections it writes. Created by the
     * club; never publicly readable.
     */
    const val SPACE_CLUB_EVENTS = CalendarCollectionSpaceType.NSID

    /**
     * What a trail organization says about trails it looks after (segments/trail-updates), written as the club into its [SPACE_CLUB_TRAILS]
     * space and indexed only from there, so it isn't in [indexedCollections].
     */
    const val CLUB_TRAIL_UPDATE = ClubTrailUpdateRecord.TYPE

    /**
     * An organization club's application to look after trails (clubs/trail-stewards), written as the club into its [SPACE_CLUB] space and
     * indexed only from there.
     */
    const val CLUB_STEWARDSHIP_APPLICATION = ClubStewardshipApplicationRecord.TYPE

    /** Space type: an organization club's trail updates ([CLUB_TRAIL_UPDATE]), key `self`. Created by the club; anyone may read it. */
    const val SPACE_CLUB_TRAILS = ClubTrailsSpaceType.NSID
    const val CLUB_GET_CLUB_TRAILS = GetClubTrails.NSID

    /*
     * The Lexicon Community calendar (`community.lexicon.*`, mirrored in `lexicon/community`), which club events are written in. Not ours:
     * they keep their own names whatever NAMESPACE becomes, and they're indexed only from club events spaces, never the firehose.
     */
    const val CALENDAR_EVENT = "community.lexicon.calendar.event"
    const val CALENDAR_RSVP = "community.lexicon.calendar.rsvp"

    /** Space type: the Lexicon Community's calendar space, key `any`, declaring [CALENDAR_EVENT] and [CALENDAR_RSVP]. */
    const val SPACE_CALENDAR_COLLECTION = CalendarCollectionSpaceType.NSID
    const val LOCATION_ADDRESS = "community.lexicon.location.address"
    const val LOCATION_FSQ = "community.lexicon.location.fsq"
    const val LOCATION_GEO = "community.lexicon.location.geo"
    const val LOCATION_HTHREE = "community.lexicon.location.hthree"

    /*
     * Atmosphere Groups (`org.atgrp.*`, mirrored in `lexicon/atgrp`), which clubs are built on. Not ours: they keep the spec's names
     * whatever NAMESPACE becomes.
     */
    const val ATGRP_ABOUT = "org.atgrp.about"
    const val ATGRP_CONFIG = "org.atgrp.config"
    /** An empty record in a group's public repo while its meta space is `publicRead`: how the AppView finds clubs on Jetstream. */
    const val ATGRP_DECLARATION = "org.atgrp.declaration"
    const val ATGRP_MEMBERSHIP = "org.atgrp.membership"
    const val ATGRP_CONFIRMATION = "org.atgrp.confirmation"
    const val ATGRP_ROLE = "org.atgrp.role"
    const val ATGRP_RULE = "org.atgrp.rule"
    /** The host's index of a group's spaces, in its members space. */
    const val ATGRP_SPACE = "org.atgrp.space"
    const val ATGRP_INVITE = "org.atgrp.invite"
    /** Space type: a group's `about` and `config` (key `self`). */
    const val ATGRP_META = MetaSpaceType.NSID
    /** Space type: a group's roles, memberships, confirmations, rules and space index (key `self`). */
    const val ATGRP_MEMBERS = MembersSpaceType.NSID
    /** Space type: a person's invites from groups, under their own DID (key `self`). */
    const val ATGRP_INBOX = InboxSpaceType.NSID
    const val ATGRP_REQUEST_JOIN = "org.atgrp.requestJoin"
    const val ATGRP_CANCEL_JOIN_REQUEST = "org.atgrp.cancelJoinRequest"
    const val ATGRP_LEAVE_GROUP = "org.atgrp.leaveGroup"

    /** group-host's own delete (not in the `org.atgrp` spec), which its console uses (`atgrp.DeleteGroup`). */
    const val ATGRP_DELETE_GROUP = "org.atgrp.internal.deleteGroup"

    /** group-host's own check that an address under its handle domain is free for a new group (`atgrp.CheckAddress`). */
    const val ATGRP_CHECK_ADDRESS = "org.atgrp.internal.checkAddress"

    /** group-host's own: whether a domain handle points at a group yet (`atgrp.CheckGroupHandle`; clubs/trail-stewards). */
    const val ATGRP_CHECK_GROUP_HANDLE = "org.atgrp.internal.checkGroupHandle"

    /** group-host's own: changes a group's handle to one that points at it (`atgrp.UpdateGroupHandle`; clubs/trail-stewards). */
    const val ATGRP_UPDATE_GROUP_HANDLE = "org.atgrp.internal.updateGroupHandle"

    /** group-host's own (0.10.0): redeem an invite code to become one of the founders it starts groups for (`atgrp.RedeemInviteCode`). */
    const val ATGRP_REDEEM_INVITE_CODE = "org.atgrp.internal.redeemInviteCode"

    /** group-host's own: a group space's records, for a signed-in caller its policy lets read (`atgrp.ListSpaceRecords`). */
    const val ATGRP_LIST_SPACE_RECORDS = "org.atgrp.internal.listSpaceRecords"
    const val ATGRP_LIST_JOIN_REQUESTS = "org.atgrp.listJoinRequests"
    const val ATGRP_DENY_JOIN_REQUEST = "org.atgrp.denyJoinRequest"
    const val ATGRP_AUTH_PARTICIPATE = "org.atgrp.authParticipate"
    const val ATGRP_AUTH_MANAGE_BASIC = "org.atgrp.authManageBasic"
    const val ATGRP_AUTH_MANAGE_MEMBERS = "org.atgrp.authManageMembers"
    const val ATGRP_AUTH_MODERATE = "org.atgrp.authModerate"
    const val ATGRP_AUTH_MANAGE_ADMIN = "org.atgrp.authManageAdmin"

    /** A group's label values and the report reasons it accepts, in its members space (key `self`). */
    const val ATGRP_LABELER = "org.atgrp.labeler"
    /** The moderation methods a group's host serves (`atgrp/AtgrpMod.kt`), copied from group-host 0.10.0. */
    const val ATGRP_MOD_SUBMIT_REPORT = "org.atgrp.mod.submitReport"
    const val ATGRP_MOD_QUERY_SUBJECTS = "org.atgrp.mod.querySubjects"
    const val ATGRP_MOD_QUERY_SUBJECT_HISTORY = "org.atgrp.mod.querySubjectHistory"
    const val ATGRP_MOD_UPDATE_SUBJECT = "org.atgrp.mod.updateSubject"
    const val ATGRP_MOD_SUBMIT_APPEAL = "org.atgrp.mod.submitAppeal"
    const val ATGRP_MOD_QUERY_SELF_HISTORY = "org.atgrp.mod.querySelfHistory"
    const val ATGRP_MOD_DEFS = "org.atgrp.mod.defs"

    /*
     * for-my.space (`space.for-my.*`, mirrored in `lexicon/formy`), the app-neutral activity record other atproto fitness apps write. Not
     * ours: it keeps its own names whatever NAMESPACE becomes.
     */
    /**
     * Another app's activity in an athlete's repo (feed/formy-activities), indexed from the firehose for athletes with an [ACTOR_PROFILE]
     * and shown read-only; a copy in a space is ignored. The AppView never writes it.
     */
    const val FORMY_ACTIVITY = FormyActivityRecord.TYPE

    /** A label written as a record in a space (atproto Spaces): how a club moderates its own spaces (clubs/club-moderation). */
    const val LABEL_RECORD = "com.atproto.label.record"

    /** Record collections the AppView indexes (used as the Jetstream `wantedCollections` filter). */
    val indexedCollections =
        listOf(
            ACTOR_PROFILE,
            ACTOR_ORGANIZATION,
            ACTOR_VOUCH,
            FEED_ACTIVITY,
            FEED_ACTIVITY_DETAILS,
            FEED_ACTIVITY_STREAMS,
            FEED_ACTIVITY_ZONES,
            FEED_LIKE,
            FEED_COMMENT,
            FEED_COMMENT_HIDE,
            FEED_POST,
            FEED_REPOST,
            FEED_SEGMENT,
            FEED_SEGMENT_NAME_PROPOSAL,
            FEED_TRAIL_DETAIL_SUGGESTION,
            FEED_TRAIL_REPORT,
            FEED_SITE_REPORT,
            FEED_SITE,
            FEED_ROUTE,
            FEED_DIVE_SITE,
            FEED_PATH,
            GEAR_ITEM,
            GOAL_GOAL,
            GRAPH_FOLLOW,
            GRAPH_FOLLOW_APPROVAL,
            BSKY_GRAPH_BLOCK,
            BSKY_GRAPH_VERIFICATION,
            BSKY_ACTOR_PROFILE,
            ATGRP_DECLARATION,
            FORMY_ACTIVITY,
        )
}
