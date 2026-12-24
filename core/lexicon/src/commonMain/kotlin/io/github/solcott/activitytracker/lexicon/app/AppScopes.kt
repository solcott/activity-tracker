package io.github.solcott.activitytracker.lexicon.app

import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Nsid.NAMESPACE as NS
import io.github.solcott.activitytracker.lexicon.atgrp.AtgrpScopes
import io.github.solcott.activitytracker.lexicon.atproto.CreateReport

/**
 * The OAuth scopes the app asks for, built from our NSIDs, which the clients sign in with and the AppView declares in the web client's
 * metadata. Kept out of `:core-atproto`, whose `OAuthClientConfig` takes them as arguments (dev/module-boundaries).
 */
object AppScopes {
    /**
     * A member's grant in clubs' discussion spaces (clubs/club-discussions): reading them, and writing `club.thread`, `feed.comment` and
     * `feed.like` into their own copy, in any club (`authority=*`; the club's host decides by their roles). The collections are named,
     * since the space type's declaration also lists `club.pin`, which only the club writes.
     */
    const val CLUB_DISCUSSION_SCOPE =
        "space:${Nsid.SPACE_CLUB_DISCUSSION}?authority=*&collection=${Nsid.CLUB_THREAD}&collection=${Nsid.FEED_COMMENT}" +
            "&collection=${Nsid.FEED_LIKE}&action=read&action=create&action=update&action=delete"

    /**
     * A member's grant in clubs' events spaces (clubs/club-events): reading them, and writing their `calendar.rsvp` and `club.rsvpDetails`
     * into their own copy, in any club. The collections are named, since the declaration also lists the events and their details, which
     * only the club writes.
     */
    const val CLUB_EVENTS_SCOPE =
        "space:${Nsid.SPACE_CLUB_EVENTS}?authority=*&collection=${Nsid.CALENDAR_RSVP}&collection=${Nsid.CLUB_RSVP_DETAILS}" +
            "&action=read&action=create&action=update&action=delete"

    /**
     * Scopes: identity, generic repo/blob access (narrow to `repo:<nsid>` scopes once PDSes widely support them), and the athlete space
     * type: reading any athlete's spaces (`authority=*`, still gated by each space's policy), reading their own, writing records and
     * creating and updating their own spaces. The PDS adds the space type's declared collections at sign-in, so it must resolve the
     * declaration (`lexicons/.../space/athlete.json`). Clubs add Atmosphere Groups' participation set ([AtgrpScopes.PARTICIPATE]): reading
     * clubs' meta, writing one's own confirmation in a club's members space, one's own invite inbox, and joining, leaving and reporting;
     * the PDS resolves it from `atgrp.org`'s lexicons (locally, from `lexicons.test`). It goes before the space scope, which the PDS's
     * granted scope extends with the declared collections. Club discussions add writing threads, comments and likes into one's own copy of
     * any club's discussion space ([CLUB_DISCUSSION_SCOPE]), and club events answering them in one's own copy of any club's events space
     * ([CLUB_EVENTS_SCOPE]), both before the athlete space scope, which stays last.
     */
    const val DEFAULT_SCOPE =
        "atproto transition:generic ${AtgrpScopes.PARTICIPATE} $CLUB_DISCUSSION_SCOPE $CLUB_EVENTS_SCOPE " +
            "space:${Nsid.SPACE_ATHLETE}?authority=*&action=read&action=read_self&action=create" +
            "&action=update&action=delete&manage=create&manage=update&manage=delete"

    private const val EVERY_WRITE = "&action=read&action=create&action=update&action=delete"

    /** Creating a space and changing its policy, asked for apart from writing in it ([CLUB_SCOPE]). */
    private const val MANAGE = "?action=read&manage=create&manage=update"

