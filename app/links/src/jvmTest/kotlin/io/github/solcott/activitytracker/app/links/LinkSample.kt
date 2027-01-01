package io.github.solcott.activitytracker.app.links

import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.club.ClubEventScreen
import io.github.solcott.activitytracker.app.club.ClubInvitePeopleScreen
import io.github.solcott.activitytracker.app.club.ClubReviewScreen
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.club.ClubSearchScreen
import io.github.solcott.activitytracker.app.club.ClubSettingsScreen
import io.github.solcott.activitytracker.app.club.ClubTab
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
import io.github.solcott.activitytracker.app.edit.EditActivityScreen
import io.github.solcott.activitytracker.app.explore.ExploreScreen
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
import io.github.solcott.activitytracker.app.map.RouteMapScreen
import io.github.solcott.activitytracker.app.media.MediaGalleryScreen
import io.github.solcott.activitytracker.app.moderation.ModerationScreen
import io.github.solcott.activitytracker.app.post.PostPageScreen
import io.github.solcott.activitytracker.app.post.PostQuotesScreen
import io.github.solcott.activitytracker.app.profile.BlockListKind
import io.github.solcott.activitytracker.app.profile.BlockListScreen
import io.github.solcott.activitytracker.app.profile.ClimbingPyramidScreen
import io.github.solcott.activitytracker.app.profile.EditProfileScreen
import io.github.solcott.activitytracker.app.profile.FollowListKind
import io.github.solcott.activitytracker.app.profile.FollowListScreen
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.record.RecordScreen
import io.github.solcott.activitytracker.app.search.AthleteSearchScreen
import io.github.solcott.activitytracker.app.search.BlueskySuggestionsScreen
import io.github.solcott.activitytracker.app.segment.CreateSegmentScreen
import io.github.solcott.activitytracker.app.segment.PathScreen
import io.github.solcott.activitytracker.app.segment.SegmentLeaderboardScreen
import io.github.solcott.activitytracker.app.segment.SegmentMapScreen
import io.github.solcott.activitytracker.app.segment.SegmentMayorsScreen
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.segment.SiteReportPhotosScreen
import io.github.solcott.activitytracker.app.segment.SiteReportsScreen
import io.github.solcott.activitytracker.app.segment.StarredSegmentsScreen
import io.github.solcott.activitytracker.app.segment.TrailPhotosScreen
import io.github.solcott.activitytracker.app.segment.TrailReportsScreen
import io.github.solcott.activitytracker.app.sensors.SensorsScreen
import io.github.solcott.activitytracker.app.settings.AccountScreen
import io.github.solcott.activitytracker.app.settings.ActivityDefaultsScreen
import io.github.solcott.activitytracker.app.settings.AiUseScreen
import io.github.solcott.activitytracker.app.settings.ClubsSettingsScreen
import io.github.solcott.activitytracker.app.settings.HelpScreen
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
import io.github.solcott.activitytracker.app.site.CreateSiteScreen
import io.github.solcott.activitytracker.app.site.RouteScreen
import io.github.solcott.activitytracker.app.site.SiteRegularsScreen
import io.github.solcott.activitytracker.app.site.SiteScreen
import io.github.solcott.activitytracker.app.uploads.UploadsScreen
import io.github.solcott.activitytracker.lexicon.Nsid

/** One linkable screen as an app would hold it, the screen its link opens (no reach-only arguments), and the link's path. */
data class LinkSample(val screen: Screen, val path: String, val canonical: Screen = screen)

/** The viewer of every sample, and the handle that resolves to them. */
const val VIEWER = "did:plc:alice"
const val VIEWER_HANDLE = "alice.test"
const val BOB = "did:plc:bob"

private const val ACT = "at://$BOB/${Nsid.FEED_ACTIVITY}/3kact"
private const val OWN_ACT = "at://$VIEWER/${Nsid.FEED_ACTIVITY}/3kown"
private const val OWN_SHARED = "at://$VIEWER/${Nsid.FORMY_ACTIVITY}/3kshared"
private const val SEG = "at://did:plc:carol/${Nsid.FEED_SEGMENT}/3kseg"
private const val TRAIL_PATH = "at://did:plc:imp/${Nsid.FEED_PATH}/3kpath"
private const val SITE = "at://did:plc:carol/${Nsid.FEED_SITE}/3ksite"

