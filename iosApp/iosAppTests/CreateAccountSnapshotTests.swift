import SwiftUI
import Testing

@testable import ActivityTracker

/// Create an account (auth/create-account) in each of its sample states, against their references (dev/ios-snapshot-tests): a listed
/// host while it's checked, checked, unreachable, a typed host, a refused address, and the host's page opened. It's drawn on its own at a
/// phone's size, since a sheet doesn't render in a snapshot of the sign-in screen that presents it.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct CreateAccountSnapshotTests {
    nonisolated private static let samples = ["checking", "loaded", "unreachable", "anotherHost", "refused", "pageOpened"]

    @Test(arguments: samples)
    func createAccount(sample: String) throws {
        let state = try #require(Samples.createAccount[sample])
        assertAppSnapshot(of: CreateAccountView(state: state), named: sample)
    }

    @Test func atAccessibilitySize() throws {
        let state = try #require(Samples.createAccount["anotherHost"])
        assertAppSnapshot(
            of: CreateAccountView(state: state).environment(\.dynamicTypeSize, .accessibility2), size: CGSize(width: 393, height: 1_600),
            named: "accessibility")
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.createAccount.keys) == Set(Self.samples))
    }
}
