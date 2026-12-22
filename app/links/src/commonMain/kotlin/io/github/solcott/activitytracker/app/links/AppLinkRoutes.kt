package io.github.solcott.activitytracker.app.links

import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.club.ClubEventEditScreen
import io.github.solcott.activitytracker.app.club.ClubEventScreen
import io.github.solcott.activitytracker.app.club.ClubInvitePeopleScreen
import io.github.solcott.activitytracker.app.club.ClubReviewScreen
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.club.ClubSearchScreen
import io.github.solcott.activitytracker.app.club.ClubSettingsScreen
import io.github.solcott.activitytracker.app.club.ClubThreadScreen
import io.github.solcott.activitytracker.app.club.ClubsHomeScreen
import io.github.solcott.activitytracker.app.club.CreateClubScreen
import io.github.solcott.activitytracker.app.club.EditClubProfileScreen
import io.github.solcott.activitytracker.app.club.RaceBoardScreen
import io.github.solcott.activitytracker.app.club.StewardshipApplicationScreen
import io.github.solcott.activitytracker.app.comments.CommentsScreen
import io.github.solcott.activitytracker.app.detail.ActivityDataScreen
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.detail.CombinePickerScreen
import io.github.solcott.activitytracker.app.detail.DataSection
import io.github.solcott.activitytracker.app.detail.SharedActivityScreen
import io.github.solcott.activitytracker.app.edit.EditActivityScreen
import io.github.solcott.activitytracker.app.feed.FeedScreen
import io.github.solcott.activitytracker.app.feed.ImportBatchScreen
import io.github.solcott.activitytracker.app.gear.EditGearCollectionScreen
import io.github.solcott.activitytracker.app.gear.EditGearScreen
import io.github.solcott.activitytracker.app.gear.GearCollectionScreen
import io.github.solcott.activitytracker.app.gear.GearListScreen
import io.github.solcott.activitytracker.app.gear.GearScreen
import io.github.solcott.activitytracker.app.gear.IgnoredSensorsScreen
import io.github.solcott.activitytracker.app.goals.ClubGoalScreen
import io.github.solcott.activitytracker.app.goals.GoalDetailScreen
import io.github.solcott.activitytracker.app.goals.GoalPausesScreen
import io.github.solcott.activitytracker.app.goals.GoalsScreen
import io.github.solcott.activitytracker.app.goals.NewClubGoalScreen
import io.github.solcott.activitytracker.app.goals.NewGoalScreen
import io.github.solcott.activitytracker.app.inbox.InboxScreen
import io.github.solcott.activitytracker.app.invites.AcceptInviteScreen
import io.github.solcott.activitytracker.app.invites.AddPeopleScreen
import io.github.solcott.activitytracker.app.login.LoginScreen
import io.github.solcott.activitytracker.app.login.SharedPage
import io.github.solcott.activitytracker.app.map.RouteMapScreen
import io.github.solcott.activitytracker.app.media.MediaGalleryScreen
import io.github.solcott.activitytracker.app.moderation.ModerationScreen
import io.github.solcott.activitytracker.app.onboarding.OnboardingScreen
import io.github.solcott.activitytracker.app.post.PostPageScreen
import io.github.solcott.activitytracker.app.post.PostQuotesScreen
import io.github.solcott.activitytracker.app.post.SharedPostScreen
import io.github.solcott.activitytracker.app.profile.BlockListKind
import io.github.solcott.activitytracker.app.profile.BlockListScreen
import io.github.solcott.activitytracker.app.profile.ClimbingPyramidScreen
import io.github.solcott.activitytracker.app.profile.EditProfileScreen
import io.github.solcott.activitytracker.app.profile.FollowListKind
import io.github.solcott.activitytracker.app.profile.FollowListScreen
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.profile.SharedProfileScreen
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.record.RecordScreen
import io.github.solcott.activitytracker.app.search.AthleteSearchScreen
import io.github.solcott.activitytracker.app.search.BlueskySuggestionsScreen
import io.github.solcott.activitytracker.app.segment.CreateSegmentScreen
import io.github.solcott.activitytracker.app.segment.PathScreen
import io.github.solcott.activitytracker.app.segment.SegmentBrowseScreen
import io.github.solcott.activitytracker.app.segment.SegmentLeaderboardScreen
import io.github.solcott.activitytracker.app.segment.SegmentMapScreen
import io.github.solcott.activitytracker.app.segment.SegmentMayorsScreen
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.segment.SharedPathScreen
import io.github.solcott.activitytracker.app.segment.SharedSegmentScreen
import io.github.solcott.activitytracker.app.segment.StarredSegmentsScreen
import io.github.solcott.activitytracker.app.segment.TrailPhotosScreen
import io.github.solcott.activitytracker.app.segment.TrailReportsScreen
import io.github.solcott.activitytracker.app.sensors.SensorsScreen
import io.github.solcott.activitytracker.app.settings.AccountScreen
import io.github.solcott.activitytracker.app.settings.ActivityDefaultsScreen
import io.github.solcott.activitytracker.app.settings.AiUseScreen
import io.github.solcott.activitytracker.app.settings.ClubsSettingsScreen
import io.github.solcott.activitytracker.app.settings.LeaveScreen
import io.github.solcott.activitytracker.app.settings.LeftElsewhereScreen
import io.github.solcott.activitytracker.app.settings.OrganizationSettingsScreen
import io.github.solcott.activitytracker.app.settings.PrivacyZonesScreen
import io.github.solcott.activitytracker.app.settings.SegmentsAndGroupsScreen
import io.github.solcott.activitytracker.app.settings.SettingsScreen
import io.github.solcott.activitytracker.app.settings.SportZonesScreen
import io.github.solcott.activitytracker.app.settings.ThresholdHistoryScreen
import io.github.solcott.activitytracker.app.settings.TrainingZonesScreen
import io.github.solcott.activitytracker.app.settings.VerifiedOrganizationsScreen
import io.github.solcott.activitytracker.app.settings.ZonesScreen
import io.github.solcott.activitytracker.app.site.CragRoutesScreen
import io.github.solcott.activitytracker.app.site.CreateRouteScreen
import io.github.solcott.activitytracker.app.site.CreateSiteScreen
import io.github.solcott.activitytracker.app.site.RouteScreen
import io.github.solcott.activitytracker.app.site.SiteBrowseScreen
import io.github.solcott.activitytracker.app.site.SiteRegularsScreen
import io.github.solcott.activitytracker.app.site.SiteScreen
import io.github.solcott.activitytracker.app.trim.TrimScreen
import io.github.solcott.activitytracker.app.uploads.UploadsScreen
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.isDid
import kotlin.reflect.KClass

