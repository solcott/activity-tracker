import ActivityTrackerCoreLexicon
import ActivityTrackerCoreLocation
import ActivityTrackerCoreModel
import AppCommonApi
import ComSlackCircuitCircuitRuntime
import ComSlackCircuitCircuitxSubcircuit
import CoreTextfield
import FeatureCommentsApi
import FeatureDetailApi
import FeatureEditApi
import FeatureExploreApi
import FeatureFeedApi
import FeatureFeedfilterApi
import FeatureGearApi
import FeatureGoalsApi
import FeatureInboxApi
import FeatureInvitesApi
import FeatureLoginApi
import FeatureMapApi
import FeatureMediaApi
import FeatureModerationApi
import FeaturePostApi
import FeatureProfileApi
import FeatureRecordApi
import FeatureReportApi
import FeatureSearchApi
import FeatureSegmentApi
import FeatureSensorsApi
import FeatureSettingsApi
import FeatureSiteApi
import FeatureUploadsApi
import IoGithubSolcottDataresult
import IoGithubSolcottUistate
import OrgJetbrainsKotlinxKotlinxDatetime
import OrgJetbrainsKotlinxKotlinxIoBytestring
import PresenterHost

// Swift export gives a Kotlin module top-level names only when it is exported whole with a root package. The presenter host and Circuit
// reach Swift through other modules' signatures, so their types are spelt in full; these name the ones the shell uses.
typealias HostPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.host
typealias AppHost = HostPackage.AppHost
typealias SessionHost = HostPackage.SessionHost
typealias TabStack = HostPackage.TabStack
typealias ShellShortcut = HostPackage.ShellShortcut
typealias HostRecord = HostPackage.HostRecord
typealias SettingsSplit = HostPackage.SettingsSplit
typealias RootState = HostPackage.RootState
typealias SessionMode = ExportedKotlinPackages.io.github.solcott.activitytracker.app.SessionMode
typealias SavesChanges = ExportedKotlinPackages.io.github.solcott.activitytracker.app.SavesChanges
typealias PublishesNew = ExportedKotlinPackages.io.github.solcott.activitytracker.app.PublishesNew
typealias DiscardsChanges = ExportedKotlinPackages.io.github.solcott.activitytracker.app.DiscardsChanges
typealias TopLevelDestination = ExportedKotlinPackages.io.github.solcott.activitytracker.app.nav.TopLevelDestination
typealias CircuitUiState = ExportedKotlinPackages.com.slack.circuit.runtime.CircuitUiState

// The screen contracts are exported whole, but with no root package of their own, so their types are spelt in full too. A native screen
// adds the ones it draws from here; naming them is also what links their generated modules into the app (see `ScreenRegistry`).
typealias TextFieldPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.textfield
typealias KotlinTextFieldState = TextFieldPackage.TextFieldState
typealias FailureReason = ExportedKotlinPackages.io.github.solcott.activitytracker.app.FailureReason
typealias ShareTexts = ExportedKotlinPackages.io.github.solcott.activitytracker.app.ShareTexts
typealias LoginPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.login
typealias LoginScreen = LoginPackage.LoginScreen
typealias LoginState = LoginPackage.LoginState
typealias LoginEvent = LoginPackage.LoginEvent
typealias LoginNotice = LoginPackage.LoginNotice
typealias LoginPromise = LoginPackage.LoginPromise
// The accounts sign-in's field suggests (auth/handle-typeahead).
typealias HandleSuggestions = LoginPackage.HandleSuggestions
typealias HandleSuggestion = LoginPackage.HandleSuggestion
typealias HandleSuggestionsEvent = LoginPackage.HandleSuggestionsEvent
typealias HandleSuggestionTexts = LoginPackage.HandleSuggestionTexts
// Create an account (auth/create-account), the sheet over sign-in, and the hosts it lists.
typealias CreateAccountState = LoginPackage.CreateAccountState
typealias CreateAccountEvent = LoginPackage.CreateAccountEvent
typealias CreateAccountTexts = LoginPackage.CreateAccountTexts
typealias HostRow = LoginPackage.HostRow
typealias SignUpHost = ExportedKotlinPackages.io.github.solcott.activitytracker.data.auth.SignUpHost
typealias AuthStatus = ExportedKotlinPackages.io.github.solcott.activitytracker.data.auth.AuthStatus

// Settings (ui/settings-layout): its list's contract, and the pages its rows open, which live in three contract modules.
typealias SettingsPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.settings
typealias SettingsScreen = SettingsPackage.SettingsScreen
typealias SettingsState = SettingsPackage.SettingsState
typealias SettingsEvent = SettingsPackage.SettingsEvent
typealias SettingsPage = SettingsPackage.SettingsPage
typealias SettingsPane = SettingsPackage.SettingsPane
typealias SettingsTexts = SettingsPackage.SettingsTexts
typealias SettingsIndex = SettingsPackage.SettingsIndex
typealias SettingsMatch = SettingsPackage.SettingsMatch
typealias SettingsResultGroup = SettingsPackage.SettingsResultGroup
typealias ZonesMap = SettingsPackage.ZonesMap
typealias ActivityDefaultsScreen = SettingsPackage.ActivityDefaultsScreen
typealias ActivityDefaultsEvent = SettingsPackage.ActivityDefaultsEvent
typealias ActivityDefaultsState = SettingsPackage.ActivityDefaultsState
typealias SegmentsAndGroupsScreen = SettingsPackage.SegmentsAndGroupsScreen
typealias SegmentsAndGroupsState = SettingsPackage.SegmentsAndGroupsState
typealias ClubsSettingsScreen = SettingsPackage.ClubsSettingsScreen
typealias ClubsSettingsState = SettingsPackage.ClubsSettingsState
typealias ClubsSettingsEvent = SettingsPackage.ClubsSettingsEvent
typealias ClubsSettingsTexts = SettingsPackage.ClubsSettingsTexts
typealias AiUseScreen = SettingsPackage.AiUseScreen
typealias AiUseState = SettingsPackage.AiUseState
typealias AiUseEvent = SettingsPackage.AiUseEvent
typealias AiUseOption = SettingsPackage.AiUseOption
typealias AiUseTexts = SettingsPackage.AiUseTexts
typealias HelpScreen = SettingsPackage.HelpScreen
typealias HelpState = SettingsPackage.HelpState
typealias HelpTopic = SettingsPackage.HelpTopic
typealias HelpTexts = SettingsPackage.HelpTexts
typealias OrganizationSettingsScreen = SettingsPackage.OrganizationSettingsScreen
typealias OrganizationSettingsState = SettingsPackage.OrganizationSettingsState
typealias OrganizationSettingsEvent = SettingsPackage.OrganizationSettingsEvent
typealias OrganizationSettingsTexts = SettingsPackage.OrganizationSettingsTexts
typealias OrganizationSettingsLoad = SettingsPackage.OrganizationSettingsLoad
typealias OrganizationClubChoice = SettingsPackage.OrganizationClubChoice
typealias OrganizationClubNotice = SettingsPackage.OrganizationClubNotice
typealias ClubFeedChoiceRow = SettingsPackage.ClubFeedChoiceRow
typealias CalendarFeedFields = SettingsPackage.CalendarFeedFields
typealias CalendarFeedEvent = SettingsPackage.CalendarFeedEvent
typealias CalendarFeedTexts = SettingsPackage.CalendarFeedTexts
typealias SegmentsAndGroupsEvent = SettingsPackage.SegmentsAndGroupsEvent
typealias GroupOption = SettingsPackage.GroupOption
typealias GroupChoice = ExportedKotlinPackages.io.github.solcott.activitytracker.data.segments.GroupChoice
typealias AccountScreen = SettingsPackage.AccountScreen
typealias AccountState = SettingsPackage.AccountState
typealias AccountEvent = SettingsPackage.AccountEvent
typealias AccountTexts = SettingsPackage.AccountTexts
typealias DataExportStatus = SettingsPackage.DataExportStatus
typealias ExportControl = SettingsPackage.ExportControl
typealias ExportAction = SettingsPackage.ExportAction
typealias EndingSession = SettingsPackage.EndingSession
typealias LeaveScreen = SettingsPackage.LeaveScreen
typealias LeaveState = SettingsPackage.LeaveState
typealias LeaveEvent = SettingsPackage.LeaveEvent
typealias LeaveTexts = SettingsPackage.LeaveTexts
typealias LeaveRun = SettingsPackage.LeaveRun
typealias LeaveExport = SettingsPackage.LeaveExport
typealias SharedPlacesSummary = SettingsPackage.SharedPlacesSummary
typealias AuthPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.data.auth
typealias GrantStatus = AuthPackage.GrantStatus
typealias ExportArchive = ExportedKotlinPackages.io.github.solcott.activitytracker.data.export.ExportArchive

// Training zones, the default and sport zones forms and Privacy zones (ios-native-zones-pages), what they say and limit, and the
// training types they read; threshold history (ios-native-leftovers). `Zone` and `PrivacyZone` have Swift types because `ZoneTexts`'
// functions name them (dev/ios-swift-interop).
typealias TrainingZonesScreen = SettingsPackage.TrainingZonesScreen
typealias TrainingZonesState = SettingsPackage.TrainingZonesState
typealias TrainingZonesEvent = SettingsPackage.TrainingZonesEvent
typealias TrainingZones = SettingsPackage.TrainingZones
typealias ZoneSummary = SettingsPackage.ZoneSummary
typealias ZonesScreen = SettingsPackage.ZonesScreen
typealias ZonesState = SettingsPackage.ZonesState
typealias ZonesEvent = SettingsPackage.ZonesEvent
typealias SportZonesScreen = SettingsPackage.SportZonesScreen
typealias SportZonesState = SettingsPackage.SportZonesState
typealias SportZonesEvent = SettingsPackage.SportZonesEvent
typealias PrivacyZonesScreen = SettingsPackage.PrivacyZonesScreen
typealias PrivacyZonesState = SettingsPackage.PrivacyZonesState
typealias PrivacyZonesEvent = SettingsPackage.PrivacyZonesEvent
typealias ZoneKindOption = SettingsPackage.ZoneKindOption
typealias ZoneThreshold = SettingsPackage.ZoneThreshold
typealias ZoneThresholdLine = SettingsPackage.ZoneThresholdLine
typealias ZoneTexts = SettingsPackage.ZoneTexts
typealias ZoneBar = SettingsPackage.ZoneBar
typealias ZoneBand = SettingsPackage.ZoneBand
typealias TrainingZonesTexts = SettingsPackage.TrainingZonesTexts
typealias SportZonesTexts = SettingsPackage.SportZonesTexts
typealias PrivacyZonesTexts = SettingsPackage.PrivacyZonesTexts
typealias ThresholdHistoryState = SettingsPackage.ThresholdHistoryState
typealias ThresholdHistoryGroup = SettingsPackage.ThresholdHistoryGroup
typealias ThresholdHistorySection = SettingsPackage.ThresholdHistorySection
typealias ThresholdHistoryScreen = SettingsPackage.ThresholdHistoryScreen
typealias ThresholdHistoryEvent = SettingsPackage.ThresholdHistoryEvent
typealias ThresholdHistoryRow = SettingsPackage.ThresholdHistoryRow
typealias ThresholdHistoryTexts = SettingsPackage.ThresholdHistoryTexts
typealias ThresholdChart = SettingsPackage.ThresholdChart
typealias TrainingPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.data.training
typealias ZoneKind = TrainingPackage.ZoneKind
typealias Zone = TrainingPackage.Zone
typealias ZoneModel = TrainingPackage.ZoneModel
typealias ZoneBasis = TrainingPackage.ZoneBasis
typealias PaceUnit = TrainingPackage.PaceUnit
typealias PrivacyZone = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.PrivacyZone

