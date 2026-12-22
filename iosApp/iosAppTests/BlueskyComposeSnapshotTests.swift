import SwiftUI
import Testing

@testable import ActivityTracker

/// The native Bluesky composer in each sample state, against its references (feed/bluesky-cross-post, dev/ios-snapshot-tests): loaded,
/// without an image, the card loading, over the limit, posting, failed and signing in again. Each is drawn on its own at a phone's size,
/// since a sheet doesn't render in a snapshot of the page that presents it.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct BlueskyComposeSnapshotTests {
    nonisolated private static let samples = ["loaded", "noImage", "cardLoading", "overLimit", "posting", "failed", "signInAgain"]

    @Test(arguments: samples)
    func composer(sample: String) throws {
        let state = try #require(Samples.blueskyCompose[sample])
        assertAppSnapshot(of: BlueskyComposeSheet(state: state), named: sample)
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.blueskyCompose.keys) == Set(Self.samples))
    }
}