/**
 * The path of every screen a link can open, both ways (ui/deep-links): [plan] reads a link into the stack it builds, and [linkOf] writes a
 * screen's canonical link, which the web's address bar shows (ui/web-history). Paths are written with DIDs and read with DIDs or handles.
 * Arguments that only say how a page was reached (a name to show before it loads, `suggestOnOpen`) are never in a link.
 */
// One function per part of the grammar, so each reads like the paths it matches.
@Suppress("TooManyFunctions")
object AppLinkRoutes {
    /** The first segments that are links, which Android claims on the link host and nothing else. */
    val topLevelPrefixes: List<String> =
        listOf(
            PROFILE,
            SEGMENT,
            TRAIL,
            SITE,
            DIVE_SITE,
            ROUTE,
            SEARCH,
            CLUBS,
            CLUB,
            STARRED_SEGMENTS,
            FOLLOW_REQUESTS,
            INVITES,
            YOU,
            EDIT_PROFILE,
            UPLOADS,
            RECORD,
            IMPORT,
            SETTINGS,
        )

    /**
     * Screens that are never on a tab's stack, so no link opens them: sign-in, leaving and the choice after leaving elsewhere, and the
     * browse lists Search shows inside itself, which `/search` covers.
     */
    val excluded: Set<KClass<out Screen>> =
        setOf(
            LoginScreen::class,
            // A signed-out view of an activity's or post's own link (feed/signed-out-pages), opened only from that link before sign-in:
            // the link itself names the signed-in page.
            SharedActivityScreen::class,
            SharedPostScreen::class,
            // A signed-out profile, segment or trail (profile/signed-out-profile, segments/signed-out-segment-pages), the same way.
            SharedProfileScreen::class,
            SharedSegmentScreen::class,
            SharedPathScreen::class,
            // A first run the feed opens once per account on a device (profile/onboarding), never a page to land on.
            OnboardingScreen::class,
            LeaveScreen::class,
            LeftElsewhereScreen::class,
            SegmentBrowseScreen::class,
            SiteBrowseScreen::class,
            // An editor over an unsaved draft (feed/activity-trim) or opened from the activity's menu, never a page to land on.
            TrimScreen::class,
            // An organiser's form, opened from the Events tab or the event's menu (clubs/club-events).
            ClubEventEditScreen::class,
            // The Add route form, opened from Edit activity's tick editor, which takes its route back (climbing/route-records).
            CreateRouteScreen::class,
        )

    /**
     * What [link] opens for [viewer] (a DID), resolving a handle in it with [resolve] (null when it doesn't resolve); null when no page has
     * its path.
     */
    suspend fun plan(link: AppLink, viewer: String, resolve: suspend (String) -> String?): LinkPlan? {
        val segments = link.segments
        val query = link.query
        val rest = segments.drop(1)
        return when (segments.firstOrNull()) {
            null -> LinkPlan(LinkTab.Feed, emptyList())
            SEARCH ->
                when (rest.singleOrNull()) {
                    null -> LinkPlan(LinkTab.Search, emptyList()).takeIf { rest.isEmpty() }
                    // Everyone the athlete follows on Bluesky who uses the app (graph/bluesky-suggestions).
                    SEARCH_BLUESKY -> LinkPlan(LinkTab.Search, listOf(BlueskySuggestionsScreen))
                    else -> null
                }
            CLUBS -> clubs(rest)
            // A club by DID or handle, opened on the Clubs tab (clubs/club-page).
            CLUB -> club(rest)
            PROFILE -> profile(rest, viewer, resolve)
            SEGMENT -> place(rest, Nsid.FEED_SEGMENT, resolve) { uri, tail -> segment(uri, tail, query) }
            TRAIL -> place(rest, Nsid.FEED_PATH, resolve) { uri, tail -> trail(uri, tail, query) }
            SITE -> place(rest, Nsid.FEED_SITE, resolve) { uri, tail -> site(uri, tail) }
            // The old dive site path names a feed.diveSite, which the AppView follows to the site it moved to (sites/site-moves).
            DIVE_SITE -> place(rest, Nsid.FEED_DIVE_SITE, resolve) { uri, tail -> site(uri, tail) }
            // A climbing route (climbing/route-records); its crag isn't in its link, so it opens alone.
            ROUTE -> place(rest, Nsid.FEED_ROUTE, resolve) { uri, tail -> listOf(RouteScreen(uri)).takeIf { tail.isEmpty() } }
            STARRED_SEGMENTS -> you(StarredSegmentsScreen).takeIf { rest.isEmpty() }
            // The Inbox's own path, and the old Follow requests one, which it replaced (graph/people-inbox).
            YOU ->
                when (rest) {
                    listOf(INBOX) -> you(InboxScreen)
                    // The athlete's own goal forms, over their Goals page (goals/goals-page).
                    // With a segment, a segment time mark on it, from the segment page (goals/goal-marks).
                    listOf(GOALS, NEW) -> LinkPlan(LinkTab.You, listOf(GoalsScreen(viewer), NewGoalScreen(segment = query[SEGMENT_ARG])))
                    listOf(GOALS, PAUSE) -> LinkPlan(LinkTab.You, listOf(GoalsScreen(viewer), GoalPausesScreen))
                    else -> null
                }
            FOLLOW_REQUESTS -> you(InboxScreen).takeIf { rest.isEmpty() }
            INVITES -> invites(rest, resolve)
            EDIT_PROFILE -> you(EditProfileScreen).takeIf { rest.isEmpty() }
            UPLOADS -> here(UploadsScreen).takeIf { rest.isEmpty() }
            RECORD ->
                when (rest) {
                    emptyList<String>() -> here(RecordScreen)
                    listOf(MANUAL) -> here(ManualActivityScreen)
                    else -> null
                }
            IMPORT -> here(ImportActivityScreen(query[COMBINE_INTO], query[SHARED], query[BRING_IN] == ALL)).takeIf { rest.isEmpty() }
            SETTINGS -> settings(rest, query)?.let { LinkPlan(LinkTab.You, it) }
            else -> null
        }
    }

