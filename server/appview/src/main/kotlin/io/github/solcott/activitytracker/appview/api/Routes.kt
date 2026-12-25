@file:Suppress("TooManyFunctions") // A route group per area of the API, and the plumbing they share.

package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.AppViewConfig
import io.github.solcott.activitytracker.appview.auth.AppViewSigningKey
import io.github.solcott.activitytracker.appview.auth.AuthException
import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.github.solcott.activitytracker.appview.index.ClubSpaceTypes
import io.github.solcott.activitytracker.appview.moderation.ModeratorSubjects
import io.github.solcott.activitytracker.appview.net.FormyClients
import io.github.solcott.activitytracker.appview.ops.Readiness
import io.github.solcott.activitytracker.appview.places.PlaceSearchViews
import io.github.solcott.activitytracker.appview.segments.AmenityStore
import io.github.solcott.activitytracker.appview.segments.BoundaryCandidateStore
import io.github.solcott.activitytracker.appview.sync.ClubDiscovery
import io.github.solcott.activitytracker.appview.sync.SpaceSyncer
import io.github.solcott.activitytracker.appview.sync.SyncRegistrations
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.ClientFeatures
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.NoOutput
import io.github.solcott.activitytracker.lexicon.XrpcErrorBody
import io.github.solcott.activitytracker.lexicon.XrpcParams
import io.github.solcott.activitytracker.lexicon.XrpcProcedure
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.CheckDiveSite
import io.github.solcott.activitytracker.lexicon.app.CheckDiveSites
import io.github.solcott.activitytracker.lexicon.app.CheckName
import io.github.solcott.activitytracker.lexicon.app.CheckRoute
import io.github.solcott.activitytracker.lexicon.app.CheckRoutes
import io.github.solcott.activitytracker.lexicon.app.CheckSegment
import io.github.solcott.activitytracker.lexicon.app.CheckSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.CheckSite
import io.github.solcott.activitytracker.lexicon.app.CheckSites
import io.github.solcott.activitytracker.lexicon.app.FinishAmenities
import io.github.solcott.activitytracker.lexicon.app.FinishBoundaries
import io.github.solcott.activitytracker.lexicon.app.FinishSegmentCandidates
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
import io.github.solcott.activitytracker.lexicon.app.GetBlueskyMatches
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
import io.github.solcott.activitytracker.lexicon.app.GetInboxes
import io.github.solcott.activitytracker.lexicon.app.GetLikes
import io.github.solcott.activitytracker.lexicon.app.GetMarkPreview
import io.github.solcott.activitytracker.lexicon.app.GetMembers
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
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
import io.github.solcott.activitytracker.lexicon.app.GetUnreadCount
import io.github.solcott.activitytracker.lexicon.app.GetUpcomingEvents
import io.github.solcott.activitytracker.lexicon.app.GetVouched
import io.github.solcott.activitytracker.lexicon.app.ListNotifications
import io.github.solcott.activitytracker.lexicon.app.NotifyClub
import io.github.solcott.activitytracker.lexicon.app.NotifyInbox
import io.github.solcott.activitytracker.lexicon.app.NotifySpace
import io.github.solcott.activitytracker.lexicon.app.PutAmenities
import io.github.solcott.activitytracker.lexicon.app.PutBoundaries
import io.github.solcott.activitytracker.lexicon.app.PutSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.ResetCalendarFeed
import io.github.solcott.activitytracker.lexicon.app.SearchActors
import io.github.solcott.activitytracker.lexicon.app.SearchActorsTypeahead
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
import io.github.solcott.activitytracker.lexicon.atproto.ManagedSpace
import io.github.solcott.activitytracker.lexicon.atproto.Space
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUpdate
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.util.toMap
import io.ktor.utils.io.readBuffer
import kotlinx.io.readByteArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

