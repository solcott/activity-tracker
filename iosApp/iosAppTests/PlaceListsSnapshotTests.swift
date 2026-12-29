import SwiftUI
import Testing

@testable import ActivityTracker

/// The place pages' lists whole (ui/card-pages, dev/ios-snapshot-tests), on a phone's sheet the parts below its fold: every group of a
/// trail, a river section, a segment and a site at a phone's width, light and dark, and a trail at an accessibility text size.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct PlaceListsSnapshotTests {
    private static let whole = CGSize(width: 393, height: 1_700)
    /// Taller pictures than this come out blank.
    private static let tallest = CGSize(width: 393, height: 2_400)

    /// `list` on its sheet's edges and ground.
    private func sheet(_ list: some View) -> some View {
        list
            .environment(\.columnEdges, OpenEdges())
            .scrollContentBackground(.hidden)
            .background(MapSheetStyle.background)
            .environment(\.clock, Samples.clock)
    }

    @Test(arguments: ["stewarded", "media", "sectionMediaExpanded", "trailExpanded"])
    func trail(sample: String) throws {
        let state = try #require(Samples.path[sample])
        assertAppSnapshot(of: sheet(PathPage(state: state).list(wide: false)), size: Self.whole, named: sample)
    }

    @Test func river() throws {
        let state = try #require(Samples.path["section"])
        assertAppSnapshot(of: sheet(PathPage(state: state).list(wide: false)), size: Self.whole, named: "section")
    }

    @Test func trailLargeText() throws {
        let state = try #require(Samples.path["stewarded"])
        assertAppSnapshot(
            of: sheet(PathPage(state: state).list(wide: false)).environment(\.dynamicTypeSize, .accessibility2), size: Self.tallest,
            named: "stewarded-large")
    }

    @Test(arguments: ["trailQuickCheck", "trailInvite", "trailCommunity", "conditions"])
    func segment(sample: String) throws {
        let state = try #require(Samples.segment[sample])
        let segment = try #require(state.segment)
        assertAppSnapshot(of: sheet(SegmentPage(state: state).list(segment)), size: Self.whole, named: sample)
    }

    @Test(arguments: ["openStreetMap", "duplicate"])
    func segmentVariant(sample: String) throws {
        let state = try #require(Samples.segmentVariants[sample])
        let segment = try #require(state.segment)
        assertAppSnapshot(of: sheet(SegmentPage(state: state).list(segment)), size: Self.whole, named: sample)
    }

    @Test(arguments: ["aboutOpen", "namesOpen", "crag", "venueRecCentre"])
    func site(sample: String) throws {
        let state = try #require(Samples.diveSiteVariants[sample])
        let site = try #require(state.site)
        assertAppSnapshot(of: sheet(SitePage(state: state).list(site)), size: Self.whole, named: sample)
    }
}