    /**
     * The club's own grants in its events space (clubs/club-events): writing events and their details, writing the club's labels there, and
     * creating the space. Its space type is the community calendar's, so no set of ours can hold them (auth/permission-sets).
     */
    const val CLUB_EVENTS_HOST_SCOPE =
        "space:${Nsid.SPACE_CLUB_EVENTS}?collection=${Nsid.CALENDAR_EVENT}&collection=${Nsid.CLUB_EVENT_DETAILS}$EVERY_WRITE " +
            "space:${Nsid.SPACE_CLUB_EVENTS}?collection=${Nsid.LABEL_RECORD}$EVERY_WRITE " +
            "space:${Nsid.SPACE_CLUB_EVENTS}$MANAGE"

    /** The club's vouches in its public repo (clubs/delegated-verification): made, made again when the subject changes, and revoked. */
    const val CLUB_VOUCH_SCOPE = "repo:${Nsid.ACTOR_VOUCH}?action=create&action=update&action=delete"

    /**
     * Uploading a club's photos as the club: its avatar and cover, and its trail updates'. A group host takes an upload only from a grant
     * naming its type, and since group-host 0.16.0 only from a member whose role may write records or names the type too, so the `steward`
     * role, which has no write of its own, holds this as well. No permission set can hold a `blob` permission.
     */
    const val CLUB_PHOTO_SCOPE = "blob:image/*"

    /**
     * What the app asks for as a club's account (clubs/club-hosting, design D6), from `provisionGroup` or signing in to the club: managing
     * it (roles, memberships, rules, about, config) and writing its club space's profile. A group host grants a space write only for the
     * collections a scope names, reading no declaration, so the profile is named. The host narrows a grant to the member's roles. It also
     * creates the club's discussion space and writes `club.pin` there, pinning and unpinning threads (clubs/club-discussions), and creates
     * its events space and writes events and their details there, which moderators may do too (clubs/club-events). It writes the club's
     * labels (`com.atproto.label.record`) into both, taking down or hiding what's reported there (clubs/club-moderation); its labels on
     * members' accounts go in the members space, which [AtgrpScopes.MANAGE_ADMIN] covers, as do the host's moderation queries. The `rpc`
     * permission lets the club mint service auth for `notifyClub`, which only the club itself may send to have the AppView ask to join
     * again (clubs/club-hosting); `aud=*` since the AppView's DID differs per environment. An organization club also writes its stewardship
     * application into its club space, and creates its trails space and writes trail updates there as the club, which members with the
     * `steward` role may do too (clubs/trail-stewards). Owners and admins also set the club's goals in its club space (goals/club-goals).
     * An organization club that may vouch writes its vouches into its own public repo, and nothing else there
     * (clubs/delegated-verification; [CLUB_VOUCH_SCOPE]). It uploads the club's photos ([CLUB_PHOTO_SCOPE]).
     *
     * Each scope asks for one thing, since the host keeps or drops a scope whole: one naming two collections is dropped for anyone whose
     * role writes only one of them (moderators write a discussion space's labels, not its pins). Managing a space is asked for apart too:
     * hosts before group-host 0.16.0 dropped a scope that also managed the space for everyone who can't, which is all but owners.
     */
    const val CLUB_SCOPE =
        "atproto ${AtgrpScopes.MANAGE_ADMIN} " +
            "space:${Nsid.SPACE_CLUB}?collection=${Nsid.CLUB_PROFILE}$EVERY_WRITE " +
            "space:${Nsid.SPACE_CLUB}?collection=${Nsid.CLUB_STEWARDSHIP_APPLICATION}$EVERY_WRITE " +
            "space:${Nsid.SPACE_CLUB}?collection=${Nsid.CLUB_GOAL}$EVERY_WRITE " +
            "space:${Nsid.SPACE_CLUB}$MANAGE " +
            "space:${Nsid.SPACE_CLUB_DISCUSSION}?collection=${Nsid.CLUB_PIN}$EVERY_WRITE " +
            "space:${Nsid.SPACE_CLUB_DISCUSSION}?collection=${Nsid.LABEL_RECORD}$EVERY_WRITE " +
            "space:${Nsid.SPACE_CLUB_DISCUSSION}$MANAGE " +
            "$CLUB_EVENTS_HOST_SCOPE " +
            "space:${Nsid.SPACE_CLUB_TRAILS}?collection=${Nsid.CLUB_TRAIL_UPDATE}$EVERY_WRITE " +
            "space:${Nsid.SPACE_CLUB_TRAILS}$MANAGE $CLUB_VOUCH_SCOPE $CLUB_PHOTO_SCOPE " +
            "rpc:${Nsid.CLUB_NOTIFY_CLUB}?aud=*"