@Suppress("LongParameterList") // One view per area of the API.
fun Route.xrpcRoutes(
    views: Views,
    graph: GraphViews,
    search: ActorSearch,
    typeahead: ActorTypeahead,
    streams: ActivityStreamsViews,
    invites: InviteViews,
    spaceAccess: SpaceAccess,
    verifier: ServiceAuthVerifier,
    managingAppVerifier: ServiceAuthVerifier,
) {
    xrpcFeatureQuery(GetTimeline.method, verifier) { params, viewer, features -> views.timeline(requireViewer(viewer), params, features) }
    xrpcFeatureQuery(GetAuthorActivities.method, verifier) { params, viewer, features -> views.authorActivities(viewer, params, features) }
    xrpcQuery(GetAuthorPosts.method, verifier) { params, viewer -> views.authorPosts(viewer, params) }
    xrpcQuery(GetPost.method, verifier) { params, viewer -> views.post(viewer, params) }
    xrpcQuery(GetAuthorActivitiesByStart.method, verifier) { params, viewer -> views.authorActivitiesByStart(viewer, params) }
    xrpcQuery(GetImportBatch.method, verifier) { params, viewer -> views.importBatch(viewer, params) }
    xrpcFeatureQuery(GetActivity.method, verifier) { params, viewer, features -> views.activity(viewer, params, features) }
    xrpcQuery(GetActivityStreams.method, verifier) { params, viewer -> streams.streams(viewer, params) }
    xrpcViewerQuery(GetActivityInvites.method, verifier) { params, viewer -> invites.invites(viewer, params) }
    // feed/formy-adoption: only the athlete's own list.
    xrpcViewerQuery(GetSharedCoreDeletes.method, verifier) { _, viewer -> views.sharedCoreDeletes(viewer) }
    xrpcViewerQuery(GetActivityInvite.method, verifier) { params, viewer -> invites.invite(viewer, params) }
    xrpcViewerQuery(GetActivityInvitees.method, verifier) { params, viewer -> invites.invitees(viewer, params) }
    xrpcQuery(GetLikes.method, verifier) { params, viewer -> views.likes(viewer, params) }
    xrpcQuery(GetReposts.method, verifier) { params, viewer -> views.reposts(viewer, params) }
    xrpcQuery(GetQuotes.method, verifier) { params, viewer -> views.quotes(viewer, params) }
    xrpcQuery(GetComments.method, verifier) { params, viewer -> views.comments(viewer, params) }
    xrpcQuery(GetProfile.method, verifier) { params, viewer -> views.profile(viewer, params.actor) }
    xrpcQuery(GetGear.method, verifier) { params, viewer -> views.gear(viewer, params) }
    xrpcQuery(GetActorGear.method, verifier) { params, viewer -> views.actorGear(viewer, params) }
    xrpcQuery(GetGearActivities.method, verifier) { params, viewer -> views.gearActivities(viewer, params) }
    xrpcQuery(GetSiteVisits.method, verifier) { params, viewer -> views.siteVisits(viewer, params) }
    xrpcQuery(GetDiveSiteDives.method, verifier) { params, viewer -> views.diveSiteDives(viewer, params) }
    xrpcViewerQuery(SearchActors.method, verifier) { params, viewer -> search.search(viewer, params) }
    xrpcViewerQuery(CheckName.method, verifier) { params, viewer -> search.checkName(viewer, params) }
    xrpcViewerQuery(GetBlueskyMatches.method, verifier) { params, viewer -> search.blueskyMatches(viewer, params) }
    // Answered as to a signed-out caller whoever asks (auth/handle-typeahead).
    xrpcQuery(SearchActorsTypeahead.method, verifier) { params, _ -> typeahead.suggest(params) }
    xrpcQuery(GetFollowers.method, verifier) { params, viewer -> graph.followers(viewer, params) }
    xrpcQuery(GetFollows.method, verifier) { params, viewer -> graph.follows(viewer, params) }
    xrpcViewerQuery(GetFollowRequests.method, verifier) { params, viewer -> graph.followRequests(viewer, params) }
    xrpcViewerQuery(GetBlocks.method, verifier) { params, viewer -> graph.blocks(viewer, params) }
    xrpcViewerQuery(GetMutes.method, verifier) { params, viewer -> graph.mutes(viewer, params) }
    // The managing-app callout from an athlete's PDS, whose token is addressed to the managing app rather than the AppView.
    xrpcViewerQuery(ManagedSpace.CheckAccess.method, managingAppVerifier) { params, issuer -> spaceAccess.check(issuer, params) }
}