/** A dive site not moved yet, whose link keeps the old path. */
private const val DIVE_SITE = "at://did:plc:carol/${Nsid.FEED_DIVE_SITE}/3kold"

/** Every linkable screen, by class name; [LinkCoverageTest] fails for a contract screen in neither this nor [AppLinkRoutes.excluded]. */
val linkSamples: Map<String, LinkSample> =
    listOf(
            LinkSample(FeedScreen, "/"),
            LinkSample(ExploreScreen, "/explore"),
            LinkSample(AthleteSearchScreen, "/search"),
            LinkSample(BlueskySuggestionsScreen, "/search/bluesky"),
            LinkSample(ClubsHomeScreen, "/clubs"),
            LinkSample(ClubSearchScreen, "/clubs/search"),
            LinkSample(CreateClubScreen, "/clubs/new"),
            LinkSample(ClubScreen("did:plc:club"), "/club/did:plc:club"),
            LinkSample(ClubScreen("did:plc:club", ClubTab.About), "/club/did:plc:club/about"),
            LinkSample(ClubInvitePeopleScreen("did:plc:club"), "/club/did:plc:club/invite"),
            LinkSample(ClubSettingsScreen("did:plc:club"), "/club/did:plc:club/settings"),
            LinkSample(ClubReviewScreen("did:plc:club"), "/club/did:plc:club/settings/review"),
            LinkSample(StewardshipApplicationScreen("did:plc:club"), "/club/did:plc:club/settings/stewardship"),
            LinkSample(EditClubProfileScreen("did:plc:club"), "/club/did:plc:club/settings/profile"),
            LinkSample(ClubScreen("lonepeak.clubs.test"), "/club/lonepeak.clubs.test"),
            LinkSample(
                ClubThreadScreen("did:plc:club", "at://did:plc:alice/app.activitytracker.club.thread/3kthread1"),
                "/club/did:plc:club/thread/did:plc:alice/3kthread1",
            ),
            LinkSample(ClubEventScreen("did:plc:club", "3kevent1"), "/club/did:plc:club/event/3kevent1"),
            LinkSample(RaceBoardScreen("did:plc:club", "3kevent1"), "/club/did:plc:club/event/3kevent1/results"),
            LinkSample(ClubGoalScreen("at://did:plc:club/${Nsid.CLUB_GOAL}/3kgoal1"), "/club/did:plc:club/goal/3kgoal1"),
            LinkSample(NewClubGoalScreen("did:plc:club"), "/club/did:plc:club/goal/new"),
            LinkSample(
                NewClubGoalScreen("did:plc:club", "at://did:plc:club/${Nsid.CLUB_GOAL}/3kgoal1"),
                "/club/did:plc:club/goal/3kgoal1/edit",
            ),
            LinkSample(ProfileScreen(BOB), "/profile/$BOB"),
            LinkSample(FollowListScreen(BOB, FollowListKind.Followers), "/profile/$BOB/followers"),
            LinkSample(ActivityDetailScreen(ACT, suggestOnOpen = true), "/profile/$BOB/activity/3kact", ActivityDetailScreen(ACT)),
            LinkSample(RouteMapScreen(ACT), "/profile/$BOB/activity/3kact/map"),
            LinkSample(CommentsScreen(ACT), "/profile/$BOB/activity/3kact/comments"),
            LinkSample(MediaGalleryScreen(ACT, 2), "/profile/$BOB/activity/3kact/media/2"),
            LinkSample(ActivityDataScreen(ACT), "/profile/$BOB/activity/3kact/data"),
            LinkSample(ActivityDataScreen(ACT, "Laps"), "/profile/$BOB/activity/3kact/data/Laps"),
            LinkSample(EditActivityScreen(OWN_ACT), "/profile/$VIEWER/activity/3kown/edit"),
            LinkSample(AddPeopleScreen(OWN_ACT), "/profile/$VIEWER/activity/3kown/people"),
            LinkSample(CombinePickerScreen(OWN_ACT), "/profile/$VIEWER/activity/3kown/combine"),
            LinkSample(CreateSegmentScreen(OWN_ACT), "/profile/$VIEWER/activity/3kown/new-segment"),
            LinkSample(CreateSiteScreen(OWN_ACT), "/profile/$VIEWER/activity/3kown/new-dive-site"),
            LinkSample(CreateSiteScreen(OWN_ACT, spot = true), "/profile/$VIEWER/activity/3kown/new-spot"),
            LinkSample(PostPageScreen("at://$BOB/${Nsid.FEED_POST}/3kpost"), "/profile/$BOB/post/3kpost"),
            LinkSample(PostQuotesScreen("at://$BOB/${Nsid.FEED_POST}/3kpost"), "/profile/$BOB/post/3kpost/quotes"),
            LinkSample(CommentsScreen("at://$BOB/${Nsid.FEED_POST}/3kpost"), "/profile/$BOB/post/3kpost/comments"),
            LinkSample(GearScreen("at://$BOB/${Nsid.GEAR_ITEM}/3kgear"), "/profile/$BOB/gear/3kgear"),
            LinkSample(GoalsScreen(BOB), "/profile/$BOB/goals"),
            LinkSample(ClimbingPyramidScreen(BOB), "/profile/$BOB/climbing"),
            LinkSample(GoalDetailScreen("at://$BOB/${Nsid.GOAL_GOAL}/3kgoal"), "/profile/$BOB/goal/3kgoal"),
            LinkSample(NewGoalScreen(), "/you/goals/new"),
            LinkSample(
                NewGoalScreen(segment = "at://did:plc:carol/app.activitytracker.feed.segment/3kr"),
                "/you/goals/new?segment=at%3A%2F%2Fdid%3Aplc%3Acarol%2Fapp.activitytracker.feed.segment%2F3kr",
            ),
            LinkSample(GoalPausesScreen, "/you/goals/pause"),
            LinkSample(ImportBatchScreen(BOB, "3m5batch", "Bob"), "/profile/$BOB/batch/3m5batch", ImportBatchScreen(BOB, "3m5batch")),
            LinkSample(SegmentScreen(SEG, "run"), "/segment/did:plc:carol/3kseg?board=run"),
            LinkSample(SegmentMapScreen(SEG), "/segment/did:plc:carol/3kseg/map"),
            LinkSample(
                SegmentLeaderboardScreen(SEG, "Hill", "run"),
                "/segment/did:plc:carol/3kseg/leaderboard?board=run",
                SegmentLeaderboardScreen(SEG, board = "run"),
            ),
            LinkSample(SegmentMayorsScreen(SEG, "Hill"), "/segment/did:plc:carol/3kseg/mayors", SegmentMayorsScreen(SEG)),
            LinkSample(PathScreen("at://did:plc:imp/${Nsid.FEED_PATH}/3kpath", "ride"), "/trail/did:plc:imp/3kpath?sport=ride"),
            LinkSample(TrailReportsScreen(SEG, "Hill"), "/segment/did:plc:carol/3kseg/reports", TrailReportsScreen(SEG)),
            LinkSample(
                TrailReportsScreen(SEG, "Hill", report = "at://$BOB/${Nsid.FEED_TRAIL_REPORT}/3krep"),
                "/segment/did:plc:carol/3kseg/reports/$BOB/3krep",
                TrailReportsScreen(SEG, report = "at://$BOB/${Nsid.FEED_TRAIL_REPORT}/3krep"),
            ),
            LinkSample(TrailPhotosScreen(segment = SEG, start = 3), "/segment/did:plc:carol/3kseg/photos/3"),
            LinkSample(TrailPhotosScreen(path = TRAIL_PATH, official = true), "/trail/did:plc:imp/3kpath/photos/official"),
            LinkSample(
                TrailPhotosScreen(path = TRAIL_PATH, section = "Lime Light", official = true),
                "/trail/did:plc:imp/3kpath/photos/official?section=Lime+Light",
            ),
            LinkSample(SiteScreen(SITE), "/site/did:plc:carol/3ksite"),
            LinkSample(SiteRegularsScreen(SITE, "Blue Hole"), "/site/did:plc:carol/3ksite/regulars", SiteRegularsScreen(SITE)),
            LinkSample(SiteScreen(DIVE_SITE), "/dive-site/did:plc:carol/3kold"),
            LinkSample(SiteRegularsScreen(DIVE_SITE), "/dive-site/did:plc:carol/3kold/regulars"),
            LinkSample(SiteReportsScreen(SITE, "Left Flank"), "/site/did:plc:carol/3ksite/reports", SiteReportsScreen(SITE)),
            LinkSample(
                SiteReportsScreen(SITE, "Left Flank", report = "at://$BOB/${Nsid.FEED_SITE_REPORT}/3krep"),
                "/site/did:plc:carol/3ksite/reports/$BOB/3krep",
                SiteReportsScreen(SITE, report = "at://$BOB/${Nsid.FEED_SITE_REPORT}/3krep"),
            ),
            LinkSample(SiteReportPhotosScreen(SITE, start = 2), "/site/did:plc:carol/3ksite/photos/2"),
            LinkSample(CragRoutesScreen(SITE, "Left Flank"), "/site/did:plc:carol/3ksite/routes", CragRoutesScreen(SITE)),
            LinkSample(
                RouteScreen("at://did:plc:imp/${Nsid.FEED_ROUTE}/osm-node-1", "Left Flank"),
                "/route/did:plc:imp/osm-node-1",
                RouteScreen("at://did:plc:imp/${Nsid.FEED_ROUTE}/osm-node-1"),
            ),
            LinkSample(StarredSegmentsScreen, "/starred-segments"),
            LinkSample(InboxScreen, "/you/inbox"),
            LinkSample(AcceptInviteScreen("at://$BOB/${Nsid.FEED_ACTIVITY_INVITE}/3kinv"), "/invites/$BOB/3kinv"),
            LinkSample(EditProfileScreen, "/edit-profile"),
            LinkSample(UploadsScreen, "/uploads"),
            LinkSample(RecordScreen, "/record"),
            LinkSample(ManualActivityScreen, "/record/manual"),
            LinkSample(ImportActivityScreen(OWN_ACT), "/import?combineInto=${OWN_ACT.replace(":", "%3A").replace("/", "%2F")}"),
            LinkSample(ImportActivityScreen(shared = OWN_SHARED), "/import?shared=${OWN_SHARED.replace(":", "%3A").replace("/", "%2F")}"),
            LinkSample(ImportActivityScreen(bringInAll = true), "/import?bring-in=all"),
            LinkSample(SettingsScreen, "/settings"),
            LinkSample(AccountScreen, "/settings/account"),
            LinkSample(ActivityDefaultsScreen, "/settings/activity-defaults"),
            LinkSample(PrivacyZonesScreen, "/settings/privacy-zones"),
            LinkSample(SegmentsAndGroupsScreen, "/settings/segments-and-groups"),
            LinkSample(ClubsSettingsScreen, "/settings/clubs"),
            LinkSample(AiUseScreen, "/settings/ai-use"),
            LinkSample(HelpScreen, "/settings/help"),
            LinkSample(OrganizationSettingsScreen, "/settings/organization"),
            LinkSample(VerifiedOrganizationsScreen(), "/settings/organization/verified"),
            LinkSample(VerifiedOrganizationsScreen("did:plc:club"), "/club/did:plc:club/settings/verified"),
            LinkSample(ModerationScreen, "/settings/moderation"),
            LinkSample(BlockListScreen(BlockListKind.Muted), "/settings/muted"),
            LinkSample(TrainingZonesScreen, "/settings/training-zones"),
            LinkSample(ZonesScreen, "/settings/training-zones/default"),
            LinkSample(ThresholdHistoryScreen, "/settings/training-zones/history"),
            LinkSample(SportZonesScreen("ride"), "/settings/training-zones/ride"),
            LinkSample(GearListScreen, "/settings/gear"),
            LinkSample(SensorsScreen, "/settings/sensors"),
            LinkSample(IgnoredSensorsScreen, "/settings/gear/ignored-sensors"),
            LinkSample(EditGearScreen("3kgear"), "/settings/gear/3kgear/edit"),
            LinkSample(GearCollectionScreen("3kcol"), "/settings/gear/collection/3kcol"),
            LinkSample(EditGearCollectionScreen(), "/settings/gear/collection/new"),
        )
        .associateBy { it.screen::class.simpleName!! }
