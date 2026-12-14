import SwiftUI
import Testing

@testable import ActivityTracker

/// Amenities beside places (places/amenities, dev/ios-snapshot-tests): the Along the way card on the trail page with a row open and on
/// the segment page, a dive site's Dive centres nearby, browse's card pinned on an amenity and the enlarged segment map's, light and dark.
/// Each card is drawn alone in its list at a phone's width, and its page at an iPad's, where the column shows the card in its place.
/// Snapshots run outside a session, so maps draw their stand-ins (`\.liveMaps`), the selected disc placed on the route's.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct AmenitySnapshotTests {
    /// An 11-inch iPad on its side, tall enough for the column to reach the card.
    private static let iPad = CGSize(width: 1_180, height: 1_600)
    private static let card = CGSize(width: 393, height: 760)

    @ViewBuilder private func section(_ list: AmenityList, plain: Bool = false) -> some View {
        if plain {
            List { AmenitySection(list: list, plain: true) }.listStyle(.plain)
        } else {
            List { AmenitySection(list: list) }.listStyle(.insetGrouped)
        }
    }

    @Test func trailRowOpen() throws {
        let state = try #require(Samples.path["trailAmenitySelected"])
        let list = try #require(state.amenities)
        assertAppSnapshot(of: section(list, plain: true), size: Self.card, named: "trailRowOpen")
        assertAppSnapshot(of: NavigationStack { PathPage(state: state) }, size: Self.iPad, named: "trailRowOpen-iPad")
    }

    @Test func segment() throws {
        let state = try #require(Samples.segmentVariants["segmentWithAmenities"])
        let list = try #require(state.amenities)
        assertAppSnapshot(of: section(list), size: Self.card, named: "segment")
        assertAppSnapshot(
            of: NavigationStack { SegmentPage(state: state) }.environment(\.clock, Samples.clock), size: Self.iPad,
            named: "segment-iPad")
    }

    @Test func diveSiteNearby() throws {
        let state = try #require(Samples.diveSiteVariants["diveSiteNearby"])
        let list = try #require(state.amenities)
        assertAppSnapshot(of: section(list), size: Self.card, named: "diveSiteNearby")
        assertAppSnapshot(
            of: NavigationStack { SitePage(state: state) }.environment(\.clock, Samples.clock), size: Self.iPad,
            named: "diveSiteNearby-iPad")
    }

    @Test func browsePin() throws {
        let state = try #require(Samples.segmentBrowse["browseAmenityPinned"])
        assertAppSnapshot(
            of: NavigationStack {
                SegmentBrowseView(state: state, memory: SegmentsMapMemory()).navigationBarTitleDisplayMode(.inline)
            }, named: "browsePin")
    }

    @Test func enlargedMapPin() throws {
        let state = try #require(Samples.segmentMap["amenityPinned"])
        assertAppSnapshot(of: NavigationStack { SegmentMapView(state: state) }, named: "enlargedMapPin")
    }
}