/** Clubs ([ClubViews], clubs/club-page, clubs/club-search). */
@Suppress("LongParameterList") // One view per part of a club: its page, stats, discussions and events.
fun Route.clubRoutes(
    clubs: ClubViews,
    stats: ClubStatsViews,
    views: Views,
    discussions: ClubDiscussionViews,
    events: ClubEventViews,
    verifier: ServiceAuthVerifier,
    stewards: TrailStewardViews? = null,
    clubGoals: ClubGoalViews? = null,
) {
    xrpcQuery(GetClub.method, verifier) { params, viewer -> clubs.club(viewer, params) }
    if (clubGoals != null) {
        xrpcViewerQuery(GetClubGoals.method, verifier) { params, viewer -> clubGoals.goals(viewer, params) }
        xrpcViewerQuery(GetClubGoal.method, verifier) { params, viewer -> clubGoals.goal(viewer, params) }
    }
    if (stewards != null) xrpcQuery(GetClubTrails.method, verifier) { params, viewer -> stewards.clubTrails(viewer, params) }
    if (stewards != null) {
        xrpcQuery(GetCourseCrossings.method, verifier) { params, viewer -> stewards.courseCrossings(viewer, params) }
    }
    xrpcViewerQuery(GetClubs.method, verifier) { params, viewer -> clubs.clubs(viewer, params) }
    xrpcViewerQuery(GetClubViews.method, verifier) { params, viewer -> clubs.named(viewer, params) }
    xrpcQuery(SearchClubs.method, verifier) { params, viewer -> clubs.search(viewer, params) }
    xrpcQuery(GetMembers.method, verifier) { params, viewer -> clubs.members(viewer, params) }
    // Who among athletes a manager is inviting can receive an invite, from each athlete's own announcement (clubs/club-invites).
    xrpcViewerQuery(GetInboxes.method, verifier) { params, viewer -> clubs.inboxes(viewer, params) }
    // An athlete says they have an invite inbox (clubs/club-records): only the fact is kept, and the inbox is never synced.
    xrpcProcedure(NotifyInbox.method, verifier) { input, caller ->
        clubs.inboxNotified(input.space, caller)
        NoOutput
    }
    xrpcViewerQuery(GetClubFeed.method, verifier) { params, viewer ->
        views.clubFeed(viewer, params) { with(clubs) { feedAuthors(params.club, viewer) } }
    }
    xrpcViewerQuery(GetClubStats.method, verifier) { params, viewer -> stats.stats(viewer, params) }
    xrpcViewerQuery(GetClubLeaderboard.method, verifier) { params, viewer -> stats.leaderboard(viewer, params) }
    xrpcViewerQuery(GetClubSpanTotals.method, verifier) { params, viewer -> stats.spanTotals(viewer, params) }
    xrpcViewerQuery(GetThreads.method, verifier) { params, viewer -> discussions.threads(viewer, params) }
    xrpcViewerQuery(GetThread.method, verifier) { params, viewer -> discussions.thread(viewer, params) }
    xrpcViewerQuery(GetEvents.method, verifier) { params, viewer -> events.events(viewer, params) }
    xrpcViewerQuery(GetEvent.method, verifier) { params, viewer -> events.event(viewer, params) }
    xrpcViewerQuery(GetEventActivities.method, verifier) { params, viewer -> events.eventActivities(viewer, params) }
    xrpcViewerQuery(GetRaceBoard.method, verifier) { params, viewer -> events.raceBoard(viewer, params) }
    xrpcViewerQuery(GetRaces.method, verifier) { params, viewer -> events.races(viewer, params) }
    xrpcViewerQuery(GetUpcomingEvents.method, verifier) { params, viewer -> events.upcoming(viewer, params) }
    xrpcProcedure(GetCalendarFeed.method, verifier) { input, caller -> events.calendarFeed(caller, input, reset = false) }
    xrpcProcedure(ResetCalendarFeed.method, verifier) { input, caller ->
        ResetCalendarFeed.Output(url = events.calendarFeed(caller, GetCalendarFeed.Input(input.club), reset = true).url)
    }
    // A club's calendar feed (clubs/club-events): calendar apps send no service auth, so a Public club's is open and a member's carries
    // their token; anything else is a plain 404, so a feed can't be told from a club that has none.
    get("/club/{did}/events.ics") {
        val ics = events.ics(call.parameters["did"].orEmpty(), call.request.queryParameters["t"])
        if (ics == null) call.respond(HttpStatusCode.NotFound) else call.respondText(ics, ContentType.parse("text/calendar; charset=utf-8"))
    }
}

/** Athletes' goals with their progress counted for the caller ([GoalViews], goals/goal-progress). */
fun Route.goalRoutes(goals: GoalViews, verifier: ServiceAuthVerifier) {
    xrpcViewerQuery(GetGoals.method, verifier) { params, viewer -> goals.goals(viewer, params) }
    xrpcViewerQuery(GetGoal.method, verifier) { params, viewer -> goals.goal(viewer, params) }
    xrpcViewerQuery(GetGoalHistoryPreview.method, verifier) { params, viewer -> goals.historyPreview(viewer, params) }
    xrpcViewerQuery(GetMarkPreview.method, verifier) { params, viewer -> goals.markPreview(viewer, params) }
}

/** Places by name for a club's home ([PlaceSearchViews], design D10), asked of the AppView's geocoder for the caller. */
fun Route.placeRoutes(places: PlaceSearchViews, verifier: ServiceAuthVerifier) {
    xrpcViewerQuery(SearchPlaces.method, verifier) { params, viewer -> places.places(viewer, params) }
}