// Gear and the blocked and muted lists, Settings' pages in the gear and profile contract modules, the gear pages they open, and the
// follow lists and requests a profile opens.
typealias GearPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.gear
typealias GearListScreen = GearPackage.GearListScreen
typealias GearListState = GearPackage.GearListState
typealias GearListEvent = GearPackage.GearListEvent
typealias GearLists = GearPackage.GearLists
typealias GearGroup = GearPackage.GearGroup
typealias GearRow = GearPackage.GearRow
typealias GearCollectionRow = GearPackage.GearCollectionRow
typealias GearListTexts = GearPackage.GearListTexts
typealias GearTexts = GearPackage.GearTexts
typealias GearCollectionScreen = GearPackage.GearCollectionScreen
typealias GearCollectionState = GearPackage.GearCollectionState
typealias GearCollectionEvent = GearPackage.GearCollectionEvent
typealias GearCollectionDetail = GearPackage.GearCollectionDetail
typealias IgnoredSensorsScreen = GearPackage.IgnoredSensorsScreen
typealias IgnoredSensorsState = GearPackage.IgnoredSensorsState
typealias IgnoredSensorsEvent = GearPackage.IgnoredSensorsEvent
typealias LinkedSensor = GearPackage.LinkedSensor
typealias LinkedSensorTexts = GearPackage.LinkedSensorTexts
// Goals (goals/goals-page): the athlete's goals, one goal's history, the goal form and Pause goals, and the feed's and profile's glance.
typealias GoalsPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.goals
typealias GoalsScreen = GoalsPackage.GoalsScreen
typealias GoalsState = GoalsPackage.GoalsState
typealias GoalsEvent = GoalsPackage.GoalsEvent
typealias GoalsPage = GoalsPackage.GoalsPage
typealias GoalWeek = GoalsPackage.GoalWeek
typealias GoalCard = GoalsPackage.GoalCard
typealias GoalCardKind = GoalsPackage.GoalCardKind
typealias GoalPanelContent = GoalsPackage.GoalPanelContent
typealias GoalDetailScreen = GoalsPackage.GoalDetailScreen
typealias GoalDetailState = GoalsPackage.GoalDetailState
typealias GoalDetailEvent = GoalsPackage.GoalDetailEvent
typealias ClubGoalScreen = GoalsPackage.ClubGoalScreen
typealias ClubGoalState = GoalsPackage.ClubGoalState
typealias ClubGoalEvent = GoalsPackage.ClubGoalEvent
typealias ClubGoalContent = GoalsPackage.ClubGoalContent
typealias ClubGoalAction = GoalsPackage.ClubGoalAction
typealias ClubGoalMenuItem = GoalsPackage.ClubGoalMenuItem
typealias NewClubGoalScreen = GoalsPackage.NewClubGoalScreen
typealias NewClubGoalState = GoalsPackage.NewClubGoalState
typealias NewClubGoalEvent = GoalsPackage.NewClubGoalEvent
typealias ClubGoalView = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.ClubGoalView
typealias GoalHistory = GoalsPackage.GoalHistory
typealias GoalPauseChoice = GoalsPackage.GoalPauseChoice
typealias NewGoalScreen = GoalsPackage.NewGoalScreen
typealias NewGoalState = GoalsPackage.NewGoalState
typealias NewGoalEvent = GoalsPackage.NewGoalEvent
typealias GoalSpan = GoalsPackage.GoalSpan
typealias MarkSegment = GoalsPackage.MarkSegment
typealias GoalPausesScreen = GoalsPackage.GoalPausesScreen
typealias GoalPausesState = GoalsPackage.GoalPausesState
typealias GoalPausesEvent = GoalsPackage.GoalPausesEvent
typealias GoalPauseList = GoalsPackage.GoalPauseList
typealias GoalGlance = GoalsPackage.GoalGlance
typealias GoalTexts = GoalsPackage.GoalTexts
typealias ClubGoalTexts = GoalsPackage.ClubGoalTexts
typealias GoalView = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.GoalView
typealias PeriodBarChart = AppPackage.chart.PeriodBarChart
typealias PeriodBar = AppPackage.chart.PeriodBar
typealias PeriodBarKind = AppPackage.chart.PeriodBarKind
typealias ProfilePackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.profile
typealias BlockListScreen = ProfilePackage.BlockListScreen
typealias BlockListState = ProfilePackage.BlockListState
typealias BlockListEvent = ProfilePackage.BlockListEvent
typealias BlockListAccount = ProfilePackage.BlockListAccount
typealias BlockListKind = ProfilePackage.BlockListKind
typealias BlockListTexts = ProfilePackage.BlockListTexts
typealias FollowListScreen = ProfilePackage.FollowListScreen
typealias FollowListState = ProfilePackage.FollowListState
typealias FollowListEvent = ProfilePackage.FollowListEvent
typealias FollowListKind = ProfilePackage.FollowListKind
typealias FollowListTexts = ProfilePackage.FollowListTexts
typealias ProfileViewBasic = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
typealias Did = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.Did

// The people rules every list of accounts shares (graph/people-lists): relationships, sections, the row's texts and follow action.
typealias PeoplePackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.people
typealias PeopleTexts = PeoplePackage.PeopleTexts
typealias PeopleGroup = PeoplePackage.PeopleGroup
typealias PeopleSection = PeoplePackage.PeopleSection
typealias Relationship = PeoplePackage.Relationship
typealias RowFollows = PeoplePackage.RowFollows
typealias RowFollow = PeoplePackage.RowFollow
typealias RowFollowEvent = PeoplePackage.RowFollowEvent

// The Inbox (graph/people-inbox): follow requests, activity invites and club invites, answered in one place.
typealias InboxPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.inbox
typealias InboxScreen = InboxPackage.InboxScreen
typealias InboxState = InboxPackage.InboxState
typealias InboxEvent = InboxPackage.InboxEvent
typealias InboxTexts = InboxPackage.InboxTexts
typealias InboxFold = InboxPackage.InboxFold
typealias InboxClubTexts = InboxPackage.InboxClubTexts
typealias InboxFigure = InboxPackage.InboxFigure
typealias InboxCounts = ExportedKotlinPackages.io.github.solcott.activitytracker.data.inbox.InboxCounts

