import SwiftUI
import Testing

@testable import ActivityTracker

/// Compare (feed/duplicate-compare) in each of its samples against their references (dev/ios-snapshot-tests): the page as the import
/// pushes it, recorded tall enough for its three cards over the choice bar; and a batch at an iPad's width, Compare in the side pane in
/// the grid's place. Outside a session the map draws its sketch, both routes on it.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct DuplicateCompareSnapshotTests {
    nonisolated private static let samples = [
        "loaded", "exactCopy", "twiceInBatch", "zoneShifted", "noRoute", "stillUploading", "loading", "failed", "addsRecording",
    ]

    private static let tall = CGSize(width: 393, height: 1_500)
    /// An 11-inch iPad on its side: wide enough for the side pane.
    private static let iPad = CGSize(width: 1_180, height: 1_400)

    @Test(arguments: samples)
    func compare(sample: String) throws {
        let compare = try #require(Samples.duplicateCompare[sample]?.compare)
        assertAppSnapshot(
            of: NavigationStack { DuplicateCompareView(compare: compare) { _ in } }.environment(\.clock, Samples.clock),
            size: Self.tall, named: sample)
    }

    @Test func atAccessibilitySize() throws {
        let compare = try #require(Samples.duplicateCompare["loaded"]?.compare)
        assertAppSnapshot(
            of: NavigationStack { DuplicateCompareView(compare: compare) { _ in } }.environment(\.clock, Samples.clock)
                .environment(\.dynamicTypeSize, .accessibility2),
            size: CGSize(width: 393, height: 2_400), named: "loadedAccessibility")
    }

    @Test func inTheBatchsSidePane() throws {
        let state = try #require(Samples.duplicateCompare["twiceInBatch"])
        assertAppSnapshot(
            // Outside a stack, so nothing can be pushed: the host first lays the view out at the simulator's own (iPhone) width, which
            // would push Compare before the iPad's width arrives. On a device the width is known before Compare opens.
            of: ImportActivityView(state: state).environment(\.clock, Samples.clock)
                .environment(\.horizontalSizeClass, .regular),
            size: Self.iPad, named: "iPadBatch")
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.duplicateCompare.keys) == Set(Self.samples))
    }
}