/** Segments and the efforts on them ([SegmentViews]). */
fun Route.segmentRoutes(segments: SegmentViews, verifier: ServiceAuthVerifier) {
    xrpcQuery(GetSegment.method, verifier) { params, viewer -> segments.segment(viewer, params) }
    xrpcQuery(SearchSegments.method, verifier) { params, viewer -> segments.search(viewer, params) }
    xrpcQuery(SearchSegmentNames.method, verifier) { params, viewer -> segments.searchNames(viewer, params) }
    xrpcQuery(GetPath.method, verifier) { params, viewer -> segments.path(viewer, params) }
    xrpcQuery(GetPaths.method, verifier) { params, viewer -> segments.paths(viewer, params) }
    xrpcQuery(SearchPathNames.method, verifier) { params, viewer -> segments.searchPathNames(viewer, params) }
    xrpcQuery(GetActivitySegments.method, verifier) { params, viewer -> segments.activitySegments(viewer, params) }
    xrpcQuery(GetSegmentEfforts.method, verifier) { params, viewer -> segments.segmentEfforts(viewer, params) }
    xrpcQuery(GetSegmentLeaderboard.method, verifier) { params, viewer -> segments.leaderboard(viewer, params) }
    xrpcQuery(GetSegmentMayors.method, verifier) { params, viewer -> segments.mayors(viewer, params) }
    xrpcQuery(GetTrailReports.method, verifier) { params, viewer -> segments.trailReports(viewer, params) }
    xrpcQuery(GetTrailPhotos.method, verifier) { params, viewer -> segments.trailPhotos(viewer, params) }
    xrpcQuery(GetPathConditions.method, verifier) { params, viewer -> segments.pathConditions(viewer, params) }
    xrpcProcedure(CheckSegment.method, verifier) { input, caller -> segments.check(caller, input) }
}

/**
 * Sites and what's derived from their visits ([SiteViews]; the sites capabilities). `checkSite` and the importer's `checkSites` write
 * nothing. The dive-named queries are aliases released apps and importers still call, for sites of kind dive (sites/site-moves).
 */
fun Route.siteRoutes(sites: SiteViews, verifier: ServiceAuthVerifier) {
    xrpcQuery(GetSite.method, verifier) { params, viewer -> sites.site(viewer, params) }
    xrpcQuery(SearchSites.method, verifier) { params, viewer -> sites.search(viewer, params) }
    xrpcQuery(SearchSiteNames.method, verifier) { params, viewer -> sites.searchNames(viewer, params) }
    xrpcQuery(GetSiteConditions.method, verifier) { params, viewer -> sites.conditions(viewer, params) }
    xrpcQuery(GetSiteRegulars.method, verifier) { params, viewer -> sites.regulars(viewer, params) }
    xrpcViewerQuery(GetActivityCrags.method, verifier) { params, viewer -> sites.activityCrags(viewer, params) }
    xrpcViewerQuery(GetActivityVenues.method, verifier) { params, viewer -> sites.activityVenues(viewer, params) }
    xrpcQuery(GetSiteReports.method, verifier) { params, viewer -> sites.siteReports(viewer, params) }
    xrpcProcedure(CheckSite.method, verifier) { input, caller -> sites.check(caller, input) }
    xrpcProcedure(CheckSites.method, verifier) { input, caller -> sites.checkImported(caller, input) }
    xrpcQuery(GetDiveSite.method, verifier) { params, viewer -> sites.diveSite(viewer, params) }
    xrpcQuery(SearchDiveSites.method, verifier) { params, viewer -> sites.searchDive(viewer, params) }
    xrpcQuery(SearchDiveSiteNames.method, verifier) { params, viewer -> sites.searchDiveNames(viewer, params) }
    xrpcQuery(GetDiveSiteConditions.method, verifier) { params, viewer -> sites.diveConditions(viewer, params) }
    xrpcQuery(GetDiveSiteRegulars.method, verifier) { params, viewer -> sites.diveRegulars(viewer, params) }
    xrpcProcedure(CheckDiveSite.method, verifier) { input, caller -> sites.checkDive(caller, input) }
    xrpcProcedure(CheckDiveSites.method, verifier) { input, caller -> sites.checkImportedDive(caller, input) }
}

/** The requesting athlete's own Inbox (graph/inbox-updates). `seenAt` is read and dropped: the call log keeps paths alone. */
fun Route.inboxRoutes(inbox: Inbox, verifier: ServiceAuthVerifier) {
    // Both by the same features, so the count never tells of an item the client's list leaves out.
    xrpcFeatureQuery(ListNotifications.method, verifier) { params, viewer, features ->
        inbox.list(requireViewer(viewer), params, features)
    }
    xrpcFeatureQuery(GetUnreadCount.method, verifier) { params, viewer, features ->
        inbox.count(requireViewer(viewer), params, features)
    }
}

/** What an @ suggests in a text (feed/mentions); signed-in only. */
fun Route.mentionRoutes(mentions: MentionSuggestions, verifier: ServiceAuthVerifier) {
    xrpcViewerQuery(GetMentionSuggestions.method, verifier) { params, viewer -> mentions.suggest(viewer, params) }
}

/**
 * Climbing routes and what's derived from the ticks a viewer may see ([RouteViews]; climbing/route-records, climbing/route-ticks).
 * `checkRoute` (signed-in only) and the importer's `checkRoutes` write nothing.
 */