    /** The AppView's service in its DID document, which service auth for it names (`<did>#activity_appview`; auth/permission-sets). */
    const val APPVIEW_SERVICE_ID = "activity_appview"

    /** The `aud` athletes' PDSes mint service auth for, and the athlete set's `rpc` permission inherits: the AppView's service. */
    fun appViewAudience(appViewDid: String): String = "$appViewDid#$APPVIEW_SERVICE_ID"

    /**
     * Every collection an athlete's session writes in their repo (auth/permission-sets), which the athlete set's `repo` permission names:
     * each athlete space collection, since a public one lives in the repo, and the records only ever kept there.
     */
    val ATHLETE_REPO_COLLECTIONS: List<String> =
        (AthleteSpaceType.collections +
                listOf(
                    Nsid.ACTOR_PROFILE,
                    Nsid.ACTOR_VOUCH,
                    Nsid.ACTOR_ORGANIZATION,
                    Nsid.FEED_ROUTE,
                    Nsid.FEED_SEGMENT,
                    Nsid.FEED_SEGMENT_NAME_PROPOSAL,
                    Nsid.FEED_SITE,
                    Nsid.FEED_DIVE_SITE,
                    Nsid.FEED_SITE_REPORT,
                    Nsid.FEED_TRAIL_DETAIL_SUGGESTION,
                    Nsid.FEED_TRAIL_REPORT,
                    Nsid.GRAPH_FOLLOW,
                    Nsid.GRAPH_FOLLOW_APPROVAL,
                ))
            .distinct()
            .sorted()