// Clubs (clubs/club-page, clubs/club-search, clubs/club-invites, clubs/club-hosting): their screens and the views they show.
typealias ClubPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.club
typealias ClubsHomeScreen = ClubPackage.ClubsHomeScreen
typealias ClubsHomeState = ClubPackage.ClubsHomeState
typealias ClubsHomeEvent = ClubPackage.ClubsHomeEvent
typealias ClubScreen = ClubPackage.ClubScreen
typealias ClubState = ClubPackage.ClubState
typealias ClubEvent = ClubPackage.ClubEvent
typealias ClubSearchScreen = ClubPackage.ClubSearchScreen
typealias ClubSearchState = ClubPackage.ClubSearchState
typealias ClubSearchEvent = ClubPackage.ClubSearchEvent
typealias ClubSearchTexts = ClubPackage.ClubSearchTexts
typealias ClubDiscoverSubScreen = ClubPackage.ClubDiscoverSubScreen
typealias ClubDiscoverState = ClubPackage.ClubDiscoverState
typealias ClubDiscoverEvent = ClubPackage.ClubDiscoverEvent
typealias ClubDiscoverOuterEvent = ClubPackage.ClubDiscoverOuterEvent
typealias ClubsView = ClubPackage.ClubsView
typealias ClubRowKind = ClubPackage.ClubRowKind
typealias ClubInvitesTexts = ClubPackage.ClubInvitesTexts
typealias CreateClubScreen = ClubPackage.CreateClubScreen
typealias CreateClubState = ClubPackage.CreateClubState
typealias EditClubProfileScreen = ClubPackage.EditClubProfileScreen
typealias CreateClubEvent = ClubPackage.CreateClubEvent
typealias CreateClubTexts = ClubPackage.CreateClubTexts
typealias HomeMode = ClubPackage.HomeMode
typealias PlaceSearchFields = ClubPackage.PlaceSearchFields
typealias PlaceSearchEvent = ClubPackage.PlaceSearchEvent
typealias PlaceView = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.PlaceView
typealias ClubInvite = ExportedKotlinPackages.io.github.solcott.activitytracker.data.clubs.ClubInvite
typealias ClubTexts = ClubPackage.ClubTexts
typealias ClubHeaderLook = ClubPackage.ClubHeaderLook
typealias ClubRowTexts = ClubPackage.ClubRowTexts
typealias ClubWeek = ClubPackage.ClubWeek
typealias ClubAction = ClubPackage.ClubAction
typealias ClubTab = ClubPackage.ClubTab
typealias ClubPageTexts = ClubPackage.ClubPageTexts
typealias ClubStatsTexts = ClubPackage.ClubStatsTexts
typealias ClubStatsContent = ClubPackage.ClubStatsContent
typealias ClubLeaderEntry = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.ClubLeaderEntry
typealias ClubInvitePeopleScreen = ClubPackage.ClubInvitePeopleScreen
typealias ClubInvitePeopleState = ClubPackage.ClubInvitePeopleState
typealias ClubInvitePeopleEvent = ClubPackage.ClubInvitePeopleEvent
typealias ClubSettingsScreen = ClubPackage.ClubSettingsScreen
typealias ClubSettingsState = ClubPackage.ClubSettingsState
typealias ClubSettingsEvent = ClubPackage.ClubSettingsEvent
typealias ClubSettingsTexts = ClubPackage.ClubSettingsTexts
typealias ClubRoleChange = ClubPackage.ClubRoleChange
typealias ClubRoleOption = ClubPackage.ClubRoleOption
typealias ClubSettingsPart = ClubPackage.ClubSettingsPart
typealias ClubSettingsPartOption = ClubPackage.ClubSettingsPartOption
typealias ClubSettingsArea = ClubPackage.ClubSettingsArea
typealias ClubInvitePeopleTexts = ClubPackage.ClubInvitePeopleTexts
typealias ClubInviteAction = ClubPackage.ClubInviteAction
typealias SentClubInvite = ExportedKotlinPackages.io.github.solcott.activitytracker.data.clubs.SentClubInvite
typealias ClubJoinRequest = ExportedKotlinPackages.io.github.solcott.activitytracker.data.clubs.ClubJoinRequest
typealias ClubMemberView = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.ClubMemberView
// Club discussions (clubs/club-discussions): the club page's Discussions, the New thread sheet and a thread's page.
typealias ClubDiscussionTexts = ClubPackage.ClubDiscussionTexts
typealias ClubThreadDraft = ClubPackage.ClubThreadDraft
typealias ClubThreadDraftEvent = ClubPackage.ClubThreadDraftEvent
typealias ClubThreadMenuOption = ClubPackage.ClubThreadMenuOption
typealias ClubThreadScreen = ClubPackage.ClubThreadScreen
typealias ClubThreadState = ClubPackage.ClubThreadState
typealias ClubThreadPage = ClubPackage.ClubThreadPage
typealias ClubThreadPhoto = ClubPackage.ClubThreadPhoto
typealias ClubThreadEvent = ClubPackage.ClubThreadEvent
typealias ClubThreadView = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.ClubThreadView
typealias ClubThreadEmbedView = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.ClubThreadEmbedView
// Club moderation (clubs/club-moderation): a club's review, what its moderators answer, and what members and authors see of its labels.
typealias ClubReviewScreen = ClubPackage.ClubReviewScreen
typealias ClubReviewState = ClubPackage.ClubReviewState
typealias ClubReviewEvent = ClubPackage.ClubReviewEvent
typealias ClubModerationTexts = ClubPackage.ClubModerationTexts
typealias OpenReport = ClubPackage.OpenReport
// Looking after trails (clubs/trail-stewards): Our trails and its status sheet, Manage club's Stewardship section and domain setup, and
// the application.
typealias ClubTrailRow = ClubPackage.ClubTrailRow
typealias ClubTrailGroups = ClubPackage.ClubTrailGroups
typealias ClubRaceTrails = ClubPackage.ClubRaceTrails
typealias TrailPick = ClubPackage.TrailPick
typealias TrailStatusSheet = ClubPackage.TrailStatusSheet
typealias TrailStatusEvent = ClubPackage.TrailStatusEvent
typealias ClubStewardTexts = ClubPackage.ClubStewardTexts
typealias StewardshipSection = ClubPackage.StewardshipSection
typealias DomainSetup = ClubPackage.DomainSetup
typealias StewardshipApplicationScreen = ClubPackage.StewardshipApplicationScreen
typealias StewardshipApplicationState = ClubPackage.StewardshipApplicationState
typealias StewardshipApplicationEvent = ClubPackage.StewardshipApplicationEvent
typealias ApplicationTrail = ClubPackage.ApplicationTrail
typealias DomainText = TextPackage.DomainText
typealias ReviewSubject = ClubPackage.ReviewSubject
typealias ReviewSubjectKind = ClubPackage.ReviewSubjectKind
typealias ReviewReason = ClubPackage.ReviewReason
typealias ReviewNote = ClubPackage.ReviewNote
typealias ReviewHistoryEntry = ClubPackage.ReviewHistoryEntry
typealias ReviewDetail = ClubPackage.ReviewDetail
typealias ReviewConfirm = ClubPackage.ReviewConfirm
typealias ModerationNotice = ClubPackage.ModerationNotice
typealias AppealState = ClubPackage.AppealState
typealias ClubThreadShown = ClubPackage.ClubThreadShown
typealias ClubLabels = ClubPackage.ClubLabels
typealias ReviewAnswer = ExportedKotlinPackages.io.github.solcott.activitytracker.data.clubs.ReviewAnswer
typealias ClubReportsWaiting = ExportedKotlinPackages.io.github.solcott.activitytracker.data.clubs.ClubReportsWaiting
// Club events (clubs/club-events): the club page's Events, an event's page and its form, Coming up and the calendar feed.
typealias ClubEventScreen = ClubPackage.ClubEventScreen
typealias ClubEventState = ClubPackage.ClubEventState
typealias ClubEventEvent = ClubPackage.ClubEventEvent
typealias ClubEventPage = ClubPackage.ClubEventPage
typealias ClubEventConfirm = ClubPackage.ClubEventConfirm
typealias ClubEventEditScreen = ClubPackage.ClubEventEditScreen
typealias ClubEventEditState = ClubPackage.ClubEventEditState
typealias ClubEventEditEvent = ClubPackage.ClubEventEditEvent
typealias PaceGroupField = ClubPackage.PaceGroupField
typealias EventRouteChoice = ClubPackage.EventRouteChoice
typealias ClubEventTexts = ClubPackage.ClubEventTexts
typealias EventDateText = ClubPackage.EventDateText
typealias RsvpAnswer = ExportedKotlinPackages.io.github.solcott.activitytracker.data.clubs.RsvpAnswer
typealias ClubEventView = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.ClubEventView
typealias ClubEventAttendee = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.ClubEventAttendee
typealias PaceGroupView = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.PaceGroupView
typealias UpcomingClubEvent = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.UpcomingClubEvent
typealias ActivityClubEvent = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.ActivityClubEvent
// Races (clubs/race-events, segments/race-boards): a race's parts of its event page, its board, Edit event's Race card and the activity's
// Race card, and the lexicon views they draw.
typealias RaceBoardScreen = ClubPackage.RaceBoardScreen
typealias RaceBoardState = ClubPackage.RaceBoardState
typealias RaceBoardEvent = ClubPackage.RaceBoardEvent
typealias RaceBoardMeta = ClubPackage.RaceBoardMeta
typealias RaceBoardFilterFields = ClubPackage.RaceBoardFilterFields
typealias RaceTexts = ClubPackage.RaceTexts
typealias RaceBand = ClubPackage.RaceBand
typealias RaceCourseLine = ClubPackage.RaceCourseLine
typealias RaceCourseField = ClubPackage.RaceCourseField
typealias RaceChoiceTexts = ClubPackage.RaceChoiceTexts
// Course grants (segments/trail-updates): the Race card's Course closures row and sheet.
typealias CourseGrantTexts = ClubPackage.CourseGrantTexts
typealias CourseCrossingRow = ClubPackage.CourseCrossingRow
typealias ActivityRaceCard = DetailPackage.ActivityRaceCard
typealias RaceView = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.RaceView
typealias RaceEntry = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.RaceEntry
typealias RaceFinish = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.RaceFinish
typealias RaceViewerState = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.RaceViewerState
typealias RaceSegmentView = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.RaceSegmentView
typealias ActivityRace = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.ActivityRace

// Activity invites (feed/activity-invites): accepting one and the owner's Add people, and the lexicon views they list.
typealias InvitesPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.invites
typealias ActivityInvitesTexts = InvitesPackage.ActivityInvitesTexts
typealias AddPeopleScreen = InvitesPackage.AddPeopleScreen
typealias AddPeopleState = InvitesPackage.AddPeopleState
typealias AddPeopleEvent = InvitesPackage.AddPeopleEvent
typealias AddPeopleTexts = InvitesPackage.AddPeopleTexts
typealias ClubView = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.ClubView
typealias ClubViewBasic = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
typealias ClubRuleView = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.ClubRuleView
typealias InviteView = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.InviteView
typealias InviteeView = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.InviteeView

// Text, icons and loading rules chosen in Kotlin (dev/shared-display-text), and the types they take.
typealias AppPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app
typealias TextPackage = AppPackage.text
typealias AppText = TextPackage.AppText
typealias TextSource = TextPackage.TextSource
typealias StatText = TextPackage.StatText
typealias LabelText = TextPackage.LabelText
typealias InboxCountTexts = TextPackage.InboxCountTexts
typealias HighlightLine = TextPackage.HighlightLine
typealias OrganizationTexts = TextPackage.OrganizationTexts
typealias BrandNotice = TextPackage.BrandNotice
typealias ErrorTexts = TextPackage.ErrorTexts
typealias ChoiceOption = TextPackage.ChoiceOption
typealias ExplanationText = TextPackage.ExplanationText
typealias SportImages = AppPackage.icon.SportImages
typealias UiError = AppPackage.UiError
typealias VisibilityFields = AppPackage.visibility.VisibilityFields
typealias VisibilityEvent = AppPackage.visibility.VisibilityEvent
typealias CategoryVisibility = AppPackage.visibility.CategoryVisibility
typealias VisibilityTexts = AppPackage.visibility.VisibilityTexts
typealias AudienceIcon = AppPackage.visibility.AudienceIcon
typealias StatusMark = AppPackage.ui.StatusMark
typealias StatusKind = AppPackage.ui.StatusKind
typealias DetailsSummary = AppPackage.visibility.DetailsSummary
typealias DetailsSummaryLine = AppPackage.visibility.DetailsSummaryLine
typealias ContentShown = AppPackage.ContentShown
typealias PagedShown = AppPackage.PagedShown
typealias SignInAgainNotice = AppPackage.SignInAgainNotice
typealias LoginTexts = LoginPackage.LoginTexts
typealias UnitSystem = ExportedKotlinPackages.io.github.solcott.activitytracker.data.units.UnitSystem
typealias KotlinActivityType = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app.ActivityType
typealias KotlinContentState = ExportedKotlinPackages.io.github.solcott.uistate.ContentState
typealias KotlinPagedState = ExportedKotlinPackages.io.github.solcott.uistate.PagedState
typealias LoadStatus = ExportedKotlinPackages.io.github.solcott.uistate.LoadStatus
typealias DataError = ExportedKotlinPackages.io.github.solcott.dataresult.DataError

// The gear editors (ios-native-gear-editors): the item and collection forms, what they say and limit, the type sheets' groups, and the
// photo and date types their events carry.
typealias EditGearScreen = GearPackage.EditGearScreen
typealias EditGearState = GearPackage.EditGearState
typealias EditGearEvent = GearPackage.EditGearEvent
typealias EditGearCollectionScreen = GearPackage.EditGearCollectionScreen
typealias EditGearCollectionState = GearPackage.EditGearCollectionState
typealias EditGearCollectionEvent = GearPackage.EditGearCollectionEvent
typealias EditGearTexts = GearPackage.EditGearTexts
typealias EditGearLimits = GearPackage.EditGearLimits
typealias GearKindOption = GearPackage.GearKindOption
typealias GearPhoto = GearPackage.GearPhoto
typealias GearMountedOn = GearPackage.GearMountedOn
typealias GearCollectionChoice = GearPackage.GearCollectionChoice
typealias PickedPhoto = AppPackage.edit.PickedPhoto
typealias SportTypeGroups = AppPackage.sport.SportTypeGroups
typealias SportTypeGroup = AppPackage.sport.SportTypeGroup
typealias SportTypeRow = AppPackage.sport.SportTypeRow
typealias SportTypeSearch = AppPackage.sport.SportTypeSearch
typealias KotlinLocalDate = ExportedKotlinPackages.kotlinx.datetime.LocalDate
typealias KotlinByteString = ExportedKotlinPackages.kotlinx.io.bytestring.ByteString

// The upload queue (data/upload-queue): its contract, the queue model from `:core-data` it shows, the shared length of time and day
// words, and the Kotlin clock types a `ShownClock` gives them.
typealias UploadsPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.uploads
typealias UploadsScreen = UploadsPackage.UploadsScreen
typealias UploadsState = UploadsPackage.UploadsState
typealias UploadsEvent = UploadsPackage.UploadsEvent
typealias UploadsTexts = UploadsPackage.UploadsTexts
typealias UploadImportTexts = UploadsPackage.UploadImportTexts
typealias UploadActivityPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.data.activity
typealias UploadQueueView = UploadActivityPackage.UploadQueueView
typealias UploadImport = UploadActivityPackage.UploadImport
typealias UploadItem = UploadActivityPackage.UploadItem
typealias RejectedChange = UploadActivityPackage.RejectedChange
typealias ImportSaveStopped = UploadActivityPackage.ImportSaveStatus.Stopped
typealias DurationText = TextPackage.DurationText
typealias DayText = TextPackage.DayText
typealias KotlinInstant = ExportedKotlinPackages.kotlin.time.Instant
typealias KotlinTimeZone = ExportedKotlinPackages.kotlinx.datetime.TimeZone