    /**
     * The page [link] shows someone who isn't signed in on the web (feed/signed-out-pages, profile/signed-out-profile,
     * segments/signed-out-segment-pages): an activity's, post's, profile's, segment's or trail's own page, as its signed-out twin
     * ([SignedOutTwins]), resolving a handle in it with [resolve]; null for any other link, a sub-page included, which waits for sign-in.
     */
    suspend fun signedOutPageOf(link: AppLink, resolve: suspend (String) -> String?): Screen? {
        val page = plan(link, viewer = "", resolve)?.chain?.singleOrNull() ?: return null
        // Only the page the link names: a record link whose handle didn't resolve plans the profile, which waits for sign-in.
        val named =
            when (sharedPageOf(link)) {
                SharedPage.Activity -> page is ActivityDetailScreen
                SharedPage.Post -> page is PostPageScreen
                SharedPage.Profile -> page is ProfileScreen
                SharedPage.Place -> page is SegmentScreen || page is PathScreen
                else -> false
            }
        return if (named) SignedOutTwins.of(page) else null
    }

    /**
     * The kind of page [link] opens, as the login screen names it while the link waits for sign-in (auth/oauth-session), read from its path
     * alone: an activity or its pages, a profile or its lists, a club, a segment, trail or dive site, a post, or any other page; null for
     * the site's root, which is no shared page.
     */
    fun sharedPageOf(link: AppLink): SharedPage? {
        val segments = link.segments
        return when (segments.firstOrNull()) {
            null -> null
            PROFILE ->
                when (segments.getOrNull(2)) {
                    null,
                    GOALS,
                    CLIMBING -> SharedPage.Profile
                    ACTIVITY -> SharedPage.Activity
                    POST -> SharedPage.Post
                    else -> if (FollowListKind.entries.any { it.segment == segments[2] }) SharedPage.Profile else SharedPage.Page
                }
            CLUB -> SharedPage.Club
            SEGMENT,
            TRAIL,
            SITE,
            DIVE_SITE,
            ROUTE -> SharedPage.Place
            else -> SharedPage.Page
        }
    }

    /**
     * The Clubs tab, or a page over it: club search or Create club (clubs/club-page), or the Inbox, where club invites wait
     * (`/clubs/invites`, the old club Invites page's address, opens it over the tab as the tab's Invites row does).
     */
    private fun clubs(rest: List<String>): LinkPlan? =
        when (rest.singleOrNull()) {
            null -> LinkPlan(LinkTab.Clubs, emptyList()).takeIf { rest.isEmpty() }
            CLUB_INVITES -> LinkPlan(LinkTab.Clubs, listOf(InboxScreen))
            CLUB_SEARCH -> LinkPlan(LinkTab.Clubs, listOf(ClubSearchScreen))
            CLUB_NEW -> LinkPlan(LinkTab.Clubs, listOf(CreateClubScreen))
            else -> null
        }

    /**
     * A club's page, or a page over it: Invite people, Manage club, Edit profile over Manage club (clubs/club-page), or one of its
     * discussion threads by its author and record key (clubs/club-discussions).
     */
    private fun club(rest: List<String>): LinkPlan? {
        val club = rest.firstOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val tail = rest.drop(1)
        val stack =
            when {
                tail.size == THREAD_PARTS && tail[0] == CLUB_THREAD ->
                    clubThread(club, tail[1], tail[2])?.let { listOf(ClubScreen(club), it) }
                tail.size == EVENT_PARTS && tail[0] == CLUB_EVENT && tail[1].isNotBlank() ->
                    listOf(ClubScreen(club), ClubEventScreen(club, tail[1]))
                // A race's board over its event (segments/race-boards).
                tail.size == EVENT_PARTS + 1 && tail[0] == CLUB_EVENT && tail[1].isNotBlank() && tail[2] == RACE_RESULTS ->
                    listOf(ClubScreen(club), ClubEventScreen(club, tail[1]), RaceBoardScreen(club, tail[1]))
                tail.firstOrNull() == CLUB_GOAL -> clubGoal(club, tail.drop(1))
                else -> clubPage(club, tail)
            }
        return stack?.let { LinkPlan(LinkTab.Clubs, it) }
    }

    /** A club goal's page over its club (goals/club-goals), Change over it, or the new club goal form. */
    @Suppress("ReturnCount") // A path that doesn't match returns null as soon as it shows.
    private fun clubGoal(club: String, tail: List<String>): List<Screen>? {
        val clubPage = ClubScreen(club)
        if (tail == listOf(NEW)) return listOf(clubPage, NewClubGoalScreen(club))
        val rkey = tail.firstOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val uri = AtUri.parseOrNull("at://$club/${Nsid.CLUB_GOAL}/$rkey")?.takeIf { it.rkey == rkey }?.value ?: return null
        return when (tail.drop(1)) {
            emptyList<String>() -> listOf(clubPage, ClubGoalScreen(uri))
            listOf(EDIT) -> listOf(clubPage, ClubGoalScreen(uri), NewClubGoalScreen(club, uri))
            else -> null
        }
    }

    private fun clubThread(club: String, author: String, rkey: String): ClubThreadScreen? =
        AtUri.parseOrNull("at://$author/${Nsid.CLUB_THREAD}/$rkey")
            ?.takeIf { author.isNotBlank() && rkey.isNotBlank() && it.rkey == rkey }
            ?.let { ClubThreadScreen(club, it.value) }

