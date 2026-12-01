import SwiftUI
import Testing

@testable import ActivityTracker

/// The Clubs tab and a club's page in each of their sample states, against their references (clubs/club-page, dev/ios-snapshot-tests).
/// The samples hold no picture URLs, so avatars are their initials.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ClubSnapshotTests {
    nonisolated private static let homeSamples = ["loading", "failed", "empty", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let clubSamples = ["loading", "failed", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let clubVariants = ["limited", "private"]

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

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.clubsHome.keys) == Set(Self.homeSamples))
        #expect(Set(Samples.club.keys) == Set(Self.clubSamples))
        #expect(Set(Samples.clubVariants.keys) == Set(Self.clubVariants))
    }
}