// The segment lists (ios-native-segment-lists): Starred segments, a segment's leaderboard and Mayors, a dive site's Regulars, the lexicon
// entries they list, and the board choices and texts both UIs ask.
typealias SegmentPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.segment
typealias StarredSegmentsScreen = SegmentPackage.StarredSegmentsScreen
typealias StarredSegmentsState = SegmentPackage.StarredSegmentsState
typealias StarredSegmentsEvent = SegmentPackage.StarredSegmentsEvent
typealias StarredSegment = SegmentPackage.StarredSegment
typealias BoardFilterFields = SegmentPackage.BoardFilterFields
typealias BoardFilterEvent = SegmentPackage.BoardFilterEvent
typealias SegmentLeaderboardScreen = SegmentPackage.SegmentLeaderboardScreen
typealias SegmentLeaderboardState = SegmentPackage.SegmentLeaderboardState
typealias SegmentLeaderboardEvent = SegmentPackage.SegmentLeaderboardEvent
typealias SegmentMayorsScreen = SegmentPackage.SegmentMayorsScreen
typealias SegmentMayorsState = SegmentPackage.SegmentMayorsState
typealias SegmentMayorsEvent = SegmentPackage.SegmentMayorsEvent
typealias SitePackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.site
typealias SiteRegularsScreen = SitePackage.SiteRegularsScreen
typealias SiteRegularsState = SitePackage.SiteRegularsState
typealias SiteRegularsEvent = SitePackage.SiteRegularsEvent
typealias LexiconAppPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.app
typealias SegmentView = LexiconAppPackage.SegmentView
typealias OfficialPhotoView = LexiconAppPackage.OfficialPhotoView
typealias LeaderboardEntry = LexiconAppPackage.LeaderboardEntry
typealias MayorEntry = LexiconAppPackage.MayorEntry
typealias SiteRegularEntry = LexiconAppPackage.SiteRegularEntry
typealias SiteViewerVisits = LexiconAppPackage.SiteViewerVisits
typealias AtUri = ExportedKotlinPackages.io.github.solcott.activitytracker.lexicon.AtUri
typealias SegmentBoardTexts = SegmentPackage.SegmentBoardTexts
typealias StarredSegmentsTexts = SegmentPackage.StarredSegmentsTexts
typealias SiteRegularsTexts = SitePackage.SiteRegularsTexts
typealias BoardChoice = AppPackage.boards.BoardChoice
typealias BoardLeader = AppPackage.boards.BoardLeader
typealias RowGap = AppPackage.boards.RowGap
typealias BoardOption = AppPackage.boards.BoardOption
typealias RankBoardTexts = AppPackage.boards.RankBoardTexts
// Edit profile (profile/private-details): its contract, what it says, limits and offers, and the detail groups its sections are for.
typealias EditProfileScreen = ProfilePackage.EditProfileScreen
typealias EditProfileState = ProfilePackage.EditProfileState
typealias EditProfileEvent = ProfilePackage.EditProfileEvent
typealias EditProfileTexts = ProfilePackage.EditProfileTexts
typealias EditProfileLimits = ProfilePackage.EditProfileLimits
typealias ProfilePortrait = ProfilePackage.ProfilePortrait
typealias PortraitLayout = ProfilePackage.PortraitLayout
typealias PortraitForm = ProfilePackage.PortraitForm
typealias AvatarImage = ProfilePackage.AvatarImage
typealias GenderChoices = ProfilePackage.GenderChoices
typealias CountrySearch = ProfilePackage.CountrySearch
typealias CountryName = ProfilePackage.CountryName
typealias DetailGroup = ExportedKotlinPackages.io.github.solcott.activitytracker.data.profile.DetailGroup

// The activity card (ui/ios-design-system) and the first page drawn with it, a batch import's (feed/import-cards): what a card shows,
// the lexicon view it shows, the route it places and the shared list events it sends.
typealias ActivityListPackage = AppPackage.activitylist
typealias ActivityCardContent = ActivityListPackage.ActivityCardContent
typealias ActivityListEvent = ActivityListPackage.ActivityListEvent
typealias LockLine = ActivityListPackage.LockLine
// Its effort picture and the parts it is drawn from (feed/effort-pictures).
typealias EffortPicture = ActivityListPackage.EffortPicture
typealias SetsPicture = ActivityListPackage.SetsPicture
typealias ExerciseRow = ActivityListPackage.ExerciseRow
typealias SetBlock = ActivityListPackage.SetBlock
typealias BarsPicture = ActivityListPackage.BarsPicture
typealias PictureBar = ActivityListPackage.PictureBar
typealias RoutesPicture = ActivityListPackage.RoutesPicture
typealias EffortRouteLine = ActivityListPackage.RouteLine
typealias CardCount = ActivityListPackage.CardCount
typealias CardPreviewOption = ActivityListPackage.CardPreviewOption
typealias CardRunRow = ActivityListPackage.CardRunRow
typealias NoticeText = AppPackage.moderation.NoticeText
typealias Revealed = AppPackage.moderation.Revealed
typealias LabeledText = TextPackage.LabeledText
typealias MediaPhoto = AppPackage.media.MediaItem.Photo
typealias RouteShape = AppPackage.RouteShape
typealias RoutePiece = AppPackage.RoutePiece
typealias RouteBreak = AppPackage.RouteBreak
typealias ShapePoint = AppPackage.ShapePoint
typealias ActivityView = LexiconAppPackage.ActivityView
typealias FeedPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.feed
typealias ImportBatchScreen = FeedPackage.ImportBatchScreen
typealias ImportBatchState = FeedPackage.ImportBatchState
typealias ImportBatchEvent = FeedPackage.ImportBatchEvent
typealias ImportBatchTexts = FeedPackage.ImportBatchTexts
typealias ImportBatchMonth = FeedPackage.ImportBatchMonth

// The presenter host's sub-screens (ios-host-subcircuits): a record's SubCircuit, its state and outer events, and the feed's filter bar,
// the first drawn from one (`FeedFilterBar`).
typealias HostSubRecord = HostPackage.HostSubRecord
typealias SubCircuitUiState = ExportedKotlinPackages.com.slack.circuit.subcircuit.SubCircuitUiState
typealias SubCircuitOuterEvent = ExportedKotlinPackages.com.slack.circuit.subcircuit.SubCircuitOuterEvent
typealias FeedFilterPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.feedfilter
typealias FeedFilterScreen = FeedFilterPackage.FeedFilterScreen
typealias FeedFilterState = FeedFilterPackage.FeedFilterState
typealias FeedFilterEvent = FeedFilterPackage.FeedFilterEvent
typealias FeedFilterOuterEvent = FeedFilterPackage.FeedFilterOuterEvent
typealias FeedFilter = FeedFilterPackage.FeedFilter
typealias FeedFilterTexts = FeedFilterPackage.FeedFilterTexts
typealias DateRange = FeedFilterPackage.DateRange
typealias DateRangeChoice = FeedFilterPackage.DateRangeChoice
typealias TypePickerState = FeedFilterPackage.TypePickerState
typealias CategorySelection = FeedFilterPackage.CategorySelection
typealias CustomRangeState = FeedFilterPackage.CustomRangeState
typealias FeedFilterSelection = FeedFilterPackage.Selection
typealias SportCategory = ExportedKotlinPackages.io.github.solcott.activitytracker.data.sport.SportCategory

// The gear item page (gear/gear-usage, gear/gear-components): its contract, what it says, and the lexicon views it shows. The lexicon's
// `GearView` is `LexiconGearView` here, beside the page's `GearItemView`.
typealias GearScreen = GearPackage.GearScreen
typealias GearState = GearPackage.GearState
typealias GearEvent = GearPackage.GearEvent
typealias GearPage = GearPackage.GearPage
typealias GearPageTexts = GearPackage.GearPageTexts
typealias GearLedger = GearPackage.GearLedger
typealias GearYearBar = GearPackage.GearYearBar
typealias GearSportRow = GearPackage.GearSportRow
typealias GearMountPicker = GearPackage.GearMountPicker
typealias GearMountCandidate = GearPackage.GearMountCandidate
typealias LexiconGearView = LexiconAppPackage.GearView
typealias GearComponent = LexiconAppPackage.GearComponent
typealias GearMountView = LexiconAppPackage.GearMountView

// The profile (ios-native-profile): its contract, what it says and which actions it shows, and the lexicon and moderation types its
// header reads.
typealias ProfileScreen = ProfilePackage.ProfileScreen
typealias SharedProfileScreen = ProfilePackage.SharedProfileScreen
typealias ProfileState = ProfilePackage.ProfileState
typealias ProfileEvent = ProfilePackage.ProfileEvent
typealias ProfileTexts = ProfilePackage.ProfileTexts
typealias ProfileActions = ProfilePackage.ProfileActions
typealias FollowLabel = ProfilePackage.FollowLabel
typealias ProfileEntry = ProfilePackage.ProfileEntry
typealias ProfileFact = ProfilePackage.ProfileFact
typealias ProfileFactKind = ProfilePackage.ProfileFactKind
typealias ProfileCount = ProfilePackage.ProfileCount
typealias ProfileSport = ProfilePackage.ProfileSport
typealias ProfileOrganization = ProfilePackage.ProfileOrganization
typealias ProfileView = LexiconAppPackage.ProfileView
typealias ProfileDetails = LexiconAppPackage.ProfileDetails
typealias BlurReason = ExportedKotlinPackages.io.github.solcott.activitytracker.data.moderation.BlurReason
typealias ModerationDecision = ExportedKotlinPackages.io.github.solcott.activitytracker.data.moderation.ModerationDecision
typealias ModerationTexts = AppPackage.moderation.ModerationTexts

// Posts (ios-native-post-card): the post card's content and events, the quote sheet, the comment list, the post page and the quotes
// list, the comments block and Comments screen, and the profile's Posts tab. Kotlin's loaded `PostPage` is `LoadedPostPage` here, beside the native `PostPage` view.
typealias PostsPackage = AppPackage.posts
typealias PostPackage = AppPackage.post
typealias InteractionsPackage = AppPackage.interactions
typealias PostView = LexiconAppPackage.PostView
typealias RepostedPostView = LexiconAppPackage.RepostedPostView
typealias ReasonRepost = LexiconAppPackage.ReasonRepost
typealias CommentView = LexiconAppPackage.CommentView
typealias NotificationItem = LexiconAppPackage.NotificationItem
typealias ClubEventUpdate = LexiconAppPackage.ClubEventUpdate
typealias PostCardContent = PostsPackage.PostCardContent
typealias PostEvent = PostsPackage.PostEvent
typealias QuoteFields = PostsPackage.QuoteFields
typealias QuoteEvent = PostsPackage.QuoteEvent
typealias QuoteSheetTexts = PostsPackage.QuoteSheetTexts
typealias CommentsState = InteractionsPackage.CommentsState
typealias CommentEvent = InteractionsPackage.CommentEvent
typealias CommentsTexts = InteractionsPackage.CommentsTexts
typealias CommentRow = InteractionsPackage.CommentRow
typealias CommentRowKind = InteractionsPackage.CommentRowKind
typealias CommentMenuItem = InteractionsPackage.CommentMenuItem
typealias CommentConfirmation = InteractionsPackage.CommentConfirmation
typealias CommentAction = InteractionsPackage.CommentAction
typealias MentionsPackage = AppPackage.mentions
typealias MentionText = MentionsPackage.MentionText
typealias MentionLink = MentionsPackage.MentionLink
typealias MentionPickerState = MentionsPackage.MentionPickerState
typealias MentionRow = MentionsPackage.MentionRow
typealias MentionEvent = MentionsPackage.MentionEvent
typealias LikesList = InteractionsPackage.LikesList
typealias LikesListEvent = InteractionsPackage.LikesListEvent
typealias CommentsPreview = InteractionsPackage.CommentsPreview
typealias CommentPreviewRow = InteractionsPackage.CommentPreviewRow
typealias CommentsPreviewEvent = InteractionsPackage.CommentsPreviewEvent
typealias CommentsPackage = AppPackage.comments
typealias CommentsScreen = CommentsPackage.CommentsScreen
typealias CommentsScreenState = CommentsPackage.CommentsScreenState
typealias CommentsScreenEvent = CommentsPackage.CommentsScreenEvent
typealias CommentsPage = CommentsPackage.CommentsPage
typealias PostPageScreen = PostPackage.PostPageScreen
typealias SharedPostScreen = PostPackage.SharedPostScreen
typealias PostPageState = PostPackage.PostPageState
typealias PostPageEvent = PostPackage.PostPageEvent
typealias LoadedPostPage = PostPackage.PostPage
typealias PostPageTexts = PostPackage.PostPageTexts
typealias PostQuotesScreen = PostPackage.PostQuotesScreen
typealias PostQuotesState = PostPackage.PostQuotesState
typealias PostQuotesEvent = PostPackage.PostQuotesEvent
typealias ProfileTab = ProfilePackage.ProfileTab
typealias ProfileTabOption = ProfilePackage.ProfileTabOption