    private fun clubPage(club: String, tail: List<String>): List<Screen>? =
        when (tail) {
            emptyList<String>() -> listOf(ClubScreen(club))
            listOf(CLUB_INVITE) -> listOf(ClubScreen(club), ClubInvitePeopleScreen(club))
            listOf(CLUB_SETTINGS) -> listOf(ClubScreen(club), ClubSettingsScreen(club))
            listOf(CLUB_SETTINGS, CLUB_PROFILE) -> listOf(ClubScreen(club), ClubSettingsScreen(club), EditClubProfileScreen(club))
            listOf(CLUB_SETTINGS, CLUB_REVIEW) -> listOf(ClubScreen(club), ClubSettingsScreen(club), ClubReviewScreen(club))
            listOf(CLUB_SETTINGS, VERIFIED) -> listOf(ClubScreen(club), ClubSettingsScreen(club), VerifiedOrganizationsScreen(club))
            listOf(CLUB_SETTINGS, CLUB_STEWARDSHIP) ->
                listOf(ClubScreen(club), ClubSettingsScreen(club), StewardshipApplicationScreen(club))
            else -> null
        }

    /**
     * The link Share hands on for [screen] (ui/share-link): its canonical path on [host], the AppView's public host, as
     * `https://<host><path>`; null with no https host or for a screen no link opens. Pass a screen built from the served view's AT-URI,
     * which names the DID, so a page opened from a handle shares the same link as one opened from the DID.
     */
    fun shareUrl(screen: Screen, host: String?): String? {
        if (host.isNullOrBlank()) return null
        return linkOf(screen)?.let { "https://$host${it.path}" }
    }

    /** [screen]'s canonical link, or null for a screen no link opens ([excluded]) or one holding a URI of another collection. */
    @Suppress("CyclomaticComplexMethod", "LongMethod") // One branch per screen.
    fun linkOf(screen: Screen): AppLink? =
        when (screen) {
            FeedScreen -> AppLink.of()
            AthleteSearchScreen -> AppLink.of(SEARCH)
            BlueskySuggestionsScreen -> AppLink.of(SEARCH, SEARCH_BLUESKY)
            ClubsHomeScreen -> AppLink.of(CLUBS)
            ClubSearchScreen -> AppLink.of(CLUBS, CLUB_SEARCH)
            CreateClubScreen -> AppLink.of(CLUBS, CLUB_NEW)
            is ClubScreen -> AppLink.of(CLUB, screen.club)
            is ClubInvitePeopleScreen -> AppLink.of(CLUB, screen.club, CLUB_INVITE)
            is ClubSettingsScreen -> AppLink.of(CLUB, screen.club, CLUB_SETTINGS)
            is EditClubProfileScreen -> AppLink.of(CLUB, screen.club, CLUB_SETTINGS, CLUB_PROFILE)
            // The report it opens on is how it was reached, not where: the link opens the queue from its start.
            is ClubReviewScreen -> AppLink.of(CLUB, screen.club, CLUB_SETTINGS, CLUB_REVIEW)
            is StewardshipApplicationScreen -> AppLink.of(CLUB, screen.club, CLUB_SETTINGS, CLUB_STEWARDSHIP)
            is ClubEventScreen -> AppLink.of(CLUB, screen.club, CLUB_EVENT, screen.rkey)
            // Its name is how it was reached: the link loads it.
            is RaceBoardScreen -> AppLink.of(CLUB, screen.club, CLUB_EVENT, screen.rkey, RACE_RESULTS)
            is ClubGoalScreen ->
                AtUri.parseOrNull(screen.uri)
                    ?.takeIf { it.collection == Nsid.CLUB_GOAL }
                    ?.let { at -> at.rkey?.let { AppLink.of(CLUB, at.authority, CLUB_GOAL, it) } }
            is NewClubGoalScreen ->
                screen.uri?.let { uri ->
                    AtUri.parseOrNull(uri)
                        ?.takeIf { it.collection == Nsid.CLUB_GOAL && it.authority == screen.club }
                        ?.let { at -> at.rkey?.let { AppLink.of(CLUB, screen.club, CLUB_GOAL, it, EDIT) } }
                } ?: AppLink.of(CLUB, screen.club, CLUB_GOAL, NEW)
            is ClubThreadScreen ->
                AtUri.parseOrNull(screen.thread)
                    ?.takeIf { it.collection == Nsid.CLUB_THREAD }
                    ?.let { at -> at.rkey?.let { AppLink.of(CLUB, screen.club, CLUB_THREAD, at.authority, it) } }
            is ProfileScreen -> AppLink.of(PROFILE, screen.actor)
            is FollowListScreen -> AppLink.of(PROFILE, screen.actor, screen.kind.segment)
            is ActivityDetailScreen -> activity(screen.uri)
            is RouteMapScreen -> activity(screen.uri, MAP)
            is MediaGalleryScreen -> activity(screen.uri, MEDIA, screen.index.toString())
            // A section no link reads back (a stale name) is left out, so the link still opens All data.
            is ActivityDataScreen ->
                DataSection.named(screen.section)?.let { activity(screen.uri, DATA, it.name) } ?: activity(screen.uri, DATA)
            is EditActivityScreen -> activity(screen.uri, EDIT)
            is AddPeopleScreen -> activity(screen.activity, PEOPLE)
            is CombinePickerScreen -> activity(screen.uri, COMBINE)
            is CreateSegmentScreen -> activity(screen.activityUri, NEW_SEGMENT)
            is CreateSiteScreen -> activity(screen.diveUri, if (screen.spot) NEW_SPOT else NEW_DIVE_SITE)
            is PostPageScreen -> owned(screen.uri, Nsid.FEED_POST, POST)
            is PostQuotesScreen -> owned(screen.uri, Nsid.FEED_POST, POST, QUOTES)
            // Under its subject's link; how it was reached (its field focused) isn't part of it.
            is CommentsScreen ->
                if (AtUri.parseOrNull(screen.subject)?.collection == Nsid.FEED_POST) owned(screen.subject, Nsid.FEED_POST, POST, COMMENTS)
                else activity(screen.subject, COMMENTS)
            is GearScreen -> owned(screen.uri, Nsid.GEAR_ITEM, GEAR)
            is GoalsScreen -> AppLink.of(PROFILE, screen.actor, GOALS)
            is ClimbingPyramidScreen -> AppLink.of(PROFILE, screen.actor, CLIMBING)
            is GoalDetailScreen -> owned(screen.uri, Nsid.GOAL_GOAL, GOAL)
            // The kind it opened at is how it was reached; the link opens the form at its first kind.
            is NewGoalScreen ->
                screen.uri?.let { owned(it, Nsid.GOAL_GOAL, GOAL, EDIT) }
                    ?: AppLink.of(YOU, GOALS, NEW, query = mapOf(SEGMENT_ARG to screen.segment))
            GoalPausesScreen -> AppLink.of(YOU, GOALS, PAUSE)
            is ImportBatchScreen -> AppLink.of(PROFILE, screen.actor, BATCH, screen.batch)
            is SegmentScreen -> placed(screen.uri, Nsid.FEED_SEGMENT, SEGMENT, query = mapOf(BOARD to screen.board))
            is SegmentMapScreen -> placed(screen.uri, Nsid.FEED_SEGMENT, SEGMENT, MAP)
            is SegmentLeaderboardScreen -> placed(screen.uri, Nsid.FEED_SEGMENT, SEGMENT, LEADERBOARD, query = mapOf(BOARD to screen.board))
            is SegmentMayorsScreen -> placed(screen.uri, Nsid.FEED_SEGMENT, SEGMENT, MAYORS, query = mapOf(BOARD to screen.board))
            is PathScreen -> placed(screen.uri, Nsid.FEED_PATH, TRAIL, query = mapOf(SPORT to screen.sport))
            is TrailReportsScreen -> placed(screen.segment, Nsid.FEED_SEGMENT, SEGMENT, REPORTS)
            is TrailPhotosScreen -> trailPhotosLink(screen)
            is SiteScreen -> sitePlaced(screen.uri)
            is SiteRegularsScreen -> sitePlaced(screen.uri, REGULARS)
            is RouteScreen -> placed(screen.uri, Nsid.FEED_ROUTE, ROUTE)
            is CragRoutesScreen -> sitePlaced(screen.crag, ROUTES)
            StarredSegmentsScreen -> AppLink.of(STARRED_SEGMENTS)
            InboxScreen -> AppLink.of(YOU, INBOX)
            is AcceptInviteScreen -> placed(screen.invite, Nsid.FEED_ACTIVITY_INVITE, INVITES)
            EditProfileScreen -> AppLink.of(EDIT_PROFILE)
            UploadsScreen -> AppLink.of(UPLOADS)
            RecordScreen -> AppLink.of(RECORD)
            ManualActivityScreen -> AppLink.of(RECORD, MANUAL)
            is ImportActivityScreen ->
                AppLink.of(
                    IMPORT,
                    query =
                        mapOf(COMBINE_INTO to screen.combineInto, SHARED to screen.shared, BRING_IN to ALL.takeIf { screen.bringInAll }),
                )
            else -> settingsLink(screen)
        }