fun Route.routeRoutes(routes: RouteViews, verifier: ServiceAuthVerifier) {
    xrpcQuery(GetRoute.method, verifier) { params, viewer -> routes.route(viewer, params) }
    xrpcQuery(GetCragRoutes.method, verifier) { params, viewer -> routes.cragRoutes(viewer, params) }
    xrpcQuery(SearchRoutes.method, verifier) { params, viewer -> routes.search(viewer, params) }
    xrpcQuery(GetRouteAscents.method, verifier) { params, viewer -> routes.ascents(viewer, params) }
    xrpcQuery(GetPyramid.method, verifier) { params, viewer -> routes.pyramid(viewer, params) }
    xrpcProcedure(CheckRoute.method, verifier) { input, caller -> routes.check(caller, input) }
    xrpcProcedure(CheckRoutes.method, verifier) { input, caller -> routes.checkImported(caller, input) }
}

/**
 * The segment importer's candidate calls ([SegmentCandidateViews]; segments/segment-candidates): service auth from the configured importer
 * only. `put` and `finish` write to the AppView's own staging tables, never to a repo or space; `check` writes nothing.
 */
fun Route.segmentCandidateRoutes(candidates: SegmentCandidateViews, verifier: ServiceAuthVerifier) {
    xrpcProcedure(PutSegmentCandidates.method, verifier) { input, caller -> candidates.put(caller, input) }
    xrpcProcedure(FinishSegmentCandidates.method, verifier) { input, caller -> candidates.finish(caller, input) }
    xrpcViewerQuery(GetRiddenSegmentCandidates.method, verifier) { params, viewer -> candidates.ridden(viewer, params) }
    xrpcViewerQuery(GetSegmentLines.method, verifier) { params, viewer -> candidates.segmentLines(viewer, params) }
    xrpcProcedure(CheckSegmentCandidates.method, verifier) { input, caller -> candidates.check(caller, input) }
    xrpcViewerQuery(GetHandoffs.method, verifier) { params, viewer -> candidates.handoffs(viewer, params) }
}

/**
 * The segment importer's boundary calls ([BoundaryCandidateStore]; clubs/organization-accounts): service auth from the configured importer
 * only, writing the AppView's own staging table of public jurisdiction boundaries for the admin site's picker.
 */
fun Route.boundaryCandidateRoutes(boundaries: BoundaryCandidateStore, verifier: ServiceAuthVerifier) {
    xrpcProcedure(PutBoundaries.method, verifier) { input, caller -> boundaries.put(caller, input) }
    xrpcProcedure(FinishBoundaries.method, verifier) { input, caller -> boundaries.finish(caller, input) }
}

/**
 * OpenStreetMap amenities (places/amenities): the segment importer's `putAmenities`/`finishAmenities` ([AmenityStore]; service auth from
 * the configured importer only, writing the AppView's own reference table), and the two queries ([AmenityViews]), open signed out like
 * `getPath`: a place's amenities to whoever may see the place, and a small box's for map browse.
 */
fun Route.amenityRoutes(store: AmenityStore, views: AmenityViews, verifier: ServiceAuthVerifier) {
    xrpcProcedure(PutAmenities.method, verifier) { input, caller -> store.put(caller, input) }
    xrpcProcedure(FinishAmenities.method, verifier) { input, caller -> store.finish(caller, input) }
    xrpcQuery(GetPlaceAmenities.method, verifier) { params, viewer -> views.placeAmenities(viewer, params) }
    xrpcQuery(SearchAmenities.method, verifier) { params, _ -> views.search(params) }
}

/**
 * Athletes' tier spaces, which the AppView syncs as a member ([SpaceSyncer] and its [SyncRegistrations]; both null when no signing key is
 * configured, and then nothing is joined):
 * - `notifySpace`: an athlete announces one of their tier spaces, with service auth for the AppView;
 * - `confirmRegistration`: before registering the AppView for a space's updates, the authority's PDS asks it to echo a challenge for the
 *   token its `authorizeSpaceSync` carried;
 * - `notifySpaceUpdate`: the authority's PDS says the space changed. Neither carries service auth: the token, which the AppView issued for
 *   that space alone, is what authenticates them, and any other is refused with a 400 (also how a syncer unregisters, by refusing an expiry
 *   notice). A write by the authority, a removal, a lapsed registration or a deletion notice makes the space due; only the sync's own
 *   `SpaceDeleted` answer drops it.
 */
