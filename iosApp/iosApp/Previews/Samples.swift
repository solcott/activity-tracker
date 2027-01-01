#if DEBUG
    import AppFixtures
    import SwiftUI

    /// The shared sample states (`:app-fixtures`), which the shared UI's tests and reference screenshots render too
    /// (dev/ios-snapshot-tests). Debug builds only: a release build doesn't export them, so nothing outside `#if DEBUG` may name one.
    enum Samples {
        /// Sign-in in each state it shows, by the sample's name.
        static var login: [String: LoginState] { LoginPackage.LoginSamples.shared.all }
        /// Create an account (auth/create-account): its hosts as their checks find them, and Another host.
        static var createAccount: [String: CreateAccountState] { LoginPackage.CreateAccountSamples.shared.all }

        /// The feed's filter bar (ios-host-subcircuits): the shared samples, its picker open, and its longest words.
        static var feedFilter: [String: FeedFilterState] { FeedFilterPackage.FeedFilterSamples.shared.variants }

        /// The report sheet and the place-name sheet (ios-native-report-sheet): every step each draws, and a failure.
        static var report: [String: ReportState] { ReportPackage.ReportSamples.shared.variants }
        static var proposePlaceName: [String: ProposePlaceNameState] { NamesPackage.ProposePlaceNameSamples.shared.variants }

        /// The Bluesky composer (feed/bluesky-cross-post): loaded, without an image, the card loading, over the limit, posting, failed and
        /// signing in again.
        static var blueskyCompose: [String: BlueskyComposeState] { DetailPackage.BlueskyComposeSamples.shared.all }

        /// Settings' list in each state it shows.
        static var settings: [String: SettingsState] { SettingsPackage.SettingsSamples.shared.all }

        /// Activity defaults and Segments & groups, the settings pages drawn natively.
        static var activityDefaults: [String: ActivityDefaultsState] { SettingsPackage.ActivityDefaultsSamples.shared.all }
        static var segmentsAndGroups: [String: SegmentsAndGroupsState] { SettingsPackage.SegmentsAndGroupsSamples.shared.all }
        static var clubsSettings: [String: ClubsSettingsState] { SettingsPackage.ClubsSettingsSamples.shared.all }
        static var clubsSettingsVariants: [String: ClubsSettingsState] { SettingsPackage.ClubsSettingsSamples.shared.variants }
        static var help: [String: HelpState] { SettingsPackage.HelpSamples.shared.all }
        static var aiUse: [String: AiUseState] { SettingsPackage.AiUseSamples.shared.all }
        static var aiUseVariants: [String: AiUseState] { SettingsPackage.AiUseSamples.shared.variants }
        static var organizationSettings: [String: OrganizationSettingsState] { SettingsPackage.OrganizationSettingsSamples.shared.all }
        static var verifiedOrganizations: [String: VerifiedOrganizationsState] {
            SettingsPackage.VerifiedOrganizationsSamples.shared.all
        }
        static var verifiedOrganizationsVariants: [String: VerifiedOrganizationsState] {
            SettingsPackage.VerifiedOrganizationsSamples.shared.variants
        }
        static var organizationSettingsVariants: [String: OrganizationSettingsState] {
            SettingsPackage.OrganizationSettingsSamples.shared.variants
        }
        static var account: [String: AccountState] { SettingsPackage.AccountSamples.shared.all }
        static var accountVariants: [String: AccountState] { SettingsPackage.AccountSamples.shared.variants }
        static var leave: [String: LeaveState] { SettingsPackage.LeaveSamples.shared.all }

        /// Gear, a collection, Ignored devices, and the blocked and muted lists, in each state they show; states beyond content loading apart.
        static var gearList: [String: GearListState] { GearPackage.GearListSamples.shared.all }
        static var gearCollection: [String: GearCollectionState] { GearPackage.GearCollectionSamples.shared.all }
        static var gearCollectionVariants: [String: GearCollectionState] { GearPackage.GearCollectionSamples.shared.variants }
        static var ignoredSensors: [String: IgnoredSensorsState] { GearPackage.IgnoredSensorsSamples.shared.all }
        static var ignoredSensorsVariants: [String: IgnoredSensorsState] { GearPackage.IgnoredSensorsSamples.shared.variants }
        /// The gear and collection forms in each state they show; states beyond content loading apart.
        static var editGear: [String: EditGearState] { GearPackage.EditGearSamples.shared.all }
        static var editGearVariants: [String: EditGearState] { GearPackage.EditGearSamples.shared.variants }
        static var editGearCollection: [String: EditGearCollectionState] { GearPackage.EditGearCollectionSamples.shared.all }
        static var editGearCollectionVariants: [String: EditGearCollectionState] {
            GearPackage.EditGearCollectionSamples.shared.variants
        }
        static var blockList: [String: BlockListState] { ProfilePackage.BlockListSamples.shared.all }
        static var blockListVariants: [String: BlockListState] { ProfilePackage.BlockListSamples.shared.variants }
        static var sensors: [String: SensorsState] { SensorsPackage.SensorsSamples.shared.all }

        /// The follow lists a profile opens; states beyond content loading apart.
        static var followList: [String: FollowListState] { ProfilePackage.FollowListSamples.shared.all }
        static var followListVariants: [String: FollowListState] { ProfilePackage.FollowListSamples.shared.variants }

        /// The Inbox the athlete's own profile opens (graph/people-inbox); states beyond content loading apart.
        static var inbox: [String: InboxState] { InboxPackage.InboxSamples.shared.all }
        static var inboxVariants: [String: InboxState] { InboxPackage.InboxSamples.shared.variants }

        /// Accounts as lists of people show them (graph/people-lists), each related to the samples' viewer, Alice, in one way.
        /// The identity chips' sheets (identity/outside-verifications, identity/reserved-names): the marks each draws, by sheet.
        static var identitySheets: [String: IdentityMarks] {
            ExportedKotlinPackages.io.github.solcott.activitytracker.app.fixtures.VerificationFakes.shared.sheets
        }
        static let people = ExportedKotlinPackages.io.github.solcott.activitytracker.app.fixtures.People.shared

        /// Clubs: My clubs, a club page, search, creating and managing one (invites are the Inbox's); states beyond content loading apart.
        static var clubsHome: [String: ClubsHomeState] { ClubPackage.ClubsHomeSamples.shared.all }
        static var clubsHomeVariants: [String: ClubsHomeState] { ClubPackage.ClubsHomeSamples.shared.variants }
        /// The Clubs tab's Discover where no host runs it: Near me's ranked results.
        static var clubsDiscover: ClubDiscoverState { ClubPackage.ClubDiscoverSamples.shared.nearMe }
        static var club: [String: ClubState] { ClubPackage.ClubSamples.shared.all }
        static var clubVariants: [String: ClubState] { ClubPackage.ClubSamples.shared.variants }
        /// The header in each of its looks (clubs/club-page): ridge, sun, cover, every colour, badges and a long name.
        static var clubHeader: [String: ClubState] { ClubPackage.ClubSamples.shared.header }
        static var clubFeed: [String: ClubState] { ClubPackage.ClubSamples.shared.feed }
        static var clubWeek: [String: ClubState] { ClubPackage.ClubSamples.shared.week }
        static var clubStats: [String: ClubState] { ClubPackage.ClubSamples.shared.stats }
        static var clubBoard: [String: ClubState] { ClubPackage.ClubSamples.shared.board }
        static var clubStatsVariants: [String: ClubState] { ClubPackage.ClubSamples.shared.statsVariants }
        static var clubInvitePeople: [String: ClubInvitePeopleState] { ClubPackage.ClubInvitePeopleSamples.shared.all }
        static var clubSettings: [String: ClubSettingsState] { ClubPackage.ClubSettingsSamples.shared.all }
        static var clubSettingsVariants: [String: ClubSettingsState] { ClubPackage.ClubSettingsSamples.shared.variants }
        static var createClub: [String: CreateClubState] { ClubPackage.CreateClubSamples.shared.all }
        static var clubSearch: [String: ClubSearchState] { ClubPackage.ClubSearchSamples.shared.all }
        /// Club search (redesign-clubs-home's Discover) in each loading state, and blank, Near me and Near me in one sport.
        static var clubDiscover: [String: ClubDiscoverState] { ClubPackage.ClubDiscoverSamples.shared.all }
        static var clubDiscoverVariants: [String: ClubDiscoverState] { ClubPackage.ClubDiscoverSamples.shared.variants }
        /// Club discussions (clubs/club-discussions): the Discussions tab in each loading state and beyond, and a thread's page.
        static var clubDiscussions: [String: ClubState] { ClubPackage.ClubDiscussionSamples.shared.discussions }
        static var clubDiscussionsVariants: [String: ClubState] { ClubPackage.ClubDiscussionSamples.shared.variants }
        /// Mentions in a club's threads and description (feed/mentions).
        static var clubMentions: ClubPackage.ClubMentionSamples { ClubPackage.ClubMentionSamples.shared }
        static var clubThread: [String: ClubThreadState] { ClubPackage.ClubThreadSamples.shared.all }
        static var clubThreadVariants: [String: ClubThreadState] { ClubPackage.ClubThreadSamples.shared.variants }
        static var clubEvents: [String: ClubState] { ClubPackage.ClubEventSamples.shared.events }
        static var clubEventsVariants: [String: ClubState] { ClubPackage.ClubEventSamples.shared.variants }
        static var clubEvent: [String: ClubEventState] { ClubPackage.ClubEventSamples.shared.event }
        static var clubEventVariants: [String: ClubEventState] { ClubPackage.ClubEventSamples.shared.eventVariants }
        static var clubEventEdit: [String: ClubEventEditState] { ClubPackage.ClubEventSamples.shared.edit }
        /// Races (clubs/race-events, segments/race-boards): the race page in each state, its board in each loading state and beyond, and
        /// Edit event's Race card.
        static var racePage: [String: ClubEventState] { ClubPackage.RaceSamples.shared.page }
        static var raceBoard: [String: RaceBoardState] { ClubPackage.RaceSamples.shared.board }
        static var raceBoardVariants: [String: RaceBoardState] { ClubPackage.RaceSamples.shared.boardVariants }
        static var raceEdit: [String: ClubEventEditState] { ClubPackage.RaceSamples.shared.edit }
        /// The Race card's Course closures row in each grant state, and its sheet (segments/trail-updates).
        static var courseGrant: [String: ClubEventEditState] { ClubPackage.CourseGrantSamples.shared.all }
        /// A club's review (clubs/club-moderation): the queue's loading states, then each kind of subject, the history, notes, confirmations,
        /// the last report, All reviewed, failures and no session as the club.
        static var clubReview: [String: ClubReviewState] { ClubPackage.ClubReviewSamples.shared.all }
        static var clubReviewVariants: [String: ClubReviewState] { ClubPackage.ClubReviewSamples.shared.variants }
        static var stewardshipApplication: [String: StewardshipApplicationState] { ClubPackage.StewardshipApplicationSamples.shared.all }
        static var clubTrails: [String: ClubState] { ClubPackage.ClubTrailsSamples.shared.all }
        static var clubTrailsVariants: [String: ClubState] { ClubPackage.ClubTrailsSamples.shared.variants }

        /// Add people an activity opens; states beyond content loading apart.
        static var addPeople: [String: AddPeopleState] { InvitesPackage.AddPeopleSamples.shared.all }
        static var addPeopleVariants: [String: AddPeopleState] { InvitesPackage.AddPeopleSamples.shared.variants }

        /// Training zones, the default and sport zones forms and Privacy zones (ios-native-zones-pages), with their states beyond the
        /// shared samples; and threshold history.
        static var trainingZones: [String: TrainingZonesState] { SettingsPackage.TrainingZonesSamples.shared.all }
        static var trainingZonesVariants: [String: TrainingZonesState] { SettingsPackage.TrainingZonesSamples.shared.variants }
        static var zones: [String: ZonesState] { SettingsPackage.ZonesSamples.shared.all }
        static var zonesVariants: [String: ZonesState] { SettingsPackage.ZonesSamples.shared.variants }
        static var sportZones: [String: SportZonesState] { SettingsPackage.SportZonesSamples.shared.all }
        static var sportZonesVariants: [String: SportZonesState] { SettingsPackage.SportZonesSamples.shared.variants }
        static var privacyZones: [String: PrivacyZonesState] { SettingsPackage.PrivacyZonesSamples.shared.all }
        static var privacyZonesVariants: [String: PrivacyZonesState] { SettingsPackage.PrivacyZonesSamples.shared.variants }
        static var thresholdHistory: [String: ThresholdHistoryState] { SettingsPackage.ThresholdHistorySamples.shared.all }
        static var thresholdHistoryVariants: [String: ThresholdHistoryState] { SettingsPackage.ThresholdHistorySamples.shared.variants }

        static var uploads: [String: UploadsState] { UploadsPackage.UploadsSamples.shared.all }

        /// Starred segments, a segment's leaderboard and Mayors, and a dive site's Regulars; states beyond content loading apart.
        static var starredSegments: [String: StarredSegmentsState] { SegmentPackage.StarredSegmentsSamples.shared.all }
        static var segmentLeaderboard: [String: SegmentLeaderboardState] { SegmentPackage.SegmentLeaderboardSamples.shared.all }
        static var segmentMayors: [String: SegmentMayorsState] { SegmentPackage.SegmentMayorsSamples.shared.all }
        static var diveSiteRegulars: [String: SiteRegularsState] { SitePackage.SiteRegularsSamples.shared.all }
        static var starredSegmentsVariants: [String: StarredSegmentsState] { SegmentPackage.StarredSegmentsSamples.shared.variants }
        static var segmentLeaderboardVariants: [String: SegmentLeaderboardState] {
            SegmentPackage.SegmentLeaderboardSamples.shared.variants
        }
        static var segmentMayorsVariants: [String: SegmentMayorsState] { SegmentPackage.SegmentMayorsSamples.shared.variants }
        static var diveSiteRegularsVariants: [String: SiteRegularsState] { SitePackage.SiteRegularsSamples.shared.variants }
        /// Edit profile in each state it shows; states beyond content loading apart.
        static var editProfile: [String: EditProfileState] { ProfilePackage.EditProfileSamples.shared.all }
        static var editProfileVariants: [String: EditProfileState] { ProfilePackage.EditProfileSamples.shared.variants }

        /// One activity card in each case it draws differently, for `cardViewer`; a batch import's page in each state it shows.
        static var activityCards: [String: ActivityView] { ActivityListPackage.ActivityCardSamples.shared.all }
        static var cardViewer: String { ActivityListPackage.ActivityCardSamples.shared.viewer }
        static var importBatch: [String: ImportBatchState] { FeedPackage.ImportBatchSamples.shared.all }
        static var importBatchVariants: [String: ImportBatchState] { FeedPackage.ImportBatchSamples.shared.variants }
        /// The gear item page in each state it shows; states beyond content loading apart.
        static var gear: [String: GearState] { GearPackage.GearSamples.shared.all }
        static var gearVariants: [String: GearState] { GearPackage.GearSamples.shared.variants }

        /// The profile in each state it shows (ios-native-profile); states beyond content loading apart.
        static var profile: [String: ProfileState] { ProfilePackage.ProfileSamples.shared.all }
        static var profileVariants: [String: ProfileState] { ProfilePackage.ProfileSamples.shared.variants }

        /// Posts (ios-native-post-card): one card in each case, for `postViewer`, and through each kind of repost; the post page, the
        /// quotes list and the quote sheet in each state they show, states beyond content loading apart.
        static var postCards: [String: PostView] { PostsPackage.PostCardSamples.shared.all }
        static var postReposts: [String: RepostedPostView] { PostsPackage.PostCardSamples.shared.reposts }
        static var postViewer: String { PostsPackage.PostCardSamples.shared.viewer }
        static var postPage: [String: PostPageState] { PostPackage.PostPageSamples.shared.all }
        static var postPageVariants: [String: PostPageState] { PostPackage.PostPageSamples.shared.variants }
        static var postQuotes: [String: PostQuotesState] { PostPackage.PostQuotesSamples.shared.all }
        /// A subject's Comments screen (feed/comments) in each state it shows, states beyond content loading apart.
        static var comments: [String: CommentsScreenState] { CommentsPackage.CommentsSamples.shared.all }
        static var commentsVariants: [String: CommentsScreenState] { CommentsPackage.CommentsSamples.shared.variants }
        static var quoteSheet: [String: QuoteFields] {
            PostsPackage.QuoteSheetSamples.shared.all.merging(PostsPackage.QuoteSheetSamples.shared.variants) { first, _ in first }
        }

        /// The feed (ios-native-feed) in each state it shows, states beyond content loading apart, and the filter bar it draws where no
        /// host runs it: at the default, or narrowed for a narrowed feed.
        static var feed: [String: FeedState] { FeedPackage.FeedSamples.shared.all }
        static var feedVariants: [String: FeedState] { FeedPackage.FeedSamples.shared.variants }
        /// The Your week card (ui/app-shell): a full week, Monday folded, one run, and a new best day.
        static var yourWeek: [String: WeekSummary] {
            let samples = AppPackage.week.YourWeekSamples.shared
            return ["full": samples.full, "folded": samples.folded, "oneRun": samples.oneRun, "bestDay": samples.bestDay]
        }
        static var feedFilterBar: FeedFilterState { FeedFilterPackage.FeedFilterSamples.shared.`default` }
        static func feedFilterBar(for state: FeedState) -> FeedFilterState {
            state.filter.isNarrowed ? FeedFilterPackage.FeedFilterSamples.shared.narrowed : feedFilterBar
        }

        /// Find athletes (ios-native-search) in each state it shows, states beyond content loading apart; the left-elsewhere choice.
        static var athleteSearch: [String: AthleteSearchState] { SearchPackage.AthleteSearchSamples.shared.all }
        static var athleteSearchVariants: [String: AthleteSearchState] { SearchPackage.AthleteSearchSamples.shared.variants }
        static var blueskySuggestions: [String: BlueskySuggestionsState] { SearchPackage.BlueskySuggestionsSamples.shared.all }
        static var onboarding: [String: OnboardingState] { OnboardingPackage.OnboardingSamples.shared.all }
        static var onboardingVariants: [String: OnboardingState] { OnboardingPackage.OnboardingSamples.shared.variants }
        static var leftElsewhere: [String: LeftElsewhereState] { SettingsPackage.LeftElsewhereSamples.shared.all }
        /// The dive site page (ios-native-map) in each state it shows, states beyond content loading apart.
        static var diveSite: [String: SiteState] { SitePackage.SiteSamples.shared.all }
        static var diveSiteVariants: [String: SiteState] { SitePackage.SiteSamples.shared.variants }
        /// A climbing route's page, a crag's routes and Add route (climbing/route-records); states beyond content loading apart.
        static var route: [String: RouteState] { SitePackage.RouteSamples.shared.all }
        static var routeVariants: [String: RouteState] { SitePackage.RouteSamples.shared.variants }
        static var cragRoutes: [String: CragRoutesState] { SitePackage.CragRoutesSamples.shared.all }
        static var cragRoutesVariants: [String: CragRoutesState] { SitePackage.CragRoutesSamples.shared.variants }
        static var createRoute: [String: CreateRouteState] { SitePackage.CreateRouteSamples.shared.all }
        static var createRouteVariants: [String: CreateRouteState] { SitePackage.CreateRouteSamples.shared.variants }
        /// Photo descriptions (feed/photo-descriptions): the reminder over three photos, two undescribed; the sheet writing one; and the
        /// sheet past the limit.
        static var photoReminder: PhotoDescriptions { EditPackage.PhotoDescriptionSamples.shared.reminder }
        static var photoDescribing: PhotoDescriptions { EditPackage.PhotoDescriptionSamples.shared.editing }
        static var photoDescriptionTooLong: PhotoDescriptions { EditPackage.PhotoDescriptionSamples.shared.tooLong }
        /// The climbing pyramid (climbing/route-ticks) in each state it shows.
        static var climbingPyramid: [String: ClimbingPyramidState] { ProfilePackage.ClimbingPyramidSamples.shared.all }
        /// Edit activity's Routes strip: Alice's three ticks, then with Add route open; and the tick sheet for a new tick, one in the
        /// strip (More… open, Remove) and a boulder problem's (climbing/route-ticks).
        static var ticks: TicksField { EditPackage.EditActivitySamples.shared.ticksField }
        static var ticksAdding: TicksField { EditPackage.EditActivitySamples.shared.ticksAdding }
        static var tickSheets: [String: TickSheet] {
            let samples = EditPackage.EditActivitySamples.shared
            return ["new": samples.tickSheetNew, "existing": samples.tickSheetExisting, "boulder": samples.tickSheetBoulder]
        }
        /// The activity forms' Sets strip, an exercise's sheet and the exercise list (feed/set-editor) in each state they show.
        static var sets: SetsField { RecordPackage.SetsSamples.shared.three }
        /// A manual entry's date and figures (record/manual-entry) in each state its card and strips show.
        static var entries: [String: EntryFields] {
            let samples = RecordPackage.EntrySamples.shared
            return [
                "empty": samples.empty, "run": samples.run, "more": samples.more, "imperial": samples.imperial, "wrong": samples.allWrong,
                "long": samples.long, "unreadable": samples.unreadable,
                "swim": samples.swim(pool: RecordPackage.PoolSamples.shared.yards, units: .Metric),
                "corrected": samples.corrected, "gaps": samples.gaps, "correctedWrong": samples.correctedWrong,
                "recording": samples.recording, "moved": samples.moved, "movedByAmount": samples.movedByAmount,
                "wrongAmount": samples.wrongAmount, "movedFromReset": samples.movedFromReset, "zoneQuestion": samples.zoneQuestion,
                "movedTooLate": samples.movedTooLate, "movedAndCorrected": samples.movedAndCorrected,
                "movableUnreadable": samples.movableUnreadable,
            ]
        }
        /// The activity forms' Dive strip and a tank's sheet (feed/dive-editor) in each state they show.
        static var diveStrips: [String: DiveField] {
            let samples = RecordPackage.DiveSamples.shared
            return [
                "none": samples.none, "twoTanks": samples.twoTanks, "more": samples.more, "imperial": samples.imperial,
                "wrong": samples.allWrong, "freediving": samples.freediving, "sparseTanks": samples.sparseTanks,
                "recorded": samples.recorded, "recordedCorrected": samples.recordedCorrected, "recordedGaps": samples.recordedGaps,
            ]
        }
        /// The activity forms' Pool strip (record/manual-entry) in each state it shows.
        static var poolStrips: [String: PoolField] {
            let samples = RecordPackage.PoolSamples.shared
            return [
                "none": samples.none, "yards": samples.yards, "meters": samples.meters, "alone": samples.alone, "other": samples.other,
                "suggested": samples.suggested, "noPool": samples.noPool, "imperial": samples.imperial, "wrong": samples.wrong,
            ]
        }
        /// The activity forms' Lengths strip and its sheet (feed/length-editor) in each state they show.
        static var lengthsStrips: [String: LengthsField] {
            let samples = RecordPackage.LengthsSamples.shared
            return [
                "toCheck": samples.toCheck, "good": samples.good, "many": samples.many, "corrected": samples.corrected,
                "wrongPool": samples.wrongPool, "unreadable": samples.unreadable,
            ]
        }
        static var lengthsSheets: [String: LengthsSheet] {
            let samples = RecordPackage.LengthsSamples.shared
            return [
                "list": samples.sheet, "opened": samples.sheetOpened, "removed": samples.sheetRemoved, "selecting": samples.sheetSelecting,
                "selectingNone": samples.sheetSelectingNone,
            ]
        }
        static var tankSheets: [String: TankSheet] {
            let samples = RecordPackage.DiveSamples.shared
            return [
                "existing": samples.sheet, "new": samples.sheetNew, "storedSize": samples.sheetStoredSize,
                "otherMix": samples.sheetOtherMix,
                "imperial": samples.sheetImperial, "wrong": samples.sheetWrong, "recorded": samples.sheetRecorded,
                "recordedOther": samples.sheetRecordedOther, "recordedStart": samples.sheetRecordedStart,
            ]
        }
        static var setsStrips: [String: SetsField] {
            let samples = RecordPackage.SetsSamples.shared
            return [
                "none": samples.none, "three": samples.three, "circuit": samples.circuit, "longNames": samples.longNames,
                "unreadable": samples.unreadable,
            ]
        }
        static var setSheets: [String: SetSheet] {
            let samples = RecordPackage.SetsSamples.shared
            return [
                "existing": samples.sheet, "new": samples.sheetNew, "recorded": samples.sheetRecorded, "timed": samples.sheetTimed,
                "wrong": samples.sheetWrong,
            ]
        }
        static var exercisePickers: [String: ExercisePicker] {
            let samples = RecordPackage.SetsSamples.shared
            return ["list": samples.picker, "results": samples.pickerResults, "noResults": samples.pickerNoResults]
        }
        /// Explore (places/explore) in its shared samples and the states beyond content loading.
        static var explore: [String: ExploreState] {
            let samples = ExplorePackage.ExploreSamples.shared
            return samples.variants.merging(samples.riverVariants) { sample, _ in sample }
        }
        /// The interactive maps (ios-native-interactive-maps): the enlarged segment map, the Trail page and Accept invite, each in its
        /// shared samples and the states beyond content loading.
        static var segmentMap: [String: SegmentMapState] { SegmentPackage.SegmentMapSamples.shared.variants }
        static var path: [String: PathState] { SegmentPackage.PathSamples.shared.variants }
        static var acceptInvite: [String: AcceptInviteState] { InvitesPackage.AcceptInviteSamples.shared.variants }
        /// The segment page (ios-native-charts) in each state it shows, states beyond content loading apart.
        static var segment: [String: SegmentState] { SegmentPackage.SegmentSamples.shared.all }
        static var segmentVariants: [String: SegmentState] { SegmentPackage.SegmentSamples.shared.variants }
        /// Trail reports (segments/trail-reports): a segment's reports list in each loading state and the photo viewer; the Trail page
        /// with its conditions is `path["conditions"]`.
        static var trailReports: [String: TrailReportsState] { SegmentPackage.TrailReportSamples.shared.reportsAll }
        static var trailReportsVariants: [String: TrailReportsState] { SegmentPackage.TrailReportSamples.shared.reportsVariants }
        static var trailPhotos: TrailPhotosState { SegmentPackage.TrailReportSamples.shared.photos }
        static var siteReports: TrailReportsState { SegmentPackage.TrailReportSamples.shared.reportsSpot }
        static var sitePhotos: TrailPhotosState { SegmentPackage.TrailReportSamples.shared.photosSite }
        /// Goals (goals/goals-page): the Goals page, a goal's history, the goal form and Pause goals in each state they show, states
        /// beyond content loading apart, and the feed's and profile's glance.
        static var goals: [String: GoalsState] { GoalsPackage.GoalsSamples.shared.all }
        static var goalsVariants: [String: GoalsState] { GoalsPackage.GoalsSamples.shared.variants }
        static var goalDetail: [String: GoalDetailState] { GoalsPackage.GoalDetailSamples.shared.all }
        static var goalDetailVariants: [String: GoalDetailState] { GoalsPackage.GoalDetailSamples.shared.variants }
        static var clubGoal: [String: ClubGoalState] { GoalsPackage.ClubGoalSamples.shared.all }
        static var clubGoalVariants: [String: ClubGoalState] { GoalsPackage.ClubGoalSamples.shared.variants }
        static var newClubGoal: [String: NewClubGoalState] { GoalsPackage.NewClubGoalSamples.shared.all }
        static var newClubGoalVariants: [String: NewClubGoalState] { GoalsPackage.NewClubGoalSamples.shared.variants }
        static var newGoal: [String: NewGoalState] { GoalsPackage.NewGoalSamples.shared.all }
        static var newGoalVariants: [String: NewGoalState] { GoalsPackage.NewGoalSamples.shared.variants }
        static var goalPauses: [String: GoalPausesState] { GoalsPackage.GoalPausesSamples.shared.all }
        static var goalPausesVariants: [String: GoalPausesState] { GoalsPackage.GoalPausesSamples.shared.variants }
        /// Line charts for the design gallery: one untinted with a gap, and a segment's profile tinted by grade.
        static var plainChart: LineChart { AppPackage.chart.LineChartSamples.shared.plain }
        static var profileChart: LineChart { AppPackage.chart.LineChartSamples.shared.profile }
        static var spannedChart: LineChart { AppPackage.chart.LineChartSamples.shared.spanned }
        /// An activity card's lines (ios-native-activity-page): a run's pace, inverted, and a ride's heart rate, each its average dashed.
        static var paceChart: LineChart { AppPackage.chart.LineChartSamples.shared.pace }
        static var heartRateChart: LineChart { AppPackage.chart.LineChartSamples.shared.heartRate }
        /// The activity page (ios-native-activity-page) in each state it shows, states beyond content loading apart.
        static var activityDetail: [String: ActivityDetailState] { DetailPackage.ActivityDetailSamples.shared.all }
        static var activityDetailVariants: [String: ActivityDetailState] { DetailPackage.ActivityDetailSamples.shared.variants }
        /// The page's mosaic in each shape it takes (feed/activity-page-layout): a route with photos, a dive's photo alone, a ski day,
        /// a strength session's sets, and an activity with neither route nor photos.
        static var activityDetailMosaics: [String: ActivityDetailState] { DetailPackage.ActivityDetailMosaicSamples.shared.variants }
        /// The athlete's own ride's Race card (segments/race-boards): its switch off, on, and the sign-in-again note.
        static var activityDetailRaces: [String: ActivityDetailState] { DetailPackage.ActivityDetailRaceSamples.shared.variants }
        /// All data in each loading state, and opened from the laps' Show all.
        static var activityData: [String: ActivityDataState] { DetailPackage.ActivityDataSamples.shared.all }
        static var activityDataAtLaps: ActivityDataState { DetailPackage.ActivityDataSamples.shared.atLaps }
        /// The sample ride's laps, elevation and heart rate cards and the charts they draw from, for a card on its own.
        static var rideLaps: MetricCard { DetailPackage.ActivityDetailSamples.shared.rideLaps }
        static var rideElevation: MetricCard { DetailPackage.ActivityDetailSamples.shared.rideElevation }
        static var rideHeartRate: MetricCard { DetailPackage.ActivityDetailSamples.shared.rideHeartRate }
        static var rideCharts: ActivityCharts { DetailPackage.ActivityDetailSamples.shared.rideCharts }
        /// Threshold history's step chart and sparkline (ios-native-leftovers).
        static var stepChart: LineChart { AppPackage.chart.LineChartSamples.shared.steps }
        static var sparklineChart: LineChart { AppPackage.chart.LineChartSamples.shared.sparkline }
        /// A heart rate line whose three close pauses share a label, then a dropout labelled on its own.
        static var clusteredChart: LineChart { AppPackage.chart.LineChartSamples.shared.clustered }

        /// The rest of the activity page (ios-native-activity-rest): every chart the samples with more charts and the dive draw, the
        /// combined ride's page for its edit sheet, and the screens the page opens in each state they show.
        static var layeredCharts: [LineChart] {
            ["moreCharts", "dive"].flatMap { name -> [LineChart] in
                guard let page = activityDetailVariants[name]?.content.data as? ActivityDetailPage, let charts = page.page.charts else {
                    return []
                }
                return page.page.cards.elements(as: MetricCard.self).flatMap { card in
                    CardLines.shared.of(card: card, charts: charts, units: .Metric).map(\.chart)
                }
            }
        }
        static var combinedPage: ActivityDetailPage { DetailPackage.ActivityDetailSamples.shared.combinedPage }
        static var routeMap: [String: RouteMapState] { AppPackage.map.RouteMapSamples.shared.variants }
        static var mediaGallery: [String: MediaGalleryState] {
            AppPackage.media.MediaGallerySamples.shared.all.merging(AppPackage.media.MediaGallerySamples.shared.variants) { $1 }
        }
        static var combinePicker: [String: CombinePickerState] {
            DetailPackage.CombinePickerSamples.shared.all.merging(DetailPackage.CombinePickerSamples.shared.variants) { $1 }
        }
        /// The activity forms (ios-native-forms) in each state they show, states beyond content loading apart.
        static var editActivity: [String: EditActivityState] { EditPackage.EditActivitySamples.shared.all }
        static var editActivityVariants: [String: EditActivityState] { EditPackage.EditActivitySamples.shared.variants }
        static var manualPlaces: RecordPackage.ManualActivitySamples { RecordPackage.ManualActivitySamples.shared }
        static var manualActivity: [String: ManualActivityState] { RecordPackage.ManualActivitySamples.shared.all }
        static var manualActivityVariants: [String: ManualActivityState] { RecordPackage.ManualActivitySamples.shared.variants }
        static var createDiveSite: [String: CreateSiteState] { SitePackage.CreateSiteSamples.shared.all }
        static var createDiveSiteVariants: [String: CreateSiteState] { SitePackage.CreateSiteSamples.shared.variants }
        /// Create segment (ios-native-create-segment) in each state it shows, states beyond content loading apart.
        static var createSegment: [String: CreateSegmentState] { SegmentPackage.CreateSegmentSamples.shared.all }
        static var createSegmentVariants: [String: CreateSegmentState] { SegmentPackage.CreateSegmentSamples.shared.variants }
        static var trim: [String: TrimState] { TrimPackage.TrimSamples.shared.all }
        static var importActivity: [String: ImportActivityState] { RecordPackage.ImportActivitySamples.shared.all }
        static var importActivityVariants: [String: ImportActivityState] { RecordPackage.ImportActivitySamples.shared.variants }
        /// Compare (feed/duplicate-compare) over the import, in each case it shows.
        static var duplicateCompare: [String: ImportActivityState] { RecordPackage.DuplicateCompareSamples.shared.all }
        /// Record (ios-native-record) in each state it shows.
        static var record: [String: RecordState] { RecordPackage.RecordSamples.shared.all }
        static var recordVariants: [String: RecordState] { RecordPackage.RecordSamples.shared.variants }
        /// Moderation (ios-native-moderation) in each state it shows.
        static var moderation: [String: ModerationState] { AppPackage.moderation.ModerationSamples.shared.all }
        static var moderationVariants: [String: ModerationState] { AppPackage.moderation.ModerationSamples.shared.variants }

        /// The samples' clock, stopped at `Fixed.NOW` in UTC, as the shared previews read them.
        static var clock: ShownClock {
            ShownClock.fixed(
                atEpochSeconds: ExportedKotlinPackages.io.github.solcott.activitytracker.app.fixtures.Fixed.shared.NOW.epochSeconds,
                zone: .gmt)
        }

        /// A paged list in each state of ui/content-loading, around items a test gives.
        static let pagedStates = ExportedKotlinPackages.io.github.solcott.activitytracker.app.fixtures.PagedStates.shared

        /// Loaded content in each state of ui/content-loading, holding `data`.
        static let content = ExportedKotlinPackages.io.github.solcott.activitytracker.app.fixtures.ContentStates.shared
    }

    /// Every sample of one screen, a page each, with the sample's name over it: what a screen's preview shows.
    struct SamplePages<State, Content: View>: View {
        private let samples: [(name: String, state: State)]
        private let content: (State) -> Content

        init(_ samples: [String: State], @ViewBuilder content: @escaping (State) -> Content) {
            self.samples = samples.sorted { $0.key < $1.key }.map { ($0.key, $0.value) }
            self.content = content
        }

        var body: some View {
            TabView {
                ForEach(samples, id: \.name) { sample in
                    content(sample.state)
                        .overlay(alignment: .top) {
                            Text(verbatim: sample.name).font(.caption.monospaced()).padding(6).background(.thinMaterial, in: Capsule())
                        }
                }
            }
            .tabViewStyle(.page)
            .disclosureGroupStyle(StripDisclosureStyle())
        }
    }
#endif