    private fun settingsLink(screen: Screen): AppLink? =
        when (screen) {
            SettingsScreen -> AppLink.of(SETTINGS)
            AccountScreen -> AppLink.of(SETTINGS, ACCOUNT)
            ActivityDefaultsScreen -> AppLink.of(SETTINGS, ACTIVITY_DEFAULTS)
            PrivacyZonesScreen -> AppLink.of(SETTINGS, PRIVACY_ZONES)
            SegmentsAndGroupsScreen -> AppLink.of(SETTINGS, SEGMENTS_AND_GROUPS)
            ClubsSettingsScreen -> AppLink.of(SETTINGS, SETTINGS_CLUBS)
            AiUseScreen -> AppLink.of(SETTINGS, SETTINGS_AI_USE)
            OrganizationSettingsScreen -> AppLink.of(SETTINGS, SETTINGS_ORGANIZATION)
            is VerifiedOrganizationsScreen ->
                screen.club?.let { AppLink.of(CLUB, it, CLUB_SETTINGS, VERIFIED) } ?: AppLink.of(SETTINGS, SETTINGS_ORGANIZATION, VERIFIED)
            SensorsScreen -> AppLink.of(SETTINGS, SENSORS)
            ModerationScreen -> AppLink.of(SETTINGS, MODERATION)
            is BlockListScreen -> AppLink.of(SETTINGS, screen.kind.segment)
            TrainingZonesScreen -> AppLink.of(SETTINGS, TRAINING_ZONES)
            ZonesScreen -> AppLink.of(SETTINGS, TRAINING_ZONES, DEFAULT)
            ThresholdHistoryScreen -> AppLink.of(SETTINGS, TRAINING_ZONES, HISTORY)
            is SportZonesScreen -> AppLink.of(SETTINGS, TRAINING_ZONES, screen.sport)
            GearListScreen -> AppLink.of(SETTINGS, GEAR)
            IgnoredSensorsScreen -> AppLink.of(SETTINGS, GEAR, IGNORED_SENSORS)
            is EditGearScreen ->
                screen.rkey?.let { AppLink.of(SETTINGS, GEAR, it, EDIT) }
                    ?: AppLink.of(SETTINGS, GEAR, NEW, query = mapOf(MOUNT_ON to screen.mountOn, REPLACING to screen.replacing))
            is GearCollectionScreen -> AppLink.of(SETTINGS, GEAR, COLLECTION, screen.rkey)
            is EditGearCollectionScreen ->
                screen.rkey?.let { AppLink.of(SETTINGS, GEAR, COLLECTION, it, EDIT) } ?: AppLink.of(SETTINGS, GEAR, COLLECTION, NEW)
            else -> null
        }

