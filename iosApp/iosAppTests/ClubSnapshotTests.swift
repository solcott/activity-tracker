import SwiftUI
import Testing

@testable import ActivityTracker

/// The Clubs tab, a club's page, club search, creating, inviting and managing in each of their sample states, against their references (clubs/club-page, dev/ios-snapshot-tests).
/// The samples hold no picture URLs, so avatars are their initials.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ClubSnapshotTests {
    nonisolated private static let homeSamples = ["loading", "failed", "empty", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let homeVariants = ["comingUp", "threeInvites", "newOnYours", "requestOnly", "discover", "signInAgain"]
    nonisolated private static let clubSamples = ["loading", "failed", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let clubVariants = [
        "join", "visitorGoal", "request", "requested", "inviteOnly", "invited", "member", "joinFailed", "limited", "private", "signInAgain",
        "outsiderOpenFeed", "outsiderOnFeed", "shownHereFailed", "askListing", "rulesSheet", "rulesSheetRequest", "banned",
        "verified", "nameReserved",
    ]
    /// The rules to agree to before joining (clubs/club-moderation), drawn on their own, since a sheet doesn't render in a snapshot of the page.
    nonisolated private static let rulesSheets = ["rulesSheet", "rulesSheetRequest"]
    nonisolated private static let feedSamples = [
        "loading", "failed", "empty", "loaded", "refreshing", "refreshFailed", "loadingMore", "pageFailed", "end",
    ]
    /// This week at the club for a member, on Feed and on About (redesign-club-page D3).
    nonisolated private static let weekSamples = [
        "midweek", "noNextRide", "eventsOff", "nothingThisWeek", "memberOnAbout", "allMembers", "clubGoal", "clubGoalJoined", "setClubGoal",
    ]
    /// The header in each of its looks (clubs/club-page).
    nonisolated private static let headerSamples = [
        "quiet", "busy", "eventToday", "cover", "coverFails", "sage", "sand", "slate", "clay", "badges", "longName",
    ]
    /// A 13-inch iPad's width, upright: wide enough for the club's side pane.
    private let wide = CGSize(width: 1_032, height: 1_000)
    nonisolated private static let statsSamples = ["loading", "failed", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let boardSamples = [
        "loading", "failed", "empty", "loaded", "refreshing", "refreshFailed", "loadingMore", "pageFailed", "end",
    ]
    nonisolated private static let statsVariants = ["other", "emptyWeek", "never", "notListed", "hiddenEverywhere"]
    nonisolated private static let invitePeopleSamples = [
        "follows", "loaded", "noFollows", "none", "noInbox", "inviting", "failed", "noSession",
    ]
    nonisolated private static let settingsSamples = ["loading", "failed", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let settingsVariants = [
        "club", "adminClub", "admin", "moderator", "noRequests", "revoking", "manyMembers", "filtered", "saveFailed", "noSession",
        "ruleSheet", "choosingHandOver", "handOver", "discussionsOn", "membersShown", "private", "reportsWaiting", "bannedRequest",
        "stewardship-noDomain", "stewardship-verified", "stewardship-waiting", "stewardship-approved", "stewardship-lapsing",
        "stewardship-lapsed", "stewardship-rejected", "domainTyped", "domainNotReady", "domainReady", "domainFailed", "tall-verifies",
    ]
    /// Manage club's Stewardship section in each state (clubs/trail-stewards), drawn on its own, since it sits below a phone's first screen.
    nonisolated private static let stewardships = settingsVariants.filter { $0.hasPrefix("stewardship-") }
    /// The domain setup sheet (clubs/trail-stewards), drawn on its own, since a sheet doesn't render in a snapshot of the page.
    nonisolated private static let domainSheets = ["domainTyped", "domainNotReady", "domainReady", "domainFailed"]
    nonisolated private static let discoverSamples = [
        "loading", "failed", "empty", "loaded", "refreshing", "refreshFailed", "loadingMore", "pageFailed", "end",
    ]
    nonisolated private static let discoverVariants = ["blank", "nearMe", "nearMeRun"]
    nonisolated private static let createSamples = [
        "blank", "filled", "badHandle", "pin", "noPlaceSearch", "creating", "failed", "noHost", "editing", "membersShown", "organization",
        "reservedName", "editingSignIn",
    ]

    @Test(arguments: homeSamples + homeVariants)
    func clubsHome(sample: String) throws {
        let state = try #require(Samples.clubsHome[sample] ?? Samples.clubsHomeVariants[sample])
        assertAppSnapshot(
            of: NavigationStack { ClubsHomeView(state: state, discoverSample: Samples.clubsDiscover).environment(\.tabRoot, true) },
            named: sample
        )
    }

    @Test(arguments: clubSamples + clubVariants)
    func club(sample: String) throws {
        let state = try #require(Samples.club[sample] ?? Samples.clubVariants[sample])
        assertAppSnapshot(of: NavigationStack { ClubPage(state: state) }, named: sample)
    }

    @Test(arguments: rulesSheets)
    func rulesSheet(sample: String) throws {
        let state = try #require(Samples.clubVariants[sample])
        assertAppSnapshot(of: ClubRulesSheet(state: state), named: sample)
    }

    @Test(arguments: feedSamples)
    func clubFeed(sample: String) throws {
        let state = try #require(Samples.clubFeed[sample])
        assertAppSnapshot(of: NavigationStack { ClubPage(state: state) }.environment(\.clock, Samples.clock), named: sample)
    }

    @Test(arguments: weekSamples)
    func clubWeek(sample: String) throws {
        let state = try #require(Samples.clubWeek[sample])
        assertAppSnapshot(of: NavigationStack { ClubPage(state: state) }.environment(\.clock, Samples.clock), named: sample)
    }

    @Test(arguments: headerSamples)
    func clubHeader(sample: String) throws {
        let state = try #require(Samples.clubHeader[sample])
        assertAppSnapshot(of: NavigationStack { ClubPage(state: state) }.environment(\.clock, Samples.clock), named: sample)
    }

    /// At an accessibility text size: the avatar over the name, the figures one under another and the ridge low.
    @Test(arguments: ["busy", "cover"])
    func clubHeaderLargeText(sample: String) throws {
        let state = try #require(Samples.clubHeader[sample])
        assertAppSnapshot(
            of: NavigationStack { ClubPage(state: state) }.environment(\.clock, Samples.clock)
                .environment(\.dynamicTypeSize, .accessibility2), named: sample)
    }

    /// An iPad each way up and beside the sidebar: an 11-inch one on its side, its page beside the sidebar, and upright, where there is no
    /// room for the column; then with a cover, over the column, a visitor's goals in it, and the week beside About.
    @Test(arguments: [
        ("busy", "landscape", 1_180, 820), ("busy", "sidebar", 860, 820), ("busy", "upright", 820, 1_180), ("cover", "cover", 1_180, 820),
        ("visitorGoal", "visitorGoal", 1_180, 820), ("memberOnAbout", "about", 1_180, 820),
    ])
    func clubIPad(sample: String, name: String, width: Int, height: Int) throws {
        let state = try #require(Samples.clubHeader[sample] ?? Samples.clubVariants[sample] ?? Samples.clubWeek[sample])
        assertAppSnapshot(
            of: NavigationStack { ClubPage(state: state) }.environment(\.clock, Samples.clock)
                .environment(\.horizontalSizeClass, .regular), size: CGSize(width: width, height: height), named: name)
    }

    /// A 13-inch iPad upright: the header across the page, a cover beside its words, and the week in the trailing column for a member on
    /// Feed; an outsider, with nothing for a column, keeps one.
    @Test(arguments: ["loaded", "join"])
    func clubWide(sample: String) throws {
        let state = try #require(Samples.clubFeed[sample] ?? Samples.clubVariants[sample])
        assertAppSnapshot(
            of: NavigationStack { ClubPage(state: state) }.environment(\.clock, Samples.clock), size: wide, named: sample)
    }

    @Test(arguments: statsSamples + statsVariants)
    func clubStats(sample: String) throws {
        let state = try #require(Samples.clubStats[sample] ?? Samples.clubStatsVariants[sample])
        assertAppSnapshot(of: NavigationStack { ClubPage(state: state) }.environment(\.clock, Samples.clock), named: sample)
    }

    @Test(arguments: boardSamples)
    func clubBoard(sample: String) throws {
        let state = try #require(Samples.clubBoard[sample])
        assertAppSnapshot(of: NavigationStack { ClubPage(state: state) }.environment(\.clock, Samples.clock), named: sample)
    }

    /// Club search, as the search page draws it (the Clubs tab's Discover is the same view under its picker).
    @Test(arguments: discoverSamples + discoverVariants)
    func clubSearch(sample: String) throws {
        let discover = try #require(Samples.clubDiscover[sample] ?? Samples.clubDiscoverVariants[sample])
        let state = try #require(Samples.clubSearch["loaded"])
        assertAppSnapshot(of: NavigationStack { ClubSearchView(state: state, discoverSample: discover) }, named: sample)
    }

    @Test(arguments: createSamples)
    func createClub(sample: String) throws {
        let state = try #require(Samples.createClub[sample])
        assertAppSnapshot(of: NavigationStack { CreateClubView(state: state) }, named: sample)
    }

    @Test(arguments: invitePeopleSamples)
    func invitePeople(sample: String) throws {
        let state = try #require(Samples.clubInvitePeople[sample])
        assertAppSnapshot(of: NavigationStack { ClubInvitePeopleView(state: state) }, named: sample)
    }

    @Test(arguments: settingsSamples + settingsVariants.filter { !stewardships.contains($0) })
    func clubSettings(sample: String) throws {
        let state = try #require(Samples.clubSettings[sample] ?? Samples.clubSettingsVariants[sample])
        assertAppSnapshot(of: NavigationStack { ClubSettingsView(state: state) }, named: sample)
    }

    @Test(arguments: stewardships)
    func stewardship(sample: String) throws {
        let section = try #require(Samples.clubSettingsVariants[sample]?.stewardship)
        assertAppSnapshot(of: Form { ClubStewardshipSection(section: section) { _ in } }, named: sample)
    }

    @Test(arguments: domainSheets)
    func domainSheet(sample: String) throws {
        let setup = try #require(Samples.clubSettingsVariants[sample]?.stewardship?.setup)
        assertAppSnapshot(of: DomainSetupSheetView(setup: setup) { _ in }, named: sample)
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.clubsHome.keys) == Set(Self.homeSamples))
        #expect(Set(Samples.clubsHomeVariants.keys) == Set(Self.homeVariants))
        #expect(Set(Samples.club.keys) == Set(Self.clubSamples))
        #expect(Set(Samples.clubVariants.keys) == Set(Self.clubVariants))
        #expect(Set(Samples.clubHeader.keys) == Set(Self.headerSamples))
        #expect(Set(Samples.clubFeed.keys) == Set(Self.feedSamples))
        #expect(Set(Samples.clubWeek.keys) == Set(Self.weekSamples))
        #expect(Set(Samples.clubStats.keys) == Set(Self.statsSamples))
        #expect(Set(Samples.clubBoard.keys) == Set(Self.boardSamples))
        #expect(Set(Samples.clubStatsVariants.keys) == Set(Self.statsVariants))
        #expect(Set(Samples.clubSearch.keys) == ["loaded"])
        #expect(Set(Samples.clubDiscover.keys) == Set(Self.discoverSamples))
        #expect(Set(Samples.clubDiscoverVariants.keys) == Set(Self.discoverVariants))
        #expect(Set(Samples.createClub.keys) == Set(Self.createSamples))
        #expect(Set(Samples.clubInvitePeople.keys) == Set(Self.invitePeopleSamples))
        #expect(Set(Samples.clubSettings.keys) == Set(Self.settingsSamples))
        #expect(Set(Samples.clubSettingsVariants.keys) == Set(Self.settingsVariants))
    }
}
