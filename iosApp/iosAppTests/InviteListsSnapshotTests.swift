import SwiftUI
import Testing

@testable import ActivityTracker

/// Add people in each of its sample states, against their references (feed/activity-invites,
/// dev/ios-snapshot-tests). The samples hold no picture URLs, so avatars are their initials.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct InviteListsSnapshotTests {
    nonisolated private static let contentSamples = ["loading", "failed", "empty", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let peopleVariants = ["pending", "removing", "full", "noFollowers", "needsSignIn", "search", "noMatch"]

    @Test(arguments: contentSamples + peopleVariants)
    func addPeople(sample: String) throws {
        let state = try #require(Samples.addPeople[sample] ?? Samples.addPeopleVariants[sample])
        // A full activity lists 20 people, so its page is drawn tall enough to show the note and the follower under them.
        let size = sample == "full" ? CGSize(width: Snapshots.screen.width, height: 2_000) : Snapshots.screen
        assertAppSnapshot(of: NavigationStack { AddPeopleView(state: state) }, size: size, named: sample)
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.addPeople.keys) == Set(Self.contentSamples))
        #expect(Set(Samples.addPeopleVariants.keys) == Set(Self.peopleVariants))
    }
}