    /**
     * Every AppView method an athlete's session calls with service auth (auth/permission-sets), which the athlete set's `rpc` permission
     * names. The AppView's other methods (the importer's, the dive-site ones the app no longer calls) stay out of it.
     */
    val ATHLETE_APPVIEW_METHODS: List<String> =
        listOf(
            "$NS.actor.checkName",
            "$NS.actor.getOwnVouches",
            "$NS.actor.getProfile",
            "$NS.actor.getVouched",
            "$NS.actor.searchActors",
            "$NS.actor.searchVouchable",
            "$NS.club.getCalendarFeed",
            "$NS.club.getClub",
            "$NS.club.getClubFeed",
            "$NS.club.getClubGoal",
            "$NS.club.getClubGoals",
            "$NS.club.getClubLeaderboard",
            "$NS.club.getClubSpanTotals",
            "$NS.club.getClubStats",
            "$NS.club.getClubTrails",
            "$NS.club.getClubViews",
            "$NS.club.getClubs",
            "$NS.club.getCourseCrossings",
            "$NS.club.getEvent",
            "$NS.club.getEventActivities",
            "$NS.club.getEvents",
            "$NS.club.getInboxes",
            "$NS.club.getMembers",
            "$NS.club.getRaceBoard",
            "$NS.club.getRaces",
            "$NS.club.getThread",
            "$NS.club.getThreads",
            "$NS.club.getUpcomingEvents",
            "$NS.club.notifyClub",
            "$NS.club.notifyInbox",
            "$NS.club.resetCalendarFeed",
            "$NS.club.searchClubs",
            "$NS.feed.checkRoute",
            "$NS.feed.checkSegment",
            "$NS.feed.checkSite",
            "$NS.feed.getActivity",
            "$NS.feed.getActivityCrags",
            "$NS.feed.getActivityInvite",
            "$NS.feed.getActivityInvitees",
            "$NS.feed.getActivityInvites",
            "$NS.feed.getActivitySegments",
            "$NS.feed.getActivityStreams",
            "$NS.feed.getActivityVenues",
            "$NS.feed.getAuthorActivities",
            "$NS.feed.getAuthorActivitiesByStart",
            "$NS.feed.getAuthorPosts",
            "$NS.feed.getComments",
            "$NS.feed.getCragRoutes",
            "$NS.feed.getImportBatch",
            "$NS.feed.getLikes",
            "$NS.feed.getMentionSuggestions",
            "$NS.feed.getPath",
            "$NS.feed.getPathConditions",
            "$NS.feed.getPaths",
            "$NS.feed.getPlaceAmenities",
            "$NS.feed.getPost",
            "$NS.feed.getPyramid",
            "$NS.feed.getQuotes",
            "$NS.feed.getReposts",
            "$NS.feed.getRoute",
            "$NS.feed.getRouteAscents",
            "$NS.feed.getSegment",
            "$NS.feed.getSegmentEfforts",
            "$NS.feed.getSegmentLeaderboard",
            "$NS.feed.getSegmentMayors",
            "$NS.feed.getSharedCoreDeletes",
            "$NS.feed.getSite",
            "$NS.feed.getSiteConditions",
            "$NS.feed.getSiteRegulars",
            "$NS.feed.getSiteReports",
            "$NS.feed.getSiteVisits",
            "$NS.feed.getTimeline",
            "$NS.feed.getTrailPhotos",
            "$NS.feed.getTrailReports",
            "$NS.feed.searchAmenities",
            "$NS.feed.searchPathNames",
            "$NS.feed.searchRoutes",
            "$NS.feed.searchSegmentNames",
            "$NS.feed.searchSegments",
            "$NS.feed.searchSiteNames",
            "$NS.feed.searchSites",
            "$NS.gear.getActorGear",
            "$NS.gear.getGear",
            "$NS.gear.getGearActivities",
            "$NS.goal.getGoal",
            "$NS.goal.getGoalHistoryPreview",
            "$NS.goal.getGoals",
            "$NS.goal.getMarkPreview",
            "$NS.graph.getBlocks",
            "$NS.graph.getBlueskyMatches",
            "$NS.graph.getFollowRequests",
            "$NS.graph.getFollowers",
            "$NS.graph.getFollows",
            "$NS.graph.getMutes",
            "$NS.moderation.getSubject",
            "$NS.notification.getUnreadCount",
            "$NS.notification.listNotifications",
            "$NS.place.searchPlaces",
            "$NS.space.notifySpace",
        )

    /**
     * The group host's methods an athlete calls with service auth from their PDS, as a member or founder (clubs/club-hosting), which no
     * Atmosphere Groups permission set holds.
     */
    val GROUP_HOST_MEMBER_METHODS: List<String> =
        listOf(
            "org.atgrp.internal.provisionGroup",
            "org.atgrp.internal.deleteGroup",
            "org.atgrp.internal.listSpaceRecords",
            "org.atgrp.internal.checkGroupHandle",
            "org.atgrp.internal.updateGroupHandle",
        )

    /** The blob types the app uploads: photos, and activities' streams, tracks and source files (auth/permission-sets). */
    val UPLOADED_BLOB_TYPES: List<String> =
        listOf(
            "image/*",
            "application/gzip",
            "application/json",
            "application/xml",
            "application/gpx+xml",
            "application/vnd.ant.fit",
            "application/vnd.garmin.tcx+xml",
            "application/octet-stream",
        )

