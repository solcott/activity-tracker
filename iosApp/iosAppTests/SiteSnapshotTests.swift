import SwiftUI
import Testing

@testable import ActivityTracker

/// The dive site page in each of its sample states against their references (sites/site-records, sites/site-names,
/// dev/ios-snapshot-tests), on the samples' clock. Snapshots run outside a session, so the map draws the site's outline as the line
/// preview and loads no tiles (`\.liveMaps`); the samples hold no picture URLs, so pictures are their placeholders. Their words are
/// `SiteTextTests`'.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct SiteSnapshotTests {
    nonisolated private static let samples = ["loading", "failed", "loaded", "refreshing", "refreshFailed", "proposed"]
    nonisolated private static let variants = [
        "renamed", "votingUnavailable", "duplicate", "namesOpen", "aboutOpen", "noViewerDives", "noConditions", "noPhotos",
        "proposedAbout", "duplicateAbout", "summit", "pass", "passCrossed", "cave", "cavern", "crag",
        "cragClosed", "boulderField", "cragNoConditions", "surfSpot", "kiteSpot", "swimSpot", "swimAdvisory", "spotNoReports",
        "venueGym", "venueRecCentre", "venueNoSessions",
    ]
    /// A phone's screen: the map filling it under the sheet headed by the sign, open halfway (ui/card-pages).
    private static let tall = CGSize(width: 393, height: 852)

    private func page(_ state: SiteState) -> some View {
        NavigationStack { SitePage(state: state) }.environment(\.clock, Samples.clock)
    }

    @Test(arguments: samples)
    func diveSite(sample: String) throws {
        let state = try #require(Samples.diveSite[sample])
        assertAppSnapshot(of: page(state), size: Self.tall, named: sample)
    }

    @Test(arguments: variants)
    func diveSiteVariant(sample: String) throws {
        let state = try #require(Samples.diveSiteVariants[sample])
        assertAppSnapshot(of: page(state), size: Self.tall, named: sample)
    }

    /// At an iPad's width: the sign and the list in a column beside the map.
    @Test func diveSiteIPad() throws {
        let state = try #require(Samples.diveSite["loaded"])
        assertAppSnapshot(
            of: page(state).environment(\.horizontalSizeClass, .regular), size: CGSize(width: 1_180, height: 1_600), named: "loaded-iPad")
    }

    /// A cavern's About in the iPad's column: the Access line, entry fee, permit and operator (sites/cave-dive-sites).
    @Test func cavernAccessIPad() throws {
        let state = try #require(Samples.diveSiteVariants["cavernAbout"])
        assertAppSnapshot(
            of: page(state).environment(\.horizontalSizeClass, .regular), size: CGSize(width: 1_180, height: 1_600),
            named: "cavernAbout-iPad")
    }

    /// A rec centre's whole list in the iPad's column: Your sessions here, Sports here, the sport menu, Regulars and Sessions here
    /// (sites/indoor-venues), which the phone's half-open sheet leaves below the fold.
    @Test func venueRecCentreIPad() throws {
        let state = try #require(Samples.diveSiteVariants["venueRecCentre"])
        assertAppSnapshot(
            of: page(state).environment(\.horizontalSizeClass, .regular), size: CGSize(width: 1_180, height: 2_000),
            named: "venueRecCentre-iPad")
    }

    @Test func routeMapStandIn() throws {
        let map = try #require(Samples.diveSite["loaded"]?.routeMap)
        assertAppSnapshot(of: RouteMapView(map: map, expand: {}), size: CGSize(width: 393, height: 240), named: "expandable")
    }
}