fun Route.spaceSyncRoutes(
    syncer: SpaceSyncer?,
    registrations: SyncRegistrations?,
    verifier: ServiceAuthVerifier,
    clubs: ClubDiscovery? = null,
) {
    xrpcProcedure(NotifySpace.method, verifier) { input, caller ->
        syncer?.announce(announced(input.space, caller))
        JsonObject(emptyMap())
    }
    // Any athlete may name a club they made, joined or opened; one that isn't a group is ignored (clubs/club-records). Only the club itself
    // has the AppView ask to join again.
    xrpcProcedure(NotifyClub.method, verifier) { input, caller ->
        clubs?.notified(input.club, caller, join = input.join == true)
        JsonObject(emptyMap())
    }
    unauthenticatedProcedure(Space.ConfirmRegistration.method) { input ->
        requireIssued(registrations, input.space, input.token)
        Space.ConfirmRegistration.Output(input.challenge)
    }
    unauthenticatedProcedure(Space.NotifySpaceUpdate.method) { input ->
        requireIssued(registrations, input.space, input.token)
        val space = input.space
        when (val update = input.update) {
            // Only the authority writes to an athlete's space; another repo's update has nothing for the AppView. A club's members space
            // also holds its members' confirmations, which a sync reads from the writer set.
            is SpaceUpdate.RepoWrite,
            is SpaceUpdate.RepoRemoved ->
                if (writer(update) == space.authority || ClubSpaceTypes.isClubSpace(space)) syncer?.notified(space)
            is SpaceUpdate.SpaceDeleted,
            is SpaceUpdate.RegistrationExpired -> syncer?.notified(space, reauthorize = true)
            is SpaceUpdate.Unknown -> Unit
        }
        JsonObject(emptyMap())
    }
}

private fun writer(update: SpaceUpdate): Did? =
    when (update) {
        is SpaceUpdate.RepoWrite -> update.repo
        is SpaceUpdate.RepoRemoved -> update.repo
        else -> null
    }

/** A call back from a space host is answered only with the token this AppView registered for [space]. */
private suspend fun requireIssued(registrations: SyncRegistrations?, space: SpaceUri, token: String) {
    if (registrations?.issued(space, token) != true) {
        throw XrpcError(HttpStatusCode.BadRequest.value, "InvalidToken", "Not a registration of this AppView for $space")
    }
}

/** [space], if [caller] may announce it: it must be one of their own athlete tier or interactions spaces. */
private fun announced(space: SpaceUri, caller: Did): SpaceUri {
    val error =
        when {
            space.authority != caller -> NotifySpace.NOT_SPACE_AUTHORITY to "Not your space: $space"
            !SpaceSyncer.isSyncable(space) -> NotifySpace.UNSUPPORTED_SPACE to "Not a syncable athlete space: $space"
            else -> null
        }
    if (error != null) throw XrpcError(HttpStatusCode.BadRequest.value, error.first, error.second)
    return space
}

/** The authenticated caller, for queries that need one. */
private fun requireViewer(viewer: Did?): Did = viewer ?: throw AuthException("Authentication required")

/** Serves a typed query. Auth is optional here; handlers that need a viewer throw [AuthException]. */
private fun <P, O> Route.xrpcQuery(
    method: XrpcQuery<P, O>,
    verifier: ServiceAuthVerifier,
    handler: suspend (params: P, viewer: Did?) -> O,
) = xrpcFeatureQuery(method, verifier) { params, viewer, _ -> handler(params, viewer) }

/** [xrpcQuery] for a query whose answer depends on what the client can show: the features its [ClientFeatures.HEADER] names. */
private fun <P, O> Route.xrpcFeatureQuery(
    method: XrpcQuery<P, O>,
    verifier: ServiceAuthVerifier,
    handler: suspend (params: P, viewer: Did?, features: Set<String>) -> O,
) {
    get("/xrpc/${method.nsid}") {
        val params = runCatching {
            XrpcParams.decode(method.params, call.request.queryParameters.toMap())
        }
            .getOrElse { e ->
                throw XrpcError(HttpStatusCode.BadRequest.value, "InvalidRequest", e.message ?: "Invalid parameters", cause = e)
            }
        val viewer = call.viewer(verifier, method.nsid)
        val features = ClientFeatures.parse(call.request.headers[ClientFeatures.HEADER])
        call.respondText(
            AtJson.encodeToString(method.output, handler(params, viewer, features)),
            ContentType.Application.Json,
        )
    }
}

/** Serves a typed query that needs a viewer, refusing a call without one with [AuthException] once its params decode. */
private fun <P, O> Route.xrpcViewerQuery(
    method: XrpcQuery<P, O>,
    verifier: ServiceAuthVerifier,
    handler: suspend (params: P, viewer: Did) -> O,
) = xrpcQuery(method, verifier) { params, viewer -> handler(params, requireViewer(viewer)) }

/** The moderator routes (`moderation/private-subjects`); each needs service auth. */
fun Route.moderationRoutes(moderators: ModeratorSubjects, verifier: ServiceAuthVerifier) {
    xrpcViewerQuery(GetSubject.method, verifier) { params, viewer -> moderators.subject(viewer, params.uri) }
    xrpcViewerQuery(GetModerationRole.method, verifier) { _, viewer -> moderators.role(viewer) }
}

/**
 * Serves a typed procedure, decoding its JSON input. Every procedure needs a caller, so one without is refused before its body is read, and
 * a body over [MAX_PROCEDURE_BODY_BYTES] (far past the importer's largest batch) is refused unread past the limit.
 */
