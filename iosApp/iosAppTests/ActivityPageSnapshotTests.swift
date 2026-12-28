import SwiftUI
import Testing

@testable import ActivityTracker

/// The activity page in each of its sample states against their references (feed/activity-page-layout, dev/ios-snapshot-tests), on
/// the samples' clock: the shared samples at a phone's size, the states beyond loading and the mosaic's shapes tall enough for the lead
/// card and the strips, and the owner's ride and the mosaic ride at an iPad's width, the pane beside the cards, and a page with no cards there as one centred column. Snapshots run outside a session, so the map draws the line preview and loads no
/// tiles (`\.liveMaps`).
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ActivityPageSnapshotTests {
    nonisolated private static let samples = ["loading", "failed", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let variants = [
        "ownRide", "run", "missingZones", "likesShown", "combineSuggestion", "hidden", "segments", "summits", "shared", "ownShared",
        "distancePrs", "firstSummit", "hardestSend",
        "metGoal", "crag", "cragHidden", "surfSession", "surfNoSpot", "venueOwn", "venueOther", "venueHidden",
        "postToBluesky", "stillPosted", "stillPostedSignIn", "mentions",
    ]
    /// The mosaic in each shape it takes (feed/activity-page-layout).
    nonisolated private static let mosaics = [
        "photos", "rideNoPower", "diveWithPhoto", "skiDay", "trackDay", "strength", "minimal", "indoorRide", "climbLoading",
    ]
    /// Tall enough for most of a page with cards; taller renders blank (past the snapshot renderer's limit).
    private static let tall = CGSize(width: 393, height: 2_600)
    /// An 11-inch iPad on its side: wide enough for the pane beside the cards.
    private static let iPad = CGSize(width: 1_180, height: 1_600)

    private func page(_ state: ActivityDetailState) -> some View {
        NavigationStack { ActivityPage(state: state) }.environment(\.clock, Samples.clock)
    }

    @Test(arguments: samples)
    func activity(sample: String) throws {
        let state = try #require(Samples.activityDetail[sample])
        assertAppSnapshot(of: page(state), size: CGSize(width: 393, height: 1_400), named: sample)
    }

    @Test(arguments: variants)
    func activityVariant(sample: String) throws {
        let state = try #require(Samples.activityDetailVariants[sample])
        assertAppSnapshot(of: page(state), size: Self.tall, named: sample)
    }

    /// The segments' marks at an accessibility text size: they wrap under their names.
    @Test func segmentMarksAtAccessibilitySize() throws {
        let state = try #require(Samples.activityDetailVariants["firstTimes"])
        assertAppSnapshot(
            of: page(state).environment(\.dynamicTypeSize, .accessibility2), size: Self.tall, named: "firstTimes-accessibility2")
    }

    /// The athlete's own ride's Race card (segments/race-boards): its switch off, on, and with the sign-in-again note.
    @Test(arguments: ["raceOff", "raceOn", "raceSignIn"])
    func race(sample: String) throws {
        let state = try #require(Samples.activityDetailRaces[sample])
        assertAppSnapshot(of: page(state), size: CGSize(width: 393, height: 1_400), named: sample)
    }

    @Test func ownRideOnAnIPad() throws {
        let state = try #require(Samples.activityDetailVariants["ownRide"])
        assertAppSnapshot(
            of: page(state).environment(\.horizontalSizeClass, .regular), size: Self.iPad, named: "iPad")
    }

    /// No charts, segments or lifts: one centred column, not a pane beside nothing.
    @Test func noCardsOnAnIPad() throws {
        let state = try #require(Samples.activityDetailVariants["noCards"])
        assertAppSnapshot(
            of: page(state).environment(\.horizontalSizeClass, .regular), size: Self.iPad, named: "noCards-iPad")
    }

    @Test(arguments: mosaics)
    func mosaic(sample: String) throws {
        let state = try #require(Samples.activityDetailMosaics[sample])
        assertAppSnapshot(of: page(state), size: Self.tall, named: "mosaic-\(sample)")
    }

    @Test func mosaicOnAnIPad() throws {
        let state = try #require(Samples.activityDetailMosaics["photos"])
        assertAppSnapshot(
            of: page(state).environment(\.horizontalSizeClass, .regular), size: Self.iPad, named: "mosaic-iPad")
    }

    /// The cards the tall images cut off: elevation with grade titled under it, and the laps table.
    @Test func lapsAndElevationCards() {
        let cards = List {
            MetricCardSection(card: Samples.rideElevation, charts: Samples.rideCharts, missingZones: false, setThresholds: {})
            MetricCardSection(card: Samples.rideLaps, charts: Samples.rideCharts, missingZones: false, setThresholds: {})
        }
        .listStyle(.insetGrouped)
        assertAppSnapshot(of: cards, size: CGSize(width: 393, height: 900), named: "cards")
    }

    /// The cards' header rows at the largest text size: the sparkline goes under the figures, and no word breaks.
    @Test func cardHeadersAtTheLargestTextSize() {
        let headers = List {
            CardHeaderRow(card: Samples.rideHeartRate, charts: Samples.rideCharts, open: false) {}
            CardHeaderRow(card: Samples.rideElevation, charts: Samples.rideCharts, open: false) {}
            CardHeaderRow(card: Samples.rideElevation, charts: Samples.rideCharts, open: true) {}
            CardHeaderRow(card: Samples.rideLaps, charts: Samples.rideCharts, open: true, toggle: nil)
        }
        .listStyle(.insetGrouped)
        assertAppSnapshot(
            of: headers.dynamicTypeSize(.accessibility5), size: CGSize(width: 393, height: 1_500), named: "cardHeaders-accessibility5")
    }

    @Test func activityCharts() {
        assertAppSnapshot(of: DesignGallery.activityCharts, size: CGSize(width: 393, height: 520), named: "activityCharts")
    }
}

/// How a figure's value splits for its unit to read smaller (feed/activity-page-layout "Readable figures"), as Kotlin splits it.
struct FigurePartsTests {
    private func runs(_ value: String) -> [String] {
        FigureParts.shared.of(value: value).map { "\($0.isNumber ? "#" : "")\($0.text)" }
    }

    @Test func aNumberAndItsUnitSplit() {
        #expect(runs("7.83 mi") == ["#7.83", " mi"])
    }

    @Test func aTimeIsOneNumber() {
        #expect(runs("1:02:03") == ["#1:02:03"])
    }

    @Test func aUnitDoesNotBreakInside() {
        #expect(runs("1:59 /100 yd") == ["#1:59", " \u{200B}/\u{2060}", "#100", "\u{00A0}yd"])
    }

    @Test func textWithoutANumberIsOnePart() {
        #expect(runs("Edge 840").first == "Edge\u{00A0}")
        #expect(runs("Road bike") == ["Road\u{00A0}bike"])
    }

    @Test func theOwnersMenuHasAnIconForEveryAction() {
        for action in [ActivityMenuAction.Edit, .Split, .Export, .Delete] {
            _ = ActivityPageMenu.icon(action)
        }
        #expect(ActivityPageMenu.icon(.Delete) == .delete)
    }
}