    @Suppress("ReturnCount") // A path that doesn't match returns null as soon as it shows.
    private suspend fun profile(rest: List<String>, viewer: String, resolve: suspend (String) -> String?): LinkPlan? {
        val actor = rest.firstOrNull() ?: return null
        val did = if (actor.isDid()) actor else resolve(actor)
        val own = did == viewer
        val tab = if (own) LinkTab.You else LinkTab.Current
        val profile = ProfileScreen(did ?: actor)
        val tail = rest.drop(1)
        athletePage(did ?: actor, tail)?.let { page ->
            return LinkPlan(tab, listOfNotNull(profile.takeUnless { own }, page))
        }
        // A record needs the athlete's DID: an unknown handle opens their profile, which says they weren't found.
        if (tail.isEmpty() || did == null) return LinkPlan(tab, listOfNotNull(profile.takeUnless { own }))
        val rkey = tail.getOrNull(1) ?: return null
        val after = tail.drop(2)
        val chain =
            when (tail.first()) {
                ACTIVITY -> activityChain(AtUri.of(Did(did), Nsid.FEED_ACTIVITY, rkey).value, after, own)
                POST -> postChain(AtUri.of(Did(did), Nsid.FEED_POST, rkey).value, after)
                GEAR -> listOf(GearScreen(AtUri.of(Did(did), Nsid.GEAR_ITEM, rkey).value)).takeIf { after.isEmpty() }
                GOAL -> goalChain(did, AtUri.of(Did(did), Nsid.GOAL_GOAL, rkey).value, after, own)
                BATCH -> listOf(ImportBatchScreen(did, rkey)).takeIf { after.isEmpty() }
                else -> null
            }
        return chain?.let { LinkPlan(LinkTab.Current, it) }
    }

    /** A page of [actor]'s own over their profile: their goals, climbing pyramid or a follow list. */
    private fun athletePage(actor: String, tail: List<String>): Screen? =
        when (tail) {
            listOf(GOALS) -> GoalsScreen(actor)
            listOf(CLIMBING) -> ClimbingPyramidScreen(actor)
            else -> FollowListKind.entries.firstOrNull { tail == listOf(it.segment) }?.let { FollowListScreen(actor, it) }
        }

    /** A goal's page over its athlete's Goals page, and its form for its owner (anyone else's link to the form opens the goal). */
    private fun goalChain(did: String, uri: String, tail: List<String>, own: Boolean): List<Screen>? {
        val base = listOf(GoalsScreen(did), GoalDetailScreen(uri))
        return when (tail) {
            emptyList<String>() -> base
            listOf(EDIT) -> if (own) base + NewGoalScreen(uri = uri) else base
            else -> null
        }
    }

    private fun activityChain(uri: String, tail: List<String>, own: Boolean): List<Screen>? {
        val activity = ActivityDetailScreen(uri)
        val page: Screen? =
            when (tail) {
                emptyList<String>() -> null
                listOf(MAP) -> RouteMapScreen(uri)
                listOf(DATA) -> ActivityDataScreen(uri)
                listOf(COMMENTS) -> CommentsScreen(uri)
                listOf(NEW_SEGMENT) -> CreateSegmentScreen(uri)
                listOf(NEW_DIVE_SITE) -> CreateSiteScreen(uri)
                listOf(NEW_SPOT) -> CreateSiteScreen(uri, spot = true)
                // The owner's forms: anyone else gets the activity itself.
                listOf(EDIT) -> EditActivityScreen(uri).takeIf { own }
                listOf(PEOPLE) -> AddPeopleScreen(uri).takeIf { own }
                listOf(COMBINE) -> CombinePickerScreen(uri).takeIf { own }
                else -> sectionPage(uri, tail) ?: return null
            }
        return listOfNotNull(activity, page)
    }

    /** `/media/{index}` or `/data/{section}` after an activity: the gallery at a photo, or All data at a section. */
    private fun sectionPage(uri: String, tail: List<String>): Screen? {
        if (tail.size != 2) return null
        return when (tail[0]) {
            MEDIA -> tail[1].toIntOrNull()?.takeIf { it >= 0 }?.let { MediaGalleryScreen(uri, it) }
            DATA -> DataSection.named(tail[1])?.let { ActivityDataScreen(uri, it.name) }
            else -> null
        }
    }

    private fun postChain(uri: String, tail: List<String>): List<Screen>? =
        when (tail) {
            emptyList<String>() -> listOf(PostPageScreen(uri))
            listOf(QUOTES) -> listOf(PostPageScreen(uri), PostQuotesScreen(uri))
            listOf(COMMENTS) -> listOf(PostPageScreen(uri), CommentsScreen(uri))
            else -> null
        }

    /**
     * A place keyed `/{did}/{rkey}/…` in [collection]: [chain] given its URI and what follows, or the profile of a handle that won't
     * resolve.
     */
    @Suppress("ReturnCount") // A path that doesn't match returns null as soon as it shows.
    private suspend fun place(
        rest: List<String>,
        collection: String,
        resolve: suspend (String) -> String?,
        chain: (uri: String, tail: List<String>) -> List<Screen>?,
    ): LinkPlan? {
        if (rest.size < 2) return null
        val actor = rest[0]
        val did = (if (actor.isDid()) actor else resolve(actor)) ?: return LinkPlan(LinkTab.Current, listOf(ProfileScreen(actor)))
        return chain(AtUri.of(Did(did), collection, rest[1]).value, rest.drop(2))?.let { LinkPlan(LinkTab.Current, it) }
    }

    private fun segment(uri: String, tail: List<String>, query: Map<String, String>): List<Screen>? {
        val board = query[BOARD]
        return when (tail) {
            emptyList<String>() -> listOf(SegmentScreen(uri, board))
            listOf(MAP) -> listOf(SegmentScreen(uri), SegmentMapScreen(uri))
            listOf(LEADERBOARD) -> listOf(SegmentScreen(uri, board), SegmentLeaderboardScreen(uri, board = board))
            listOf(MAYORS) -> listOf(SegmentScreen(uri, board), SegmentMayorsScreen(uri, board = board))
            listOf(REPORTS) -> listOf(SegmentScreen(uri, board), TrailReportsScreen(uri))
            else -> photoStart(tail)?.let { listOf(SegmentScreen(uri, board), TrailPhotosScreen(segment = uri, start = it)) }
        }
    }

