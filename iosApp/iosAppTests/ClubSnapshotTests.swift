import SwiftUI
import Testing

@testable import ActivityTracker

/// The Clubs tab, a club's page, club search, creating, inviting and managing in each of their sample states, against their references (clubs/club-page, dev/ios-snapshot-tests).
/// The samples hold no picture URLs, so avatars are their initials.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ClubSnapshotTests {
    nonisolated private static let homeSamples = ["loading", "failed", "empty", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let clubSamples = ["loading", "failed", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let clubVariants = [
        "join", "request", "requested", "inviteOnly", "invited", "member", "joinFailed", "limited", "private", "signInAgain",
        "outsiderOpenFeed", "outsiderOnFeed", "shownHereFailed", "askListing",
    ]
    nonisolated private static let feedSamples = [
        "loading", "failed", "empty", "loaded", "refreshing", "refreshFailed", "loadingMore", "pageFailed", "end",
    ]
    nonisolated private static let statsSamples = ["loading", "failed", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let boardSamples = [
        "loading", "failed", "empty", "loaded", "refreshing", "refreshFailed", "loadingMore", "pageFailed", "end",
    ]
    nonisolated private static let statsVariants = ["other", "emptyWeek", "never", "notListed", "hiddenEverywhere"]
    nonisolated private static let invitePeopleSamples = ["blank", "loaded", "none", "noInbox", "noSession"]
    nonisolated private static let settingsSamples = ["loading", "failed", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let settingsVariants = [
        "admin", "moderator", "saveFailed", "noSession", "handOver", "membersShown", "private",
    ]
    nonisolated private static let searchSamples = [
        "loading", "failed", "empty", "loaded", "refreshing", "refreshFailed", "loadingMore", "pageFailed", "end",
    ]
    nonisolated private static let searchVariants = ["blank", "nearMe"]
    nonisolated private static let createSamples = [
        "blank", "filled", "badHandle", "pin", "noPlaceSearch", "creating", "failed", "noHost", "editing", "membersShown",
    ]

    @Test(arguments: homeSamples)
    func clubsHome(sample: String) throws {
        let state = try #require(Samples.clubsHome[sample])
        assertAppSnapshot(of: NavigationStack { ClubsHomeView(state: state) }, named: sample)
    }

    @Test(arguments: clubSamples + clubVariants)
    func club(sample: String) throws {
        let state = try #require(Samples.club[sample] ?? Samples.clubVariants[sample])
        assertAppSnapshot(of: NavigationStack { ClubPage(state: state) }, named: sample)
    }

    @Test(arguments: feedSamples)
    func clubFeed(sample: String) throws {
        let state = try #require(Samples.clubFeed[sample])
        assertAppSnapshot(of: NavigationStack { ClubPage(state: state) }, named: sample)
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

    @Test(arguments: searchSamples + searchVariants)
    func clubSearch(sample: String) throws {
        let state = try #require(Samples.clubSearch[sample] ?? Samples.clubSearchVariants[sample])
        assertAppSnapshot(of: NavigationStack { ClubSearchView(state: state) }, named: sample)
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

    @Test(arguments: settingsSamples + settingsVariants)
    func clubSettings(sample: String) throws {
        let state = try #require(Samples.clubSettings[sample] ?? Samples.clubSettingsVariants[sample])
        assertAppSnapshot(of: NavigationStack { ClubSettingsView(state: state) }, named: sample)
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.clubsHome.keys) == Set(Self.homeSamples))
        #expect(Set(Samples.club.keys) == Set(Self.clubSamples))
        #expect(Set(Samples.clubVariants.keys) == Set(Self.clubVariants))
        #expect(Set(Samples.clubFeed.keys) == Set(Self.feedSamples))
        #expect(Set(Samples.clubStats.keys) == Set(Self.statsSamples))
        #expect(Set(Samples.clubBoard.keys) == Set(Self.boardSamples))
        #expect(Set(Samples.clubStatsVariants.keys) == Set(Self.statsVariants))
        #expect(Set(Samples.clubSearch.keys) == Set(Self.searchSamples))
        #expect(Set(Samples.clubSearchVariants.keys) == Set(Self.searchVariants))
        #expect(Set(Samples.createClub.keys) == Set(Self.createSamples))
        #expect(Set(Samples.clubInvitePeople.keys) == Set(Self.invitePeopleSamples))
        #expect(Set(Samples.clubSettings.keys) == Set(Self.settingsSamples))
        #expect(Set(Samples.clubSettingsVariants.keys) == Set(Self.settingsVariants))
    }
}
