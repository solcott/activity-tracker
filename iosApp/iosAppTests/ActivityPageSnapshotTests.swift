import SwiftUI
import Testing

@testable import ActivityTracker

/// The activity page in each of its sample states against their references (feed/activity-page-layout, dev/ios-snapshot-tests), on
/// the samples' clock: the shared samples at a phone's size, the states beyond loading and the mosaic's shapes tall enough for the lead
/// card and the strips, and the owner's ride and the mosaic ride at an iPad's width, the trailing column beside the cards, and a page with no cards there as one centred column. Snapshots run outside a session, so the map draws the line preview and loads no
/// tiles (`\.liveMaps`).
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ActivityPageSnapshotTests {
    nonisolated private static let samples = ["loading", "failed", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let variants = [
        "ownRide", "run", "missingZones", "likesShown", "combineSuggestion", "hidden", "segments", "summits", "shared", "ownShared",
        "distancePrs", "typedFigures", "typedLengths", "typedDive", "firstSummit", "hardestSend",
        "metGoal", "crag", "cragHidden", "surfSession", "surfNoSpot", "venueOwn", "venueOther", "venueHidden",
        "postToBluesky", "stillPosted", "stillPostedSignIn", "mentions",
    ]
    /// The mosaic in each shape it takes (feed/activity-page-layout).
    nonisolated private static let mosaics = [
        "photos", "rideNoPower", "diveWithPhoto", "skiDay", "trackDay", "strength", "minimal", "indoorRide", "climbLoading",
    ]
    /// Tall enough for most of a page with cards; taller renders blank (past the snapshot renderer's limit).
    private static let tall = CGSize(width: 393, height: 2_600)
    /// An 11-inch iPad on its side: wide enough for the trailing column beside the cards.
    private static let iPad = CGSize(width: 1_180, height: 1_600)
    /// The same iPad upright, with no room for the column, and a 13-inch one upright, which has it.
    private static let uprightIPad = CGSize(width: 820, height: 1_600)
    private static let uprightLargeIPad = CGSize(width: 1_032, height: 1_376)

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

    /// No charts, segments or lifts: one centred column, not a column beside nothing.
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

    /// The same page upright, on an 11-inch iPad and on a 13-inch one.
    @Test func anIPadUpright() throws {
        let state = try #require(Samples.activityDetailMosaics["photos"])
        let upright = page(state).environment(\.horizontalSizeClass, .regular)
        assertAppSnapshot(of: upright, size: Self.uprightIPad, named: "iPad-upright")
        assertAppSnapshot(of: upright, size: Self.uprightLargeIPad, named: "iPad-upright-large")
    }

    /// A workout's sets in the picture's place, with no frame.
    @Test func strengthOnAnIPad() throws {
        let state = try #require(Samples.activityDetailMosaics["strength"])
        assertAppSnapshot(of: page(state).environment(\.horizontalSizeClass, .regular), size: Self.iPad, named: "strength-iPad")
    }

    /// A wide header's frame: the map alone, beside a portrait photo, which shows whole, or a landscape one,
    /// which takes half, and the portrait one alone.
    @Test(arguments: ["map", "map-portrait", "map-landscape", "portrait"])
    func framedHeader(sample: String) throws {
        let state = try #require(Samples.activityDetailMosaics["photos"])
        let page = try #require(state.content.data as? ActivityDetailPage)
        let photo = try #require(page.activity.media?[sample == "map-landscape" ? 0 : 1])
        let header = framed(page, media: sample == "map" ? [] : [photo], map: sample != "portrait")
        assertAppSnapshot(of: header, size: CGSize(width: 1_180, height: 400), named: "header-\(sample)")
        if sample == "map-portrait" {
            assertAppSnapshot(
                of: header.environment(\.dynamicTypeSize, .accessibility2), size: CGSize(width: 1_180, height: 760),
                named: "header-\(sample)-accessibility2")
        }
    }

    private func framed(_ page: ActivityDetailPage, media: [any LexiconAppPackage.ActivityMediaView], map: Bool) -> some View {
        let card = ActivityCardContent.Companion.shared.of(activity: page.activity.with(media: media), viewerDid: page.viewerDid.value)
        let clock = Samples.clock
        let logbook = LogbookTexts.shared.of(page: page, now: clock.now, zone: clock.kotlinZone)
        let route = map ? ActivityPageTexts.shared.routeMap(page: page) : nil
        return ActivityHeaderView(
            page: page, card: card, logbook: logbook, map: route,
            mosaic: MediaMosaic.Companion.shared.of(hasRoute: map, photoCount: Int32(media.count), hasEffort: false),
            picture: nil, beside: true, paned: true, leading: 16, trailing: 16, jump: { _ in }
        )
        .frame(maxHeight: .infinity, alignment: .top)
        .environment(\.clock, clock)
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

extension ActivityView {
    /// This activity with other photos.
    fileprivate func with(media: [any LexiconAppPackage.ActivityMediaView]) -> ActivityView {
        copy(
            uri: uri, cid: cid, author: author, record: record, likeCount: likeCount, commentCount: commentCount, indexedAt: indexedAt,
            descriptionFacets: descriptionFacets, visibility: visibility, viewer: viewer, recordings: recordings, members: members,
            combinedInto: combinedInto, media: media, details: details, gear: gear, group: group, clubEvent: clubEvent, ticks: ticks,
            tickSummary: tickSummary, site: site, siteSession: siteSession, siteInside: siteInside, diveSite: diveSite,
            sitesReached: sitesReached, labels: labels, goalsMet: goalsMet, highlights: highlights, sharedFrom: sharedFrom, type: type)
    }
}

/// How a wide header's frame gives one photo room (feed/activity-page-layout).
struct FramedMosaicTests {
    private let frame = CGSize(width: 368, height: 300)

    @Test func aPortraitPhotoShowsWholeBesideTheMap() {
        #expect(FramedMosaic.besideOne(0.6, in: frame, gap: 2) == 180)
    }

    @Test func theMapKeepsTwoFifthsOfTheFrame() {
        let photo = FramedMosaic.besideOne(0.9, in: frame, gap: 2)
        #expect(abs(frame.width - 2 - photo - frame.width * 0.4) < 0.01)
    }

    @Test func anyOtherPhotoTakesHalfTheFrame() {
        #expect(FramedMosaic.besideOne(4.0 / 3, in: frame, gap: 2) == 183)
        #expect(FramedMosaic.besideOne(nil, in: frame, gap: 2) == 183)
    }

    @Test func aPortraitPhotoAloneIsFramedAtItsOwnShape() {
        #expect(FramedMosaic.alone(0.75, in: frame) == CGSize(width: 225, height: 300))
        // Taller than its shape at the column's width: whole still, at that width.
        #expect(FramedMosaic.alone(0.5, in: CGSize(width: 100, height: 300)) == CGSize(width: 100, height: 200))
        #expect(FramedMosaic.alone(1.5, in: frame) == frame)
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