    private fun trail(uri: String, tail: List<String>, query: Map<String, String>): List<Screen>? {
        val path = PathScreen(uri, query[SPORT])
        return when (tail) {
            emptyList<String>() -> listOf(path)
            // A trail's or its section's official photo: `photos/official`, the section as `?section=` (segments/path-media).
            listOf(PHOTOS, OFFICIAL) -> listOf(path, TrailPhotosScreen(path = uri, section = query[SECTION], official = true))
            else -> photoStart(tail)?.let { listOf(path, TrailPhotosScreen(path = uri, start = it)) }
        }
    }

    /** The photo a `photos/{start}` tail opens at, from 0. */
    private fun photoStart(tail: List<String>): Int? =
        tail.takeIf { it.size == 2 && it[0] == PHOTOS }?.get(1)?.toIntOrNull()?.takeIf { it >= 0 }

    /**
     * A segment's or a trail's photos, under its page: `…/photos/{start}`, counting riders' photos; a trail's opened on its official photo
     * `…/photos/official`, with `?section=` for a section's.
     */
    private fun trailPhotosLink(screen: TrailPhotosScreen): AppLink? =
        screen.segment?.let { placed(it, Nsid.FEED_SEGMENT, SEGMENT, PHOTOS, screen.start.toString()) }
            ?: screen.path?.let { path ->
                if (screen.official) placed(path, Nsid.FEED_PATH, TRAIL, PHOTOS, OFFICIAL, query = mapOf(SECTION to screen.section))
                else placed(path, Nsid.FEED_PATH, TRAIL, PHOTOS, screen.start.toString())
            }

    private fun site(uri: String, tail: List<String>): List<Screen>? =
        when (tail) {
            emptyList<String>() -> listOf(SiteScreen(uri))
            listOf(REGULARS) -> listOf(SiteScreen(uri), SiteRegularsScreen(uri))
            listOf(ROUTES) -> listOf(SiteScreen(uri), CragRoutesScreen(uri))
            else -> null
        }

    private suspend fun invites(rest: List<String>, resolve: suspend (String) -> String?): LinkPlan? =
        when (rest.size) {
            // The old Activity invites path opens the Inbox, which replaced it (graph/people-inbox); an invite opens over it.
            0 -> you(InboxScreen)
            2 -> {
                val did = if (rest[0].isDid()) rest[0] else resolve(rest[0])
                did?.let {
                    LinkPlan(
                        LinkTab.You,
                        listOf(InboxScreen, AcceptInviteScreen(AtUri.of(Did(it), Nsid.FEED_ACTIVITY_INVITE, rest[1]).value)),
                    )
                } ?: you(InboxScreen)
            }
            else -> null
        }

    // One branch per settings page; a path that doesn't match returns null as soon as it shows.
    @Suppress("CyclomaticComplexMethod", "ReturnCount")
    private fun settings(rest: List<String>, query: Map<String, String>): List<Screen>? {
        val page: List<Screen>? =
            when (rest.firstOrNull()) {
                null -> emptyList()
                ACCOUNT -> listOf(AccountScreen)
                ACTIVITY_DEFAULTS -> listOf(ActivityDefaultsScreen)
                PRIVACY_ZONES -> listOf(PrivacyZonesScreen)
                SEGMENTS_AND_GROUPS -> listOf(SegmentsAndGroupsScreen)
                SETTINGS_CLUBS -> listOf(ClubsSettingsScreen)
                SETTINGS_AI_USE -> listOf(AiUseScreen)
                SETTINGS_ORGANIZATION ->
                    return when (rest.drop(1)) {
                        emptyList<String>() -> listOf(SettingsScreen, OrganizationSettingsScreen)
                        listOf(VERIFIED) -> listOf(SettingsScreen, OrganizationSettingsScreen, VerifiedOrganizationsScreen())
                        else -> null
                    }
                SENSORS -> listOf(SensorsScreen)
                MODERATION -> listOf(ModerationScreen)
                BLOCKED,
                MUTED -> BlockListKind.entries.first { it.segment == rest[0] }.let { listOf(BlockListScreen(it)) }
                TRAINING_ZONES -> return trainingZones(rest.drop(1))
                GEAR -> return gear(rest.drop(1), query)
                else -> null
            }
        return page?.takeIf { rest.size <= 1 }?.let { listOf(SettingsScreen) + it }
    }

    private fun trainingZones(tail: List<String>): List<Screen>? {
        val base = listOf(SettingsScreen, TrainingZonesScreen)
        return when {
            tail.isEmpty() -> base
            tail.size > 1 -> null
            tail[0] == DEFAULT -> base + ZonesScreen
            tail[0] == HISTORY -> base + ThresholdHistoryScreen
            else -> base + SportZonesScreen(tail[0])
        }
    }

    private fun gear(tail: List<String>, query: Map<String, String>): List<Screen>? {
        val base = listOf(SettingsScreen, GearListScreen)
        return when {
            tail.isEmpty() -> base
            tail == listOf(IGNORED_SENSORS) -> base + IgnoredSensorsScreen
            tail == listOf(NEW) -> base + EditGearScreen(mountOn = query[MOUNT_ON], replacing = query[REPLACING])
            tail == listOf(COLLECTION, NEW) -> base + EditGearCollectionScreen()
            tail.size == 2 && tail[0] == COLLECTION -> base + GearCollectionScreen(tail[1])
            tail.firstOrNull() == COLLECTION && tail.drop(2) == listOf(EDIT) ->
                base + GearCollectionScreen(tail[1]) + EditGearCollectionScreen(tail[1])
            tail.size == 2 && tail[1] == EDIT -> base + EditGearScreen(tail[0])
            else -> null
        }
    }

    private fun you(screen: Screen) = LinkPlan(LinkTab.You, listOf(screen))