// The report sheet and the place-name sheet (ios-native-report-sheet): sheet sub-screens a native page shows (`reporting(_:)`,
// `placeNames(_:)`), their carriers, and what they say.
typealias ReportPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.report
typealias ReportScreen = ReportPackage.ReportScreen
typealias ReportState = ReportPackage.ReportState
typealias ReportEvent = ReportPackage.ReportEvent
typealias ReportOuterEvent = ReportPackage.ReportOuterEvent
typealias ReportTexts = ReportPackage.ReportTexts
typealias ReportReasonChoice = ReportPackage.ReportReasonChoice
typealias Reporting = ReportPackage.Reporting
typealias ReportingEvent = ReportPackage.ReportingEvent
typealias BlockOffer = ReportPackage.BlockOffer
typealias ReportDestination = ReportPackage.ReportDestination

// Sensors (record/sensors): Settings' page and Record's sheet, one contract.
typealias SensorsPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.sensors
typealias SensorsScreen = SensorsPackage.SensorsScreen
typealias SensorsSheet = SensorsPackage.SensorsSheet
typealias SensorsState = SensorsPackage.SensorsState
typealias SensorsEvent = SensorsPackage.SensorsEvent
typealias SensorsOuterEvent = SensorsPackage.SensorsOuterEvent
typealias SensorsTexts = SensorsPackage.SensorsTexts
typealias SensorGroup = SensorsPackage.SensorGroup
typealias PairedSensorRow = SensorsPackage.PairedSensorRow
typealias FoundSensorRow = SensorsPackage.FoundSensorRow
typealias SensorKind = ExportedKotlinPackages.io.github.solcott.activitytracker.location.SensorKind
typealias ReportReason = ExportedKotlinPackages.io.github.solcott.activitytracker.data.moderation.ReportReason
typealias NamesPackage = AppPackage.names
typealias ProposePlaceNameScreen = NamesPackage.ProposePlaceNameScreen
typealias ProposePlaceNameState = NamesPackage.ProposePlaceNameState
typealias ProposePlaceNameEvent = NamesPackage.ProposePlaceNameEvent
typealias ProposePlaceNameOuterEvent = NamesPackage.ProposePlaceNameOuterEvent
typealias ProposePlaceNameTexts = NamesPackage.ProposePlaceNameTexts
typealias PlaceNameFields = NamesPackage.PlaceNameFields
typealias PlaceNameEvent = NamesPackage.PlaceNameEvent
typealias ShareLimit = NamesPackage.ShareLimit

// The feed (ios-native-feed): its contract, what it says and offers, the timeline's items and the import card they hold, and the
// upload summary its rows show.
typealias FeedScreen = FeedPackage.FeedScreen
typealias FeedState = FeedPackage.FeedState
typealias FeedEvent = FeedPackage.FeedEvent
typealias FeedScope = FeedPackage.FeedScope
typealias FeedTexts = FeedPackage.FeedTexts
typealias FeedSide = FeedPackage.FeedSide
typealias FeedSideTexts = FeedPackage.FeedSideTexts
typealias FeedScopeOption = FeedPackage.FeedScopeOption
typealias FeedUploadTexts = FeedPackage.FeedUploadTexts
typealias FeedAddChoice = FeedPackage.FeedAddChoice
typealias ImportCardTexts = FeedPackage.ImportCardTexts
typealias TimelineItem = LexiconAppPackage.TimelineItem
typealias ImportCardView = LexiconAppPackage.ImportCardView
typealias CardRoute = LexiconAppPackage.CardRoute
typealias UploadSummary = UploadActivityPackage.UploadSummary

// The app shells (ui/app-shell): Add's choices and the shell's colours, the Your week card's texts and the week they're read from, and
// the athlete's avatar for the You tab.
typealias ShellAddChoices = AppPackage.shell.ShellAddChoices
typealias ShellAddChoice = AppPackage.shell.ShellAddChoice
typealias ShellAddKind = AppPackage.shell.ShellAddKind
typealias ShellPalette = ExportedKotlinPackages.io.github.solcott.activitytracker.data.layout.ShellPalette
typealias SkyPalette = ExportedKotlinPackages.io.github.solcott.activitytracker.data.layout.SkyPalette
typealias SkyRanges = ExportedKotlinPackages.io.github.solcott.activitytracker.data.layout.SkyRanges
typealias ClubRidge = ExportedKotlinPackages.io.github.solcott.activitytracker.data.layout.ClubRidge
typealias SkyWeekTexts = AppPackage.week.SkyWeekTexts
typealias SkyDayText = AppPackage.week.SkyDayText
typealias YourWeekTexts = AppPackage.week.YourWeekTexts
typealias WeekBar = AppPackage.week.WeekBar
typealias WeekDayWhen = AppPackage.week.WeekDayWhen
typealias WeekSummary = ExportedKotlinPackages.io.github.solcott.activitytracker.data.activity.WeekSummary
typealias ShownWeek = HostPackage.ShownWeek
typealias ShownAvatar = HostPackage.ShownAvatar
typealias ShownRecording = HostPackage.ShownRecording
typealias ShownClubs = HostPackage.ShownClubs
typealias ShellAccessory = ExportedKotlinPackages.io.github.solcott.activitytracker.app.nav.ShellAccessory
typealias SidebarClub = ExportedKotlinPackages.io.github.solcott.activitytracker.data.clubs.SidebarClub

// Find athletes (ios-native-search): its contract and what it says; the left-elsewhere choice and what it says.
typealias SearchPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.search
typealias AthleteSearchScreen = SearchPackage.AthleteSearchScreen
typealias AthleteSearchState = SearchPackage.AthleteSearchState
typealias AthleteSearchEvent = SearchPackage.AthleteSearchEvent
typealias AthleteSearchTexts = SearchPackage.AthleteSearchTexts
typealias BlueskySuggestionsScreen = SearchPackage.BlueskySuggestionsScreen
typealias BlueskySuggestionsState = SearchPackage.BlueskySuggestionsState
typealias BlueskySuggestionsEvent = SearchPackage.BlueskySuggestionsEvent

