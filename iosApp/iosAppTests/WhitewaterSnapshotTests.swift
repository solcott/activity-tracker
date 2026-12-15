import SwiftUI
import Testing

@testable import ActivityTracker

/// Whitewater sections (segments/whitewater-sections, segments/path-page, segments/segment-page, segments/segment-browse,
/// dev/ios-snapshot-tests): Westwater Canyon's Trail page in each flow state on a phone and at an iPad's size, where the column shows the
/// flow and the Rapids card, its Rapids card alone, folded and with Skull open, a river segment's page, and browse's Section row and the
/// rapid's pinned card, light and dark, in US units on the samples' clock. Snapshots run outside a session, so maps draw their stand-ins
/// (`\.liveMaps`).
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct WhitewaterSnapshotTests {
    nonisolated private static let sections = [
        "section", "sectionLow", "sectionStale", "sectionNoRange", "sectionNoGauge", "sectionClosed", "sectionRapidSelected",
    ]
    nonisolated private static let browse = ["sections", "sectionSelected", "canyonZoomed", "canyonRapidPinned"]
    /// An 11-inch iPad on its side, tall enough for the column to reach the Rapids card.
    private static let iPad = CGSize(width: 1_180, height: 1_600)
    private static let card = CGSize(width: 393, height: 900)

    private func river(_ view: some View) -> some View {
        view.environment(\.clock, Samples.clock).environment(\.stats, Stats(units: .Imperial))
    }

    @Test(arguments: sections)
    func section(sample: String) throws {
        let state = try #require(Samples.path[sample])
        assertAppSnapshot(of: river(NavigationStack { PathPage(state: state) }), named: sample)
        assertAppSnapshot(of: river(NavigationStack { PathPage(state: state) }), size: Self.iPad, named: "\(sample)-iPad")
    }

    @Test(arguments: ["section", "sectionRapidSelected"])
    func rapidsCard(sample: String) throws {
        let state = try #require(Samples.path[sample])
        let rapids = try #require(state.rapids)
        assertAppSnapshot(
            of: river(List { AmenitySection(list: rapids, plain: true) }.listStyle(.plain)), size: Self.card, named: "rapids-\(sample)")
    }

    @Test func riverSegment() throws {
        let state = try #require(Samples.segmentVariants["riverSegment"])
        assertAppSnapshot(of: river(NavigationStack { SegmentPage(state: state) }), named: "riverSegment")
        assertAppSnapshot(of: river(NavigationStack { SegmentPage(state: state) }), size: Self.iPad, named: "riverSegment-iPad")
    }

    @Test(arguments: browse)
    func browse(sample: String) throws {
        let state = try #require(Samples.segmentBrowse[sample])
        assertAppSnapshot(
            of: river(
                NavigationStack {
                    SegmentBrowseView(state: state, memory: SegmentsMapMemory()).navigationBarTitleDisplayMode(.inline)
                }), named: sample)
    }
}
