import SwiftUI
import Testing

@testable import ActivityTracker

/// Climbing routes and ticks against their references (climbing/route-records, climbing/route-ticks, dev/ios-snapshot-tests), on the
/// samples' clock: the route page (and a proposed route's), a crag's routes and its Routes card, Add route, Edit activity's Routes strip
/// and tick sheet, the activity's Routes card, the climbing pyramid and the profile's Climbing card. Snapshots run outside a session, so
/// the crag's map draws its ring as the line preview and loads no tiles.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct RouteSnapshotTests {
    nonisolated private static let routeSamples = ["loading", "failed", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let routeVariants = ["proposed", "noConsensus", "boulder", "noAscents"]
    nonisolated private static let cragRoutesSamples = [
        "loading", "failed", "empty", "loaded", "refreshing", "refreshFailed", "loadingMore", "pageFailed", "end",
    ]
    nonisolated private static let cragRoutesVariants = ["sport", "searching"]
    nonisolated private static let createRouteSamples = ["loading", "failed", "loaded", "invalid", "duplicate"]
    nonisolated private static let pyramidSamples = [
        "loading", "failed", "loaded", "empty", "refreshing", "refreshFailed", "grade", "systems",
    ]
    nonisolated private static let tickSheets = ["new", "existing", "boulder"]
    nonisolated private static let activityRoutes = ["routes", "routesNoCrag", "ownRoutes"]

    /// A phone's screen: the map filling it under the sheet headed by the sign, open halfway.
    private static let tall = CGSize(width: 393, height: 852)

    @Test(arguments: routeSamples + routeVariants)
    func route(sample: String) throws {
        let state = try #require(Samples.route[sample] ?? Samples.routeVariants[sample])
        assertAppSnapshot(
            of: NavigationStack { RoutePage(state: state) }.environment(\.clock, Samples.clock), size: Self.tall, named: sample)
    }

    /// At an iPad's width: the sign and the list in a column beside the map.
    @Test func routeIPad() throws {
        let state = try #require(Samples.route["loaded"])
        assertAppSnapshot(
            of: NavigationStack { RoutePage(state: state) }.environment(\.clock, Samples.clock)
                .environment(\.horizontalSizeClass, .regular),
            size: CGSize(width: 1_180, height: 1_200), named: "loaded-iPad")
    }

    /// Pushed over the crag's routes: the stack's own back button, named for the crag (`backButtonTitle`), not the page's title.
    @Test func routeOverCragRoutes() throws {
        let crag = try #require(Samples.cragRoutes["loaded"])
        let route = try #require(Samples.route["loaded"])
        assertAppSnapshot(
            of: NavigationStack {
                CragRoutesView(state: crag).navigationDestination(isPresented: .constant(true)) { RoutePage(state: route) }
            }
            .environment(\.clock, Samples.clock), size: Self.tall, named: "overCragRoutes")
    }

    @Test(arguments: cragRoutesSamples + cragRoutesVariants)
    func cragRoutes(sample: String) throws {
        let state = try #require(Samples.cragRoutes[sample] ?? Samples.cragRoutesVariants[sample])
        assertAppSnapshot(of: NavigationStack { CragRoutesView(state: state) }, size: CGSize(width: 393, height: 1_200), named: sample)
    }

    /// The crag page's Routes card on its own, since the page's sheet rests above it.
    @Test func cragRoutesCard() throws {
        let card = try #require(Samples.diveSiteVariants["crag"]?.routes)
        assertAppSnapshot(
            of: List { CragRoutesSection(card: card) { _ in } }.openPage(), size: CGSize(width: 393, height: 900), named: "card")
    }

    @Test(arguments: createRouteSamples)
    func createRoute(sample: String) throws {
        let state = try #require(Samples.createRoute[sample] ?? Samples.createRouteVariants[sample])
        assertAppSnapshot(of: NavigationStack { CreateRouteView(state: state) }, size: CGSize(width: 393, height: 1_000), named: sample)
    }

    /// The Routes strip open: Alice's three ticks with Add route, and with Add route open over the crag's routes by grade.
    @Test(arguments: ["ticks", "adding"])
    func ticksStrip(sample: String) {
        let field = sample == "adding" ? Samples.ticksAdding : Samples.ticks
        assertAppSnapshot(
            of: Form { ActivityFormTicksStrip(field: field, isOpen: .constant(true)) }, size: CGSize(width: 393, height: 900),
            named: sample)
    }

    /// The tick sheet's content, since a sheet doesn't render in a snapshot of the form that opens it.
    @Test(arguments: tickSheets)
    func tickSheet(sample: String) throws {
        let sheet = try #require(Samples.tickSheets[sample])
        assertAppSnapshot(of: TickSheetView(sheet: sheet) { _ in }, size: CGSize(width: 393, height: 1_300), named: sample)
    }

    /// The activity page's Routes card on its own: after the Crag card, without it, and the owner's with the Ticks mark.
    @Test(arguments: activityRoutes)
    func activityRoutesCard(sample: String) throws {
        let page = try #require(Samples.activityDetailVariants[sample]?.content.data as? ActivityDetailPage)
        assertAppSnapshot(of: List { ActivityRoutesSection(page: page) }, size: CGSize(width: 393, height: 520), named: sample)
    }

    @Test(arguments: pyramidSamples)
    func pyramid(sample: String) throws {
        let state = try #require(Samples.climbingPyramid[sample])
        assertAppSnapshot(
            of: NavigationStack { ClimbingPyramidView(state: state) }, size: CGSize(width: 393, height: 1_000), named: sample)
    }

    /// The profile's Climbing card on its own, since the page's lists push it below a phone's screen.
    @Test func climbingCard() throws {
        let state = try #require(Samples.profileVariants["climbing"])
        assertAppSnapshot(
            of: List { ProfileClimbingCard(state: state) {} }.openPage(), size: CGSize(width: 393, height: 300), named: "card")
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.route.keys) == Set(Self.routeSamples))
        #expect(Set(Samples.routeVariants.keys) == Set(Self.routeVariants))
        #expect(Set(Samples.cragRoutes.keys) == Set(Self.cragRoutesSamples))
        #expect(Set(Samples.cragRoutesVariants.keys) == Set(Self.cragRoutesVariants))
        #expect(Set(Samples.createRoute.keys).union(Samples.createRouteVariants.keys) == Set(Self.createRouteSamples))
        #expect(Set(Samples.climbingPyramid.keys) == Set(Self.pyramidSamples))
    }
}