// Onboarding (profile/onboarding) and the Bluesky suggestions the empty feed and Search show (graph/bluesky-suggestions).
typealias OnboardingPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.onboarding
typealias OnboardingScreen = OnboardingPackage.OnboardingScreen
typealias OnboardingState = OnboardingPackage.OnboardingState
typealias OnboardingEvent = OnboardingPackage.OnboardingEvent
typealias OnboardingTexts = OnboardingPackage.OnboardingTexts
typealias BlueskyGlimpse = PeoplePackage.BlueskyGlimpse
typealias BlueskyGlimpseEvent = PeoplePackage.BlueskyGlimpseEvent
typealias LeftElsewhereScreen = SettingsPackage.LeftElsewhereScreen
typealias LeftElsewhereState = SettingsPackage.LeftElsewhereState
typealias LeftElsewhereEvent = SettingsPackage.LeftElsewhereEvent
typealias LeftElsewhereTexts = SettingsPackage.LeftElsewhereTexts
// The route map and the dive site page (ios-native-map): what a map shows, the page's contract and what it and a place's names say.
typealias RouteMap = AppPackage.RouteMap
typealias MapLine = AppPackage.MapLine
typealias MapBreak = AppPackage.MapBreak
typealias MapBounds = AppPackage.MapBounds
typealias MapFrame = AppPackage.MapFrame
typealias LayoutSizes = AppPackage.layout.LayoutSizes
typealias RouteMarkerColors = AppPackage.layout.RouteMarkerColors
typealias MapInsets = AppPackage.MapInsets
typealias KotlinMapCircle = AppPackage.MapCircle
typealias RouteEnds = AppPackage.RouteEnds
typealias ShownRoute = AppPackage.ShownRoute
typealias GeoPoint = ExportedKotlinPackages.io.github.solcott.activitytracker.location.GeoPoint
typealias PlaceTexts = SegmentPackage.PlaceTexts
typealias CreatePlaceTexts = SegmentPackage.CreatePlaceTexts
typealias PlaceNameTexts = NamesPackage.PlaceNameTexts
typealias SiteScreen = SitePackage.SiteScreen
typealias SiteState = SitePackage.SiteState
typealias SiteEvent = SitePackage.SiteEvent
typealias SiteTexts = SitePackage.SiteTexts
typealias SitePageTexts = SitePackage.SitePageTexts
typealias VenuePageTexts = SitePackage.VenuePageTexts
typealias VenueSportRow = SitePackage.VenueSportRow
typealias SiteStrip = SitePackage.SiteStrip
typealias DiveSiteMonthRow = SitePackage.DiveSiteMonthRow
typealias SiteBrowseTexts = SitePackage.SiteBrowseTexts
typealias RegularsSummary = SitePackage.RegularsSummary
typealias SitePhoto = SitePackage.SitePhoto
typealias SiteView = LexiconAppPackage.SiteView
typealias DiveSiteConditions = LexiconAppPackage.DiveSiteConditions
typealias SegmentNameProposalView = LexiconAppPackage.SegmentNameProposalView
typealias SegmentNameAdoption = LexiconAppPackage.SegmentNameAdoption
// The interactive maps (ios-native-interactive-maps): the enlarged segment map, the many-segment map and Accept invite.
typealias SegmentMapScreen = SegmentPackage.SegmentMapScreen
typealias SegmentMapState = SegmentPackage.SegmentMapState
typealias SegmentMapEvent = SegmentPackage.SegmentMapEvent
typealias SegmentMapContent = SegmentPackage.SegmentMapContent
typealias SegmentCredit = SegmentPackage.SegmentCredit
typealias SegmentCreditTexts = SegmentPackage.SegmentCreditTexts
typealias CreditLine = SegmentPackage.CreditLine
typealias PathMediaTexts = SegmentPackage.PathMediaTexts
typealias SegmentBrowseTexts = SegmentPackage.SegmentBrowseTexts
typealias BrowseRow = SegmentPackage.BrowseRow
typealias PathScreen = SegmentPackage.PathScreen
typealias SharedPathScreen = SegmentPackage.SharedPathScreen
typealias PathState = SegmentPackage.PathState
typealias PathEvent = SegmentPackage.PathEvent
typealias PathContent = SegmentPackage.PathContent
typealias PathListItem = SegmentPackage.PathListItem
typealias PathTexts = SegmentPackage.PathTexts
typealias TrailDetail = SegmentPackage.TrailDetail
typealias TrailDetailGroup = SegmentPackage.TrailDetailGroup
typealias TrailTexts = SegmentPackage.TrailTexts
typealias TrailFields = SegmentPackage.TrailFields
typealias TrailSheet = SegmentPackage.TrailSheet
typealias SuggestionRow = SegmentPackage.SuggestionRow
typealias TrailPicker = SegmentPackage.TrailPicker
typealias TrailPickOption = SegmentPackage.TrailPickOption
typealias QuickCheck = SegmentPackage.QuickCheck
typealias QuickCheckRow = SegmentPackage.QuickCheckRow
typealias MissingDetail = SegmentPackage.MissingDetail
typealias VaryingSegment = SegmentPackage.VaryingSegment
typealias TrailEvent = SegmentPackage.TrailEvent
typealias SegmentGroupRow = SegmentPackage.SegmentGroupRow
typealias GroupSwitcher = SegmentPackage.GroupSwitcher
typealias GroupDirection = SegmentPackage.GroupDirection
typealias GroupSwitcherTexts = SegmentPackage.GroupSwitcherTexts
// Explore (places/explore): the tab's contract, its places and what it says.
typealias ExplorePackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.explore
typealias ExploreScreen = ExplorePackage.ExploreScreen
typealias ExploreState = ExplorePackage.ExploreState
typealias ExploreEvent = ExplorePackage.ExploreEvent
typealias ExploreTexts = ExplorePackage.ExploreTexts
typealias ExploreKind = ExplorePackage.ExploreKind
typealias ExploreChip = ExplorePackage.ExploreChip
typealias ExploreMenu = ExplorePackage.ExploreMenu
typealias ExplorePlace = ExplorePackage.ExplorePlace
typealias FoundPlace = ExplorePackage.FoundPlace
typealias MapPlaceMark = AppPackage.browse.MapPlaceMark
// Explore's map and search sub-state (`:app-common-api`, `app.browse`), its events and texts.
typealias BrowseList = AppPackage.browse.BrowseList
typealias NameScope = AppPackage.browse.NameScope
typealias MapBrowseState = AppPackage.browse.MapBrowseState
typealias MapBrowseEvent = AppPackage.browse.MapBrowseEvent
typealias MapBrowseTexts = AppPackage.browse.MapBrowseTexts
typealias BrowseSelection = AppPackage.browse.BrowseSelection
typealias BrowseMark = AppPackage.browse.BrowseMark
typealias PlaceLineEnd = AppPackage.browse.PlaceLineEnd
typealias ValueParts = AppPackage.browse.ValueParts
typealias SegmentsMap = AppPackage.SegmentsMap
typealias MapSegment = AppPackage.MapSegment
typealias MapSegmentRole = AppPackage.MapSegmentRole
typealias RatingLegendEntry = AppPackage.RatingLegendEntry
typealias TrailRating = SegmentPackage.TrailRating
typealias PlaceSign = SegmentPackage.PlaceSign
typealias PlaceSignWarning = SegmentPackage.PlaceSignWarning
typealias SignElevation = SegmentPackage.SignElevation
typealias PlaceSignLook = SegmentPackage.PlaceSignLook
// Lap tracks (segments/lap-tracks): the sign's lap tile, the shared track texts and an activity's Tracks rows.
typealias SignLap = SegmentPackage.SignLap
typealias TrackTexts = SegmentPackage.TrackTexts
typealias LapTimeFormat = SegmentPackage.LapTimeFormat
// Crags (sites/crags): the sign's grade tile and the shared climbing texts.
typealias SignGrades = SegmentPackage.SignGrades
typealias CragTexts = SegmentPackage.CragTexts
typealias CragPageTexts = SitePackage.CragPageTexts
typealias SignFigure = SegmentPackage.SignFigure
typealias SignRating = SegmentPackage.SignRating
typealias MapViewport = AppPackage.MapViewport
typealias MapCameraRequest = AppPackage.MapCameraRequest
// Amenities beside places (places/amenities, `:app-common-api`, `app.amenity`): a page's card and map marks, and their events.
typealias AmenityList = AppPackage.amenity.AmenityList
typealias AmenityRow = AppPackage.amenity.AmenityRow
typealias AmenityDetailLine = AppPackage.amenity.AmenityDetailLine
typealias AmenityMark = AppPackage.amenity.AmenityMark
typealias AmenityGlyph = AppPackage.amenity.AmenityGlyph
typealias AmenityEvent = AppPackage.amenity.AmenityEvent
typealias AcceptInviteScreen = InvitesPackage.AcceptInviteScreen
typealias AcceptInviteState = InvitesPackage.AcceptInviteState
typealias AcceptInviteEvent = InvitesPackage.AcceptInviteEvent
typealias AcceptInviteTexts = InvitesPackage.AcceptInviteTexts
// Charts and the segment page (ios-native-charts): what a chart shows and the shared rules behind it, the page's contract and what it says.
typealias LineChart = AppPackage.chart.LineChart
typealias LinePoint = AppPackage.chart.LinePoint
typealias ChartTick = AppPackage.chart.ChartTick
typealias ChartDot = AppPackage.chart.ChartDot
typealias ChartSpan = AppPackage.chart.ChartSpan
typealias ChartBreakMark = AppPackage.chart.ChartBreakMark
typealias ChartAxis = ExportedKotlinPackages.io.github.solcott.activitytracker.data.chart.ChartAxis
typealias ZoneTone = ExportedKotlinPackages.io.github.solcott.activitytracker.data.chart.ZoneTone
typealias BandStop = ExportedKotlinPackages.io.github.solcott.activitytracker.data.chart.BandStop
typealias PixelSpan = ExportedKotlinPackages.io.github.solcott.activitytracker.data.chart.PixelSpan
typealias ChartBreakLabel = ExportedKotlinPackages.io.github.solcott.activitytracker.data.chart.ChartBreakLabel
typealias SegmentScreen = SegmentPackage.SegmentScreen
typealias SharedSegmentScreen = SegmentPackage.SharedSegmentScreen
typealias SegmentState = SegmentPackage.SegmentState
typealias SegmentEvent = SegmentPackage.SegmentEvent
typealias SegmentPageTexts = SegmentPackage.SegmentPageTexts
typealias SegmentProfile = SegmentPackage.SegmentProfile
typealias MayorSummary = SegmentPackage.MayorSummary
typealias LeaderboardSummary = SegmentPackage.LeaderboardSummary
typealias SegmentTrail = SegmentPackage.SegmentTrail
typealias SegmentTexts = SegmentPackage.SegmentTexts
typealias EffortTexts = SegmentPackage.EffortTexts
typealias EffortMark = SegmentPackage.EffortMark
typealias EffortMarkKind = SegmentPackage.EffortMarkKind
typealias EffortView = LexiconAppPackage.EffortView
// Trail reports (segments/trail-reports): the Segment page's Conditions card and report sheet, the reports list, the photo viewer and the
// Trail page's card. Their sheet, fields and event are named apart from the moderation report sheet's.
typealias TrailReportFields = SegmentPackage.ReportFields
typealias TrailReportEvent = SegmentPackage.ReportEvent
typealias TrailReportSheet = SegmentPackage.ReportSheet
typealias TrailAddPhotos = SegmentPackage.AddPhotos
typealias ConditionsCard = SegmentPackage.ConditionsCard
typealias OfficialStatusBand = SegmentPackage.OfficialStatusBand
typealias ReportNote = SegmentPackage.ReportNote
typealias PhotoThumb = SegmentPackage.PhotoThumb
typealias TagToggle = SegmentPackage.TagToggle
typealias ConditionCell = SegmentPackage.ConditionCell
typealias TagGroup = SegmentPackage.TagGroup
typealias WaterStepper = SegmentPackage.WaterStepper
typealias SignSpot = SegmentPackage.SignSpot
typealias SpotGlyph = SegmentPackage.SpotGlyph
// A whitewater section's class tile, flow block and texts (segments/whitewater-sections).
typealias SignClass = SegmentPackage.SignClass
typealias RiverFlowBlock = SegmentPackage.RiverFlowBlock
typealias FlowBar = SegmentPackage.FlowBar
typealias RiverTexts = SegmentPackage.RiverTexts
// An indoor venue's glyphs, sign chips and texts (sites/venues).
typealias VenueGlyph = SegmentPackage.VenueGlyph
typealias SignChip = SegmentPackage.SignChip
typealias VenueTexts = SegmentPackage.VenueTexts
typealias ReportPhotoChoice = SegmentPackage.ReportPhotoChoice
typealias RidePhotos = SegmentPackage.RidePhotos
typealias RidePhoto = SegmentPackage.RidePhoto
typealias TrailReportTexts = SegmentPackage.TrailReportTexts
typealias TrailReportsScreen = SegmentPackage.TrailReportsScreen
typealias SiteReportsScreen = SegmentPackage.SiteReportsScreen
typealias SiteReportPhotosScreen = SegmentPackage.SiteReportPhotosScreen
typealias TrailReportsState = SegmentPackage.TrailReportsState
typealias TrailReportsEvent = SegmentPackage.TrailReportsEvent
typealias TrailReportRow = SegmentPackage.TrailReportRow
typealias TrailPhotosScreen = SegmentPackage.TrailPhotosScreen
typealias TrailPhotosState = SegmentPackage.TrailPhotosState
typealias TrailPhotosEvent = SegmentPackage.TrailPhotosEvent
typealias TrailPhotoPage = SegmentPackage.TrailPhotoPage
typealias PathConditionsCard = SegmentPackage.PathConditionsCard
typealias PathConditionRow = SegmentPackage.PathConditionRow
// A trail's steward on the Trail and Segment pages (segments/trail-updates).
typealias StewardLine = SegmentPackage.StewardLine
typealias StewardCard = SegmentPackage.StewardCard
typealias StewardNotice = SegmentPackage.StewardNotice
typealias WorkdayStrip = SegmentPackage.WorkdayStrip
typealias TrailStatusLine = SegmentPackage.TrailStatusLine
typealias TrailStewardTexts = SegmentPackage.TrailStewardTexts
typealias MapSegmentLine = AppPackage.MapSegmentLine
// The activity page (ios-native-activity-page): its contract, what its figures, cards, zones, laps and own lines say, and its menu.
typealias DetailPackage = AppPackage.detail
typealias ActivityDetailScreen = DetailPackage.ActivityDetailScreen
typealias SharedActivityScreen = DetailPackage.SharedActivityScreen
typealias ActivityDetailState = DetailPackage.ActivityDetailState
typealias ActivityDetailPage = DetailPackage.ActivityDetailPage
typealias ActivityDetailEvent = DetailPackage.ActivityDetailEvent
// The Bluesky composer (feed/bluesky-cross-post): the sheet's sub-screen and its words.
typealias BlueskyComposeScreen = DetailPackage.BlueskyComposeScreen
typealias BlueskyComposeState = DetailPackage.BlueskyComposeState
typealias BlueskyComposeEvent = DetailPackage.BlueskyComposeEvent
typealias BlueskyComposeOuterEvent = DetailPackage.BlueskyComposeOuterEvent
typealias BlueskyComposeTexts = DetailPackage.BlueskyComposeTexts
typealias BlueskyPostRow = DetailPackage.BlueskyPostRow
typealias BlueskyCardPreview = DetailPackage.BlueskyCardPreview
typealias ActivityPageContent = DetailPackage.ActivityPageContent
typealias ActivityPageTexts = DetailPackage.ActivityPageTexts
typealias SitesReachedTexts = DetailPackage.SitesReachedTexts
typealias SiteReachedRow = DetailPackage.SiteReachedRow
typealias ActivityMenuItem = DetailPackage.ActivityMenuItem
typealias ActivityMenuAction = DetailPackage.ActivityMenuAction
typealias ActivityDeleteChoice = DetailPackage.ActivityDeleteChoice
typealias ActivityManage = DetailPackage.ActivityManage
typealias ActivityExportState = DetailPackage.ActivityExportState
typealias ActivityCharts = DetailPackage.ActivityCharts
typealias OwnGroupState = DetailPackage.OwnGroupState
typealias CombineSuggestionState = DetailPackage.CombineSuggestionState
typealias Figure = DetailPackage.Figure
typealias FigureValue = DetailPackage.FigureValue
typealias FigureTexts = DetailPackage.FigureTexts
typealias FigureParts = DetailPackage.FigureParts
typealias FigurePart = DetailPackage.FigurePart
typealias MetricCard = DetailPackage.MetricCard
typealias StatsGroup = DetailPackage.StatsGroup
typealias AvgMaxRow = DetailPackage.AvgMaxRow
typealias CardLine = DetailPackage.CardLine
typealias CardLines = DetailPackage.CardLines
typealias ZoneRow = DetailPackage.ZoneRow
typealias ZoneTimeRows = DetailPackage.ZoneRows
typealias DetailTable = DetailPackage.DetailTable
typealias TableRow = DetailPackage.TableRow
typealias LapTableTexts = DetailPackage.LapTableTexts
typealias RecordingTexts = DetailPackage.RecordingTexts
typealias DetailSection = DetailPackage.DetailSection
typealias SegmentEffortGroup = DetailPackage.SegmentEffortGroup
typealias SegmentEffortRow = DetailPackage.SegmentEffortRow
typealias LiftRides = DetailPackage.LiftRides
typealias TrackSession = DetailPackage.TrackSession
typealias GroupPartner = LexiconAppPackage.GroupPartner
typealias RecordingView = LexiconAppPackage.RecordingView
typealias MemberView = LexiconAppPackage.MemberView
typealias ExportedFile = ExportedKotlinPackages.io.github.solcott.activitytracker.data.activity.ExportedFile
// The rest of the activity page (ios-native-activity-rest): a chart's more lines and marks, the structure tables, the combination sheet,
// and the screens the page opens (the enlarged route map, the media gallery, the combine picker).
typealias ChartLine = AppPackage.chart.ChartLine
typealias ChartMark = AppPackage.chart.ChartMark
typealias StructureTableTexts = DetailPackage.StructureTableTexts
typealias CombinationTexts = DetailPackage.CombinationTexts
typealias DataSources = DetailPackage.DataSources
typealias DataSourceRow = DetailPackage.DataSourceRow
typealias ChartSource = DetailPackage.ChartSource
// The activity page's mosaic, header and All data (feed/activity-page-layout): which tiles the mosaic holds, the header's lines and
// story, the section bar's jumps and words, and All data's screen, what it shows and its words.
typealias MediaMosaic = AppPackage.media.MediaMosaic
typealias PhotoSizes = AppPackage.media.PhotoSizes
typealias PhotoLabels = AppPackage.media.PhotoLabels
typealias ActivityLogbook = DetailPackage.ActivityLogbook
typealias LogbookStory = DetailPackage.LogbookStory
typealias LogbookStoryKind = DetailPackage.LogbookStoryKind
typealias LogbookTexts = DetailPackage.LogbookTexts
typealias PageJump = DetailPackage.PageJump
typealias ActivityPageCards = DetailPackage.ActivityPageCards
typealias CardRow = DetailPackage.CardRow
typealias ActivityDataScreen = DetailPackage.ActivityDataScreen
typealias ActivityDataState = DetailPackage.ActivityDataState
typealias ActivityDataEvent = DetailPackage.ActivityDataEvent
typealias ActivityData = DetailPackage.ActivityData
typealias ActivityDataTexts = DetailPackage.ActivityDataTexts
typealias DataSection = DetailPackage.DataSection
typealias DataSectionOption = DetailPackage.DataSectionOption
typealias DataKind = ExportedKotlinPackages.io.github.solcott.activitytracker.data.activity.DataKind
typealias CombinePickerScreen = DetailPackage.CombinePickerScreen
typealias CombinePickerState = DetailPackage.CombinePickerState
typealias CombinePickerEvent = DetailPackage.CombinePickerEvent
typealias CombinePickerTexts = DetailPackage.CombinePickerTexts
typealias CombineLane = DetailPackage.CombineLane
typealias RouteMapScreen = AppPackage.map.RouteMapScreen
typealias RouteMapState = AppPackage.map.RouteMapState
typealias RouteMapContent = AppPackage.map.RouteMapContent
typealias RouteMapEvent = AppPackage.map.RouteMapEvent
typealias RouteMapTexts = AppPackage.map.RouteMapTexts
typealias MediaGalleryScreen = AppPackage.media.MediaGalleryScreen
typealias MediaGalleryState = AppPackage.media.MediaGalleryState
typealias MediaGalleryEvent = AppPackage.media.MediaGalleryEvent
typealias MediaGalleryTexts = AppPackage.media.MediaGalleryTexts

