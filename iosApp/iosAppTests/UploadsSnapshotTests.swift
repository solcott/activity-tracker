import SwiftUI
import Testing

@testable import ActivityTracker

/// The upload queue in each of its sample states, against its references (data/upload-queue, dev/ios-snapshot-tests), on the samples'
/// clock. The cancel questions present over the page, so their samples show the page under them; the questions' words are
/// `UploadsTextTests`'.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct UploadsSnapshotTests {
    nonisolated private static let samples = [
        "loading", "failed", "loaded", "refreshing", "refreshFailed", "empty", "ownOnly", "counted", "importPartWay", "importExpanded",
        "paused",
        "refused", "finished", "saving", "stopped", "confirmingCancelRestSaving", "confirmingCancel", "confirmingCancelRest",
        "cancelFailed", "sendingAgain", "needsSignIn", "invalidRecord",
    ]

    @Test(arguments: samples)
    func uploads(sample: String) throws {
        let state = try #require(Samples.uploads[sample])
        assertAppSnapshot(
            of: NavigationStack { UploadsView(state: state) }.environment(\.clock, Samples.clock), named: sample)
    }

    /// An import's whole group: its count, what needs the athlete, its months, its activities and Cancel the rest.
    @Test(arguments: ["importPartWay", "refused", "loaded"])
    func whole(sample: String) throws {
        let state = try #require(Samples.uploads[sample])
        assertAppSnapshot(
            of: NavigationStack { UploadsView(state: state) }.environment(\.clock, Samples.clock), size: CGSize(width: 393, height: 2_200),
            named: "\(sample)Whole")
    }

    @Test func atAccessibilitySize() throws {
        let state = try #require(Samples.uploads["loaded"])
        assertAppSnapshot(
            of: NavigationStack { UploadsView(state: state) }.environment(\.clock, Samples.clock)
                .environment(\.dynamicTypeSize, .accessibility2), size: CGSize(width: 393, height: 2_200), named: "accessibility")
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.uploads.keys) == Set(Self.samples))
    }
}