private fun <I, O> Route.xrpcProcedure(
    method: XrpcProcedure<I, O>,
    verifier: ServiceAuthVerifier,
    handler: suspend (input: I, caller: Did) -> O,
) {
    post("/xrpc/${method.nsid}") {
        val caller = requireViewer(call.viewer(verifier, method.nsid))
        val input = call.procedureInput(method)
        call.respondText(AtJson.encodeToString(method.output, handler(input, caller)), ContentType.Application.Json)
    }
}

/**
 * Serves a procedure that carries no service auth, as a space host's calls to a syncer don't: the handler authenticates the input itself.
 */
private fun <I, O> Route.unauthenticatedProcedure(method: XrpcProcedure<I, O>, handler: suspend (input: I) -> O) {
    post("/xrpc/${method.nsid}") {
        val input = call.procedureInput(method)
        call.respondText(AtJson.encodeToString(method.output, handler(input)), ContentType.Application.Json)
    }
}

/** A procedure's input, refused when it's too large or doesn't decode. */
private suspend fun <I> ApplicationCall.procedureInput(method: XrpcProcedure<I, *>): I {
    val bytes = receiveChannel().readBuffer(MAX_PROCEDURE_BODY_BYTES + 1).readByteArray()
    if (bytes.size > MAX_PROCEDURE_BODY_BYTES) {
        throw XrpcError(HttpStatusCode.PayloadTooLarge.value, "PayloadTooLarge", "The input is too large")
    }
    return runCatching { AtJson.decodeFromString(method.input, bytes.decodeToString()) }
        .getOrElse { e -> throw XrpcError(HttpStatusCode.BadRequest.value, "InvalidRequest", e.message ?: "Invalid input", cause = e) }
}

private suspend fun ApplicationCall.viewer(verifier: ServiceAuthVerifier, nsid: String): Did? {
    val header = request.headers[HttpHeaders.Authorization] ?: return null
    if (!header.startsWith("Bearer ")) throw AuthException("Expected a Bearer service-auth token")
    return verifier.verify(header.removePrefix("Bearer "), nsid)
}

suspend fun ApplicationCall.respondXrpcError(status: Int, error: String, message: String?) {
    respondText(
        AtJson.encodeToString(XrpcErrorBody.serializer(), XrpcErrorBody(error, message)),
        ContentType.Application.Json,
        HttpStatusCode.fromValue(status),
    )
}

/**
 * `did:web` document and OAuth client metadata for native apps. With a [signingKey], the document also publishes it as `#atproto`, which
 * PDSes use to verify the delegation tokens the AppView signs to sync athletes' spaces.
 */
/**
 * The files Android App Links and iOS Universal Links verify the app's links against (ui/deep-links), each only once configured: JSON
 * served here, never redirected, as both platforms require.
 */
private fun Route.appLinkRoutes(config: AppViewConfig) {
    get("/.well-known/assetlinks.json") {
        if (config.androidCertSha256.isEmpty()) return@get call.respond(HttpStatusCode.NotFound)
        val links = buildJsonArray {
            addJsonObject {
                putJsonArray("relation") { add("delegate_permission/common.handle_all_urls") }
                putJsonObject("target") {
                    put("namespace", "android_app")
                    put("package_name", config.androidPackage)
                    putJsonArray("sha256_cert_fingerprints") { config.androidCertSha256.forEach { add(it) } }
                }
            }
        }
        call.respondText(links.toString(), ContentType.Application.Json)
    }

    get("/.well-known/apple-app-site-association") {
        if (config.appleAppIds.isEmpty()) return@get call.respond(HttpStatusCode.NotFound)
        val association = buildJsonObject {
            putJsonObject("applinks") {
                putJsonArray("details") {
                    addJsonObject {
                        putJsonArray("appIDs") { config.appleAppIds.forEach { add(it) } }
                        putJsonArray("components") {
                            // The AppView's own paths are never the app's links.
                            for (path in NOT_LINKS) addJsonObject {
                                put("/", path)
                                put("exclude", true)
                            }
                            addJsonObject { put("/", "/*") }
                        }
                    }
                }
            }
        }
        call.respondText(association.toString(), ContentType.Application.Json)
    }
}

/** The AppView's own paths, which the iOS app never opens as links. */
private val NOT_LINKS = listOf("/oauth/*", "/xrpc/*", "/.well-known/*", "/img/*", "/privacy", "/privacy/*")