// The activity forms (ios-native-forms): editing an activity, entering one by hand and creating a dive site, the details, gear and type
// pieces they share, and what they say.
typealias EditPackage = AppPackage.edit
typealias RecordPackage = AppPackage.record
typealias EditActivityScreen = EditPackage.EditActivityScreen
typealias EditActivityState = EditPackage.EditActivityState
typealias EditActivityEvent = EditPackage.EditActivityEvent
typealias EditActivityTexts = EditPackage.EditActivityTexts
typealias EditPreview = EditPackage.EditPreview
typealias EditRecording = EditPackage.EditRecording
typealias ActivityDetailsFields = EditPackage.ActivityDetailsFields
typealias DetailsEvent = EditPackage.DetailsEvent
typealias CardPreviewField = EditPackage.CardPreviewField
typealias DetailsFormTexts = EditPackage.DetailsFormTexts
typealias ActivityFormTexts = EditPackage.ActivityFormTexts
typealias ActivityTextLimits = EditPackage.ActivityTextLimits
typealias EditMedia = EditPackage.EditMedia
typealias PhotoDescriptions = EditPackage.PhotoDescriptions
typealias PhotoDescriptionsEvent = EditPackage.PhotoDescriptionsEvent
typealias PhotoDescriptionTexts = EditPackage.PhotoDescriptionTexts
typealias ManualActivityScreen = RecordPackage.ManualActivityScreen
typealias ManualActivityState = RecordPackage.ManualActivityState
typealias ManualActivityEvent = RecordPackage.ManualActivityEvent
// A manual entry's date and figures (record/manual-entry).
typealias EntryFields = RecordPackage.EntryFields
typealias EntryFigure = RecordPackage.EntryFigure
typealias EntryFigureField = RecordPackage.EntryFigureField
typealias EntryEvent = RecordPackage.EntryEvent
typealias EntryTexts = RecordPackage.EntryTexts
// How a recording's start is corrected (feed/time-correction).
typealias StartMove = RecordPackage.StartMove
typealias StartMoveTexts = RecordPackage.StartMoveTexts
typealias ZoneQuestion = RecordPackage.ZoneQuestion
typealias ActivityTypeField = RecordPackage.ActivityTypeField
typealias ActivityTypeEvent = RecordPackage.ActivityTypeEvent
typealias GearField = RecordPackage.GearField
// Edit activity's Crag strip (sites/crags).
typealias CragField = RecordPackage.CragField
typealias CragOption = RecordPackage.CragOption
typealias CragSource = RecordPackage.CragSource
typealias CragEvent = RecordPackage.CragEvent
typealias CragStripTexts = RecordPackage.CragStripTexts
// Edit activity's Venue strip (sites/venues).
typealias VenueField = RecordPackage.VenueField
typealias VenueOption = RecordPackage.VenueOption
typealias VenueNearby = RecordPackage.VenueNearby
typealias VenueNoun = RecordPackage.VenueNoun
typealias VenueEvent = RecordPackage.VenueEvent
typealias VenueStripTexts = RecordPackage.VenueStripTexts
typealias GearOption = RecordPackage.GearOption
typealias GearCollectionOption = RecordPackage.GearCollectionOption
typealias GearFieldEvent = RecordPackage.GearEvent
typealias GearFieldTexts = RecordPackage.GearFieldTexts
typealias CreateSiteScreen = SitePackage.CreateSiteScreen
typealias CreateSiteState = SitePackage.CreateSiteState
typealias CreateSiteEvent = SitePackage.CreateSiteEvent
typealias CreateSiteTexts = SitePackage.CreateSiteTexts
typealias CreateSiteStrip = SitePackage.CreateSiteStrip
typealias CreateSiteUnavailable = SitePackage.CreateSiteUnavailable
// Create segment (ios-native-create-segment): its contract, why no segment can be made, a stretch's check, and what the form says.
typealias CreateSegmentScreen = SegmentPackage.CreateSegmentScreen
typealias CreateSegmentState = SegmentPackage.CreateSegmentState
typealias CreateSegmentEvent = SegmentPackage.CreateSegmentEvent
typealias CreateSegmentTexts = SegmentPackage.CreateSegmentTexts
typealias CreateSegmentStrip = SegmentPackage.CreateSegmentStrip
typealias CreateSegmentUnavailable = SegmentPackage.CreateSegmentUnavailable
typealias SelectionCheck = SegmentPackage.SelectionCheck

// Trimming an activity's start or end (feed/activity-trim): its contract, what it shows and says, the suggestion and the totals.
typealias TrimPackage = AppPackage.trim
typealias TrimScreen = TrimPackage.TrimScreen
typealias TrimState = TrimPackage.TrimState
typealias TrimEvent = TrimPackage.TrimEvent
typealias TrimEditor = TrimPackage.TrimEditor
typealias TrimExactValue = TrimPackage.TrimExactValue
typealias TrimTexts = TrimPackage.TrimTexts
typealias TrimTotalRow = TrimPackage.TrimTotalRow
typealias TrimOffer = RecordPackage.TrimOffer
typealias TrimSuggestion = ExportedKotlinPackages.io.github.solcott.activitytracker.data.activity.trim.TrimSuggestion

