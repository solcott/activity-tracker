import SwiftUI
import Testing

@testable import ActivityTracker

/// Explore in each of its sample states against its references (places/explore, dev/ios-snapshot-tests). Snapshots run outside a session,
/// so the map draws its stand-in in the part the sheet or panel leaves open and loads no tiles (`\.liveMaps`).
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ExploreSnapshotTests {
    nonisolated private static let samples = [
        "loading", "failed", "loaded", "capped", "refreshing", "refreshFailed", "selectedTrail", "selectedSite", "trails", "rideOnPaved",
        "winterValley", "diveSites", "caves", "noCrags", "tooWide", "nameResults", "mixedResults", "nothingHere", "nowhere", "locating",
    ]
    /// Explore in its floating panel, with a place's card in the corner, and with a name searched.
    nonisolated private static let wide = ["loaded", "selectedSite", "mixedResults"]
    private static let onItsSide = CGSize(width: 874, height: 402)
    /// An 11-inch iPad on its side: wide enough for the panel.
    private static let iPad = CGSize(width: 1_180, height: 820)

    @Test(arguments: samples)
    func explore(sample: String) throws {
        let state = try #require(Samples.explore[sample])
        assertAppSnapshot(of: NavigationStack { ExploreView(state: state) }, named: sample)
    }

    /// An iPhone on its side, too short for a sheet: its places, or the chosen one's card, down the leading side.
    @Test(arguments: ["loaded", "selectedSite"])
    func exploreOnItsSide(sample: String) throws {
        let state = try #require(Samples.explore[sample])
        assertAppSnapshot(of: NavigationStack { ExploreView(state: state) }, size: Self.onItsSide, named: sample)
    }

    @Test(arguments: wide)
    func exploreOnAnIPad(sample: String) throws {
        let state = try #require(Samples.explore[sample])
        assertAppSnapshot(of: NavigationStack { ExploreView(state: state) }, size: Self.iPad, named: sample)
    }
}