    private fun here(screen: Screen) = LinkPlan(LinkTab.Current, listOf(screen))

    private fun activity(uri: String, vararg tail: String): AppLink? = owned(uri, Nsid.FEED_ACTIVITY, ACTIVITY, *tail)

    /** `/profile/{did}/{kind}/{rkey}/…` for [uri], a record of [collection]. */
    @Suppress("ReturnCount") // A path that doesn't match returns null as soon as it shows.
    private fun owned(uri: String, collection: String, kind: String, vararg tail: String): AppLink? {
        val at = AtUri.parseOrNull(uri)?.takeIf { it.collection == collection } ?: return null
        val rkey = at.rkey ?: return null
        return AppLink.of(PROFILE, at.authority, kind, rkey, *tail)
    }

    /** `/{first}/{did}/{rkey}/…` for [uri], a record of [collection]. */
    @Suppress("ReturnCount") // A path that doesn't match returns null as soon as it shows.
    private fun placed(
        uri: String,
        collection: String,
        first: String,
        vararg tail: String,
        query: Map<String, String?> = emptyMap(),
    ): AppLink? {
        val at = AtUri.parseOrNull(uri)?.takeIf { it.collection == collection } ?: return null
        val rkey = at.rkey ?: return null
        return AppLink.of(first, at.authority, rkey, *tail, query = query)
    }

    /** A site's link: `/site/...` for a `feed.site`, and `/dive-site/...` for a dive site not moved yet (ui/deep-links). */
    private fun sitePlaced(uri: String, vararg tail: String): AppLink? =
        placed(uri, Nsid.FEED_SITE, SITE, *tail) ?: placed(uri, Nsid.FEED_DIVE_SITE, DIVE_SITE, *tail)

    private val FollowListKind.segment: String
        get() =
            when (this) {
                FollowListKind.Followers -> "followers"
                FollowListKind.Following -> "following"
            }

    private val BlockListKind.segment: String
        get() =
            when (this) {
                BlockListKind.Blocked -> BLOCKED
                BlockListKind.Muted -> MUTED
            }

    private const val PROFILE = "profile"
    private const val SEGMENT = "segment"
    private const val TRAIL = "trail"
    private const val SITE = "site"
    private const val DIVE_SITE = "dive-site"
    private const val ROUTE = "route"
    private const val ROUTES = "routes"
    private const val SEARCH = "search"
    private const val SEARCH_BLUESKY = "bluesky"
    private const val CLUBS = "clubs"
    private const val SENSORS = "sensors"
    private const val CLUB = "club"
    private const val CLUB_INVITES = "invites"
    private const val CLUB_SEARCH = "search"
    private const val CLUB_NEW = "new"
    private const val CLUB_INVITE = "invite"
    private const val CLUB_THREAD = "thread"
    /** `thread/{author}/{rkey}` after a club. */
    private const val THREAD_PARTS = 3
    private const val CLUB_EVENT = "event"
    private const val CLUB_GOAL = "goal"
    private const val EVENT_PARTS = 2
    private const val RACE_RESULTS = "results"
    private const val CLUB_SETTINGS = "settings"
    private const val CLUB_PROFILE = "profile"
    private const val CLUB_REVIEW = "review"
    private const val CLUB_STEWARDSHIP = "stewardship"
    private const val STARRED_SEGMENTS = "starred-segments"
    private const val FOLLOW_REQUESTS = "follow-requests"
    private const val INVITES = "invites"
    private const val YOU = "you"
    private const val INBOX = "inbox"
    private const val EDIT_PROFILE = "edit-profile"
    private const val UPLOADS = "uploads"
    private const val RECORD = "record"
    private const val MANUAL = "manual"
    private const val IMPORT = "import"
    private const val SETTINGS = "settings"
    private const val ACTIVITY = "activity"
    private const val POST = "post"
    private const val GEAR = "gear"
    private const val GOAL = "goal"
    private const val GOALS = "goals"
    private const val CLIMBING = "climbing"
    private const val PAUSE = "pause"
    private const val BATCH = "batch"
    private const val MAP = "map"
    private const val MEDIA = "media"
    private const val DATA = "data"
    private const val EDIT = "edit"
    private const val PEOPLE = "people"
    private const val COMBINE = "combine"
    private const val NEW_SEGMENT = "new-segment"
    private const val NEW_DIVE_SITE = "new-dive-site"
    private const val NEW_SPOT = "new-spot"
    private const val QUOTES = "quotes"
    private const val COMMENTS = "comments"
    private const val LEADERBOARD = "leaderboard"
    private const val MAYORS = "mayors"
    private const val REPORTS = "reports"
    private const val PHOTOS = "photos"
    private const val OFFICIAL = "official"
    private const val SECTION = "section"
    private const val REGULARS = "regulars"
    private const val ACCOUNT = "account"
    private const val ACTIVITY_DEFAULTS = "activity-defaults"
    private const val PRIVACY_ZONES = "privacy-zones"
    private const val SEGMENTS_AND_GROUPS = "segments-and-groups"
    private const val SETTINGS_CLUBS = "clubs"
    private const val SETTINGS_AI_USE = "ai-use"
    private const val SETTINGS_ORGANIZATION = "organization"

    /** Verified organizations, under Organization settings or Manage club (clubs/delegated-verification). */
    private const val VERIFIED = "verified"
    private const val MODERATION = "moderation"
    private const val BLOCKED = "blocked"
    private const val MUTED = "muted"
    private const val TRAINING_ZONES = "training-zones"
    private const val DEFAULT = "default"
    private const val HISTORY = "history"
    private const val IGNORED_SENSORS = "ignored-sensors"
    private const val NEW = "new"
    private const val COLLECTION = "collection"
    private const val BOARD = "board"
    private const val SEGMENT_ARG = "segment"
    private const val SPORT = "sport"
    private const val COMBINE_INTO = "combineInto"
    private const val SHARED = "shared"
    private const val BRING_IN = "bring-in"
    private const val ALL = "all"
    private const val MOUNT_ON = "mountOn"
    private const val REPLACING = "replacing"
}