// The import screen (ios-native-import): picking files, one activity's preview and form, a batch with its rows and opened row, the new
// devices, the saved and after-import panels, and what they say.
typealias ImportActivityScreen = RecordPackage.ImportActivityScreen
typealias ImportActivityState = RecordPackage.ImportActivityState
typealias ImportActivityEvent = RecordPackage.ImportActivityEvent
typealias ImportActivityTexts = RecordPackage.ImportActivityTexts
typealias ImportPreview = RecordPackage.ImportPreview
typealias ImportBatch = RecordPackage.ImportBatch
typealias ImportRow = RecordPackage.ImportRow
typealias ImportMonth = RecordPackage.ImportMonth
typealias ImportItemPreview = RecordPackage.ImportItemPreview
typealias DuplicateInfo = RecordPackage.DuplicateInfo
typealias DuplicateAction = RecordPackage.DuplicateAction
typealias DuplicateChoice = RecordPackage.DuplicateChoice
typealias DuplicateCheck = RecordPackage.DuplicateCheck
typealias BatchFilter = RecordPackage.BatchFilter
typealias FilterChoice = RecordPackage.FilterChoice
typealias BatchExport = RecordPackage.BatchExport
typealias ImportClock = RecordPackage.ImportClock
typealias TimeZoneOption = RecordPackage.TimeZoneOption
typealias TimeZoneTexts = RecordPackage.TimeZoneTexts
typealias FileClock = RecordPackage.FileClock
typealias ExistingActivityPreview = RecordPackage.ExistingActivityPreview
// Bringing in another app's shared workout (feed/formy-adoption).
typealias SharedImport = RecordPackage.SharedImport
typealias SharedImportNote = RecordPackage.SharedImportNote
// Compare (feed/duplicate-compare): a duplicate beside what it repeats, and what it says.
typealias DuplicateCompare = RecordPackage.DuplicateCompare
typealias DuplicateCompareTexts = RecordPackage.DuplicateCompareTexts
typealias CompareSide = RecordPackage.CompareSide
typealias CompareWhere = RecordPackage.CompareWhere
typealias CompareFigureRow = RecordPackage.CompareFigureRow
typealias CompareStreamRow = RecordPackage.CompareStreamRow
typealias CompareLegendEntry = RecordPackage.CompareLegendEntry
typealias SavedSuggestion = RecordPackage.SavedSuggestion
typealias StoppedImport = RecordPackage.StoppedImport
typealias NewDevicesFields = RecordPackage.NewDevicesFields
typealias HeartSensorStatus = RecordPackage.HeartSensorStatus
typealias HeartField = RecordPackage.HeartField
typealias LiveZonesField = RecordPackage.LiveZonesField
typealias NewDeviceCard = RecordPackage.NewDeviceCard
typealias NewDeviceDecision = RecordPackage.NewDeviceDecision
typealias DeviceDecisionChoice = RecordPackage.DeviceDecisionChoice
typealias NewDeviceEvent = RecordPackage.NewDeviceEvent
typealias AfterImport = RecordPackage.AfterImport
typealias PastImportsOffer = RecordPackage.PastImportsOffer
typealias GearConflict = RecordPackage.GearConflict
typealias ThresholdChange = ExportedKotlinPackages.io.github.solcott.activitytracker.data.training.ThresholdChange

// The recording screen (ios-native-record): its contract and what it says and offers.
typealias RecordScreen = RecordPackage.RecordScreen
typealias RecordState = RecordPackage.RecordState
typealias RecordEvent = RecordPackage.RecordEvent
typealias RecordTexts = RecordPackage.RecordTexts
typealias RecordingPill = RecordPackage.RecordingPill
typealias RecordingPillTexts = RecordPackage.RecordingPillTexts
typealias RecordAction = RecordPackage.RecordAction
typealias RecordControl = RecordPackage.RecordControl
typealias RecordPhase = RecordPackage.RecordPhase
typealias FigureKind = RecordPackage.FigureKind
typealias FigureTile = RecordPackage.FigureTile
typealias LapRow = RecordPackage.LapRow
typealias PhotoMark = RecordPackage.PhotoMark
typealias LiveSegmentsField = RecordPackage.LiveSegmentsField
typealias LiveSegmentCard = RecordPackage.LiveSegmentCard
typealias DoneSegmentRow = RecordPackage.DoneSegmentRow
typealias BatchCalendar = RecordPackage.BatchCalendar
typealias GpsSignal = ExportedKotlinPackages.io.github.solcott.activitytracker.location.GpsSignal
typealias CalendarPackage = AppPackage.calendar
typealias MonthGrid = CalendarPackage.MonthGrid
typealias GridCell = CalendarPackage.GridCell
typealias GridDay = CalendarPackage.GridDay
typealias WeekDay = CalendarPackage.WeekDay
typealias GridRange = CalendarPackage.DateRange
typealias RangePick = CalendarPackage.RangePick
typealias UploadMonth = UploadsPackage.UploadMonth

// Moderation (ios-native-moderation): its contract and what it says. Its package is the one `ModerationTexts` (labels' notices) is in.
typealias ModerationScreen = AppPackage.moderation.ModerationScreen
typealias ModerationState = AppPackage.moderation.ModerationState
typealias ModerationEvent = AppPackage.moderation.ModerationEvent
typealias ModerationSubject = AppPackage.moderation.ModerationSubject
typealias ModerationSubjectTexts = AppPackage.moderation.ModerationSubjectTexts
// Photo compression (ios-libwebp-photos): Kotlin's steps, which the Swift compressor runs with libwebp.
typealias PhotoCompression = AppPackage.edit.PhotoCompression
typealias PhotoStep = AppPackage.edit.PhotoStep

// Outside verifications and reserved names (identity/outside-verifications, identity/reserved-names).
typealias IdentityPackage = ExportedKotlinPackages.io.github.solcott.activitytracker.app.identity
typealias IdentityMarks = IdentityPackage.IdentityMarks
typealias NameReservedKind = IdentityPackage.NameReservedKind
typealias VerificationTexts = TextPackage.VerificationTexts
typealias OutsideVerification = LexiconAppPackage.OutsideVerification
typealias PausedVerification = LexiconAppPackage.PausedVerification

// Delegated verification (clubs/delegated-verification): an organization's members tab and Verified organizations.
typealias VouchTexts = TextPackage.VouchTexts
typealias VouchedOrganization = LexiconAppPackage.VouchedOrganization
typealias OrganizationView = LexiconAppPackage.OrganizationView
typealias OwnVouch = LexiconAppPackage.OwnVouch
typealias Vouchable = LexiconAppPackage.Vouchable
typealias VouchScope = LexiconAppPackage.VouchScope
typealias VerifiedOrganizationsScreen = SettingsPackage.VerifiedOrganizationsScreen
typealias VerifiedOrganizationsState = SettingsPackage.VerifiedOrganizationsState
typealias VerifiedOrganizationsEvent = SettingsPackage.VerifiedOrganizationsEvent
typealias VouchDraft = SettingsPackage.VouchDraft
// Climbing routes and ticks (climbing/route-records, climbing/route-ticks): the route page, a crag's routes and Routes card, Add route,
// Edit activity's Routes strip and tick sheet, the activity's Routes card, and the climbing pyramid.
typealias RouteTexts = SegmentPackage.RouteTexts
typealias RouteBand = SegmentPackage.RouteBand
typealias GradeBar = SegmentPackage.GradeBar
typealias GradeCard = SegmentPackage.GradeCard
typealias ResultChoice = SegmentPackage.ResultChoice
typealias PyramidChart = AppPackage.chart.PyramidChart
typealias PyramidBar = AppPackage.chart.PyramidBar
typealias RouteScreen = SitePackage.RouteScreen
typealias RouteState = SitePackage.RouteState
typealias RouteEvent = SitePackage.RouteEvent
typealias CragRoutesScreen = SitePackage.CragRoutesScreen
typealias CragRoutesState = SitePackage.CragRoutesState
typealias CragRoutesEvent = SitePackage.CragRoutesEvent
typealias CragRoutesCard = SitePackage.CragRoutesCard
typealias CragRoutesSummary = SitePackage.CragRoutesSummary
typealias StyleChip = SitePackage.StyleChip
typealias CreateRouteScreen = SitePackage.CreateRouteScreen
typealias CreateRouteState = SitePackage.CreateRouteState
typealias CreateRouteEvent = SitePackage.CreateRouteEvent
typealias CreateRouteStrip = SitePackage.CreateRouteStrip
typealias TicksField = RecordPackage.TicksField
typealias TickRow = RecordPackage.TickRow
typealias AddRouteList = RecordPackage.AddRouteList
typealias TickSheet = RecordPackage.TickSheet
typealias TicksEvent = RecordPackage.TicksEvent
typealias TicksTexts = RecordPackage.TicksTexts
// The activity forms' Sets strip, an exercise's sheet and the exercise list (feed/set-editor).
typealias SetsField = RecordPackage.SetsField
typealias ExerciseSets = RecordPackage.ExerciseSets
typealias ExercisePicker = RecordPackage.ExercisePicker
typealias ExerciseChoice = RecordPackage.ExerciseChoice
typealias SetSheet = RecordPackage.SetSheet
typealias SetEntry = RecordPackage.SetEntry
typealias SetsEvent = RecordPackage.SetsEvent
typealias SetsTexts = RecordPackage.SetsTexts
// The activity forms' Dive strip and a tank's sheet (feed/dive-editor).
typealias DiveField = RecordPackage.DiveField
typealias DiveFigure = RecordPackage.DiveFigure
typealias WaterChoice = RecordPackage.WaterChoice
typealias TankRow = RecordPackage.TankRow
typealias TankSheet = RecordPackage.TankSheet
typealias TankGasChoice = RecordPackage.TankGasChoice
typealias TankSizeChoice = RecordPackage.TankSizeChoice
typealias DiveEvent = RecordPackage.DiveEvent
typealias DiveTexts = RecordPackage.DiveTexts
// The activity forms' Pool strip (record/manual-entry).
typealias PoolField = RecordPackage.PoolField
typealias PoolChoice = RecordPackage.PoolChoice
typealias PoolEvent = RecordPackage.PoolEvent
typealias PoolTexts = RecordPackage.PoolTexts
// The activity forms' Lengths strip and its sheet (feed/length-editor).
typealias LengthsField = RecordPackage.LengthsField
typealias LengthCheck = RecordPackage.LengthCheck
typealias LengthsSheet = RecordPackage.LengthsSheet
typealias LengthLine = RecordPackage.LengthLine
typealias LengthAction = RecordPackage.LengthAction
typealias StrokeChoice = RecordPackage.StrokeChoice
typealias LengthsEvent = RecordPackage.LengthsEvent
typealias LengthsTexts = RecordPackage.LengthsTexts
typealias ClimbingPyramidScreen = ProfilePackage.ClimbingPyramidScreen
typealias ClimbingPyramidState = ProfilePackage.ClimbingPyramidState
typealias ClimbingPyramidEvent = ProfilePackage.ClimbingPyramidEvent
typealias RouteView = LexiconAppPackage.RouteView
typealias RouteViewBasic = LexiconAppPackage.RouteViewBasic
typealias RouteViewerState = LexiconAppPackage.RouteViewerState
typealias AscentView = LexiconAppPackage.AscentView
typealias TickView = LexiconAppPackage.TickView
typealias Tick = LexiconAppPackage.Tick
typealias Pyramid = LexiconAppPackage.Pyramid
typealias PyramidGrade = LexiconAppPackage.PyramidGrade
typealias PyramidRoute = LexiconAppPackage.PyramidRoute