    /**
     * What an athlete's session needs beside the athlete set, which holds only permissions under the app's namespace (auth/permission-sets,
     * design D1): the blob types it uploads, `space.for-my.activity` and `community.lexicon.preference.ai` records, Atmosphere Groups'
     * participation set, clubs' events spaces, the group host's methods it calls as a member, reports, which the PDS proxies to the
     * labeler, and creating and deleting the athlete's own `app.bsky.feed.post` when they post a Public activity to Bluesky
     * (feed/bluesky-cross-post; [BSKY_POST_SCOPE]).
     */
    val ATHLETE_SEPARATE_SCOPES: List<String> =
        listOf(
            "blob?" + UPLOADED_BLOB_TYPES.joinToString("&") { "accept=${scopeParam(it)}" },
            "repo:${Nsid.FORMY_ACTIVITY}",
            "repo:${Nsid.AI_PREFERENCE}",
            AtgrpScopes.PARTICIPATE,
            CLUB_EVENTS_SCOPE,
            "rpc?" + GROUP_HOST_MEMBER_METHODS.joinToString("&") { "lxm=$it" } + "&aud=*",
            "rpc:${CreateReport.method.nsid}?aud=*",
            BSKY_POST_SCOPE,
        )

    /** Creating and deleting a Bluesky post, never updating one or writing any other `app.bsky.*` record (feed/bluesky-cross-post). */
    const val BSKY_POST_SCOPE: String = "repo:${Nsid.BSKY_FEED_POST}?action=create&action=delete"

    /**
     * What an athlete signs in with (auth/permission-sets): with [permissionSets], the athlete set, naming the AppView at [appViewDid] as
     * the audience of its methods, and the [ATHLETE_SEPARATE_SCOPES]; without, [DEFAULT_SCOPE] with `transition:generic`.
     */
    fun athlete(appViewDid: String, permissionSets: Boolean): String =
        if (!permissionSets) DEFAULT_SCOPE
        else
            (listOf("atproto", "include:${Nsid.AUTH_ATHLETE}?aud=${scopeParam(appViewAudience(appViewDid))}") + ATHLETE_SEPARATE_SCOPES)
                .joinToString(" ")

    /**
     * What the app asks for as a club's account (clubs/club-hosting): with [permissionSets], Atmosphere Groups' admin set, the club set,
     * and the club's events space and its photos, which the club set can't hold; without, the same grants spelled out ([CLUB_SCOPE]), which
     * is also what a host that can't resolve the club set gets.
     */
    fun club(permissionSets: Boolean): String =
        if (!permissionSets) CLUB_SCOPE
        else
            listOf("atproto", AtgrpScopes.MANAGE_ADMIN, "include:${Nsid.AUTH_CLUB}", CLUB_EVENTS_HOST_SCOPE, CLUB_PHOTO_SCOPE)
                .joinToString(" ")

    /** Every scope the app may ask for, which its client metadata declares: those of [athlete] and [club] for the same switch. */
    fun declared(appViewDid: String, permissionSets: Boolean): String =
        if (!permissionSets) DECLARED_SCOPE
        else (athlete(appViewDid, true).split(' ') + club(true).split(' ') + CLUB_SCOPE.split(' ')).distinct().joinToString(" ")

    /** A value inside a scope's query: `%`, `&` and `#` escaped, as the scope parser decodes it ('did:web:localhost%3A8081'). */
    /**
     * [value] as a scope parameter: percent-encoded where a scope's query syntax would read it otherwise, `+` included, which the PDS reads
     * as a space (so a raw `application/gpx+xml` made it drop the whole `blob` scope).
     */
    private fun scopeParam(value: String): String = value.replace("%", "%25").replace("&", "%26").replace("#", "%23").replace("+", "%2B")

    /**
     * Every scope the app may ask for, which its client metadata's `scope` declares: an authorization server, and a group host's
     * `provisionGroup`, grant only those. Signing in asks for [DEFAULT_SCOPE] alone.
     */
    val DECLARED_SCOPE: String = (DEFAULT_SCOPE.split(' ') + CLUB_SCOPE.split(' ')).distinct().joinToString(" ")
}