fun Route.wellKnownRoutes(config: AppViewConfig, signingKey: AppViewSigningKey? = null) {
    get("/.well-known/did.json") { call.respondText(didDocument(config, signingKey).toString(), ContentType.Application.Json) }

    appLinkRoutes(config)
    privacyPage()

    get("/oauth/client-metadata.json") {
        val metadata =
            clientMetadata(
                config,
                AppViewConfig.clientMetadataUrl(config.publicUrl),
                "native",
                listOf("${config.oauthRedirectScheme}:/oauth/callback"),
            )
        call.respondText(metadata.toString(), ContentType.Application.Json)
    }

    // The web app off loopback (auth/web-client): a public browser client redirecting to the configured web origins.
    get(OAuthClientConfig.WEB_METADATA_PATH) {
        if (config.webOrigins.isEmpty()) return@get call.respondText("Not found", status = HttpStatusCode.NotFound)
        val metadata = clientMetadata(config, AppViewConfig.webClientMetadataUrl(config.publicUrl), "web", config.webOrigins.map { "$it/" })
        call.respondText(metadata.toString(), ContentType.Application.Json)
    }
}

/** Our apps' hosted OAuth client metadata: public, DPoP-bound clients declaring every scope the app asks for. */
private fun clientMetadata(config: AppViewConfig, clientId: String, applicationType: String, redirectUris: List<String>) = buildJsonObject {
    put("client_id", clientId)
    put("client_name", "Activity Tracker")
    put("client_uri", config.publicUrl)
    put("application_type", applicationType)
    putJsonArray("grant_types") {
        add("authorization_code")
        add("refresh_token")
    }
    putJsonArray("response_types") { add("code") }
    putJsonArray("redirect_uris") { redirectUris.forEach(::add) }
    // The permission sets' scope names the AppView's own service as the audience (auth/permission-sets), so it follows the deployment.
    put("scope", AppScopes.declared(config.serviceDid, config.permissionSets))
    put("token_endpoint_auth_method", "none")
    put("dpop_bound_access_tokens", true)
    // Where another app links a for-my record we wrote (feed/formy-mirror): the activity's page, which the app opens too
    // (ui/deep-links).
    put(FormyClients.TEMPLATE_KEY, "${config.publicUrl}/profile/{did}/activity/{rkey}")
}

/**
 * The probes, which every role serves (dev/appview-roles): the readiness check (dev/worker-telemetry), 200 while the database answers, else
 * 503, and `_health`, the cheap liveness check that touches nothing.
 */
fun Route.readinessRoutes(readiness: Readiness) {
    get("/xrpc/_health") {
        call.respondText(
            buildJsonObject {
                putJsonObject("status") { put("ok", true) }
            }
                .toString(),
            ContentType.Application.Json,
        )
    }
    get("/xrpc/_ready") {
        val up = readiness.databaseUp()
        call.respondText(
            buildJsonObject {
                putJsonObject("status") {
                    put("ok", up)
                    put("database", up)
                }
            }
                .toString(),
            ContentType.Application.Json,
            if (up) HttpStatusCode.OK else HttpStatusCode.ServiceUnavailable,
        )
    }
}

/** The AppView's `did:web` document: its services and, with a [signingKey], the `#atproto` key PDSes check its delegation tokens with. */
private fun didDocument(config: AppViewConfig, signingKey: AppViewSigningKey?): JsonObject = buildJsonObject {
    putJsonArray("@context") {
        add("https://www.w3.org/ns/did/v1")
        if (signingKey != null) add("https://w3id.org/security/multikey/v1")
    }
    put("id", config.serviceDid)
    if (signingKey != null) {
        putJsonArray("verificationMethod") {
            add(
                buildJsonObject {
                    put("id", "${config.serviceDid}#atproto")
                    put("type", "Multikey")
                    put("controller", config.serviceDid)
                    put("publicKeyMultibase", signingKey.publicMultibase)
                },
            )
        }
    }
    putJsonArray("service") {
        add(
            buildJsonObject {
                put("id", "#activity_appview")
                put("type", "ActivityTrackerAppView")
                put("serviceEndpoint", config.publicUrl)
            },
        )
        // Athletes' spaces name this service as their managingApp, so their PDSes call checkAccess here.
        add(
            buildJsonObject {
                put("id", "#${AppViewConfig.MANAGING_APP_FRAGMENT}")
                put("type", "AtprotoSpaceService")
                put("serviceEndpoint", config.publicUrl)
            },
        )
    }
}

/** The most a procedure's input may be: 500 candidates of the longest lines `put` accepts fit with room to spare. */
private const val MAX_PROCEDURE_BODY_BYTES = 64L * 1024 * 1024

/** Vouches (clubs/delegated-verification): an organization's verified organizations, and a verifier's own vouches and search. */
fun Route.vouchRoutes(vouches: VouchViews, verifier: ServiceAuthVerifier) {
    xrpcQuery(GetVouched.method, verifier) { params, viewer -> vouches.vouched(viewer, params) }
    xrpcViewerQuery(GetOwnVouches.method, verifier) { params, viewer -> vouches.ownVouches(viewer, params) }
    xrpcViewerQuery(SearchVouchable.method, verifier) { params, viewer -> vouches.searchVouchable(viewer, params) }
}
