import SwiftUI
import Testing

@testable import ActivityTracker

/// Trail reports' own screens against their references (segments/trail-reports, dev/ios-snapshot-tests), on the samples' clock: every
/// report on a segment in each loading state and a photo full screen; the Trail page's conditions are `InteractiveMapsSnapshotTests`'
/// "conditions" path sample. Snapshots run outside a session, so the photos draw their placeholders.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct TrailReportsSnapshotTests {
    nonisolated private static let reports = ["loading", "failed", "loaded"]

    @Test(arguments: reports)
    func trailReports(sample: String) throws {
        let state = try #require(Samples.trailReports[sample])
        let page = NavigationStack { TrailReportsView(state: state) }.environment(\.clock, Samples.clock)
        assertAppSnapshot(of: page, named: sample)
    }

    @Test(arguments: ["anotherOpen", "olderOpen", "fromClub", "mentions"])
    func trailReportsOpen(sample: String) throws {
        let state = try #require(Samples.trailReportsVariants[sample])
        let page = NavigationStack { TrailReportsView(state: state) }.environment(\.clock, Samples.clock)
        assertAppSnapshot(of: page, named: sample)
    }

    @Test func trailPhotos() {
        assertAppSnapshot(of: NavigationStack { TrailPhotosView(state: Samples.trailPhotos) }, named: "photo")
    }

    /// A water spot's reports (sites/water-spots): its own tags with the water's temperature, and a place mentioned.
    @Test func siteReports() {
        let page = NavigationStack { TrailReportsView(state: Samples.siteReports) }.environment(\.clock, Samples.clock)
        assertAppSnapshot(of: page, named: "spot")
    }

    /// The viewer's own on a crag's report (sites/crags): no menu and no See segment.
    @Test func sitePhotos() {
        assertAppSnapshot(of: NavigationStack { TrailPhotosView(state: Samples.sitePhotos) }, named: "photo")
    }

}
