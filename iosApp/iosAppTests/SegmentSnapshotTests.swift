import SwiftUI
import Testing

@testable import ActivityTracker

/// The segment page in each of its sample states against their references (segments/segment-page, segments/segment-efforts,
/// segments/segment-elevation,
/// segments/segment-names, segments/trail-reports, dev/ios-snapshot-tests), on the samples' clock. Snapshots run outside a session, so the map draws the line
/// preview and loads no tiles (`\.liveMaps`). Their words are `SegmentTextTests`'.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct SegmentSnapshotTests {
    nonisolated private static let samples = [
        "loading", "failed", "loaded", "refreshing", "refreshFailed", "renamed", "votingUnavailable", "lift", "elevation",
        "elevationFromEfforts", "trail", "trailCommunity", "trailQuickCheck", "trailInvite", "conditions", "conditionsClosed",
        "conditionsAsk", "conditionsOfficialClosed", "conditionsOfficialOpen", "stewardClosed", "stewardDisagrees", "raceOrganizer",
        "scheduledClosure",
    ]
    nonisolated private static let variants = [
        "openStreetMap", "boardsFailed", "duplicate", "group", "oneWay", "groupByClimb", "localDataset", "snowmobile",
        "snowmobileNoRides", "sled", "runningTrack", "runningTrackNoSessions", "velodrome", "cycleCircuit", "kartCircuit", "pumpTrack",
    ]
    /// A phone's screen: the map filling it under the sheet headed by the sign, open halfway (ui/card-pages).
    private static let tall = CGSize(width: 393, height: 852)

    private func page(_ state: SegmentState) -> some View {
        NavigationStack { SegmentPage(state: state) }.environment(\.clock, Samples.clock)
    }

    @Test(arguments: samples)
    func segment(sample: String) throws {
        let state = try #require(Samples.segment[sample])
        assertAppSnapshot(of: page(state), size: Self.tall, named: sample)
    }

    @Test(arguments: variants)
    func segmentVariant(sample: String) throws {
        let state = try #require(Samples.segmentVariants[sample])
        assertAppSnapshot(of: page(state), size: Self.tall, named: sample)
    }

    /// The viewer's efforts, which the phone's sheet ends above: Best on the fastest, a past PR in the quiet badge, and one with neither.
    @Test func effortMarks() throws {
        let state = try #require(Samples.segmentVariants["openStreetMap"])
        let rows = List {
            OpenGroup(top: 0) {
                ForEach(Array(state.efforts.elements(as: EffortView.self).enumerated()), id: \.offset) { _, effort in
                    EffortRowView(effort: effort) {}
                }
            }
        }
        .openPage()
        assertAppSnapshot(of: rows, size: CGSize(width: 393, height: 380), named: "effortMarks")
    }

    /// The Conditions card of a steward's closure scheduled ahead of its start ("Closes Sat …", segments/trail-updates), drawn alone in an
    /// open list as the page's shows it, since the page's sheet opens halfway over the map with the card below the fold.
    @Test func scheduledClosureConditions() throws {
        let state = try #require(Samples.segment["scheduledClosure"])
        let card = try #require(state.reports.card)
        assertAppSnapshot(
            of: List { TrailConditionsSection(fields: state.reports, card: card) }.openPage()
                .environment(\.clock, Samples.clock),
            size: CGSize(width: 393, height: 500), named: "scheduledClosureConditions")
    }

    /// A detail's sheet and the suggest picker (segments/trail-detail-suggestions), drawn alone as their sheets show them.
    @Test func trailSheet() throws {
        let state = try #require(Samples.segment["trailSheet"])
        let sheet = try #require(state.trail.sheet)
        assertAppSnapshot(
            of: TrailSheetView(sheet: sheet, fields: state.trail), size: CGSize(width: 393, height: 700), named: "trailSheet")
    }

    @Test func trailPicker() throws {
        let state = try #require(Samples.segment["trailSuggest"])
        let picker = try #require(state.trail.picker)
        assertAppSnapshot(
            of: TrailPickerView(picker: picker, send: { _ in }), size: CGSize(width: 393, height: 700), named: "trailPicker")
    }

    /// The report sheet (segments/trail-reports), drawn alone as its sheet shows it, and adding photos from the viewer's rides as the
    /// sheet's stack pushes it.
    @Test func reportSheet() throws {
        let state = try #require(Samples.segment["reportSheet"])
        let sheet = try #require(state.reports.sheet)
        assertAppSnapshot(
            of: TrailReportSheetView(sheet: sheet, fields: state.reports), size: CGSize(width: 393, height: 1_500), named: "reportSheet")
    }

    /// The report sheet with the list an @ in its note opens over its foot (feed/mentions), and the Conditions card's note, whose mentions
    /// are only coloured.
    @Test func reportSheetMentions() throws {
        let state = try #require(Samples.segment["reportSheetMentions"])
        let sheet = try #require(state.reports.sheet)
        assertAppSnapshot(of: TrailReportSheetView(sheet: sheet, fields: state.reports), named: "reportSheetMentions")
    }

    @Test func conditionsMentions() throws {
        let state = try #require(Samples.segment["conditionsMentions"])
        let card = try #require(state.reports.card)
        assertAppSnapshot(
            of: List { TrailConditionsSection(fields: state.reports, card: card) }.openPage()
                .environment(\.clock, Samples.clock),
            size: CGSize(width: 393, height: 500), named: "conditionsMentions")
    }

    @Test func reportAddPhotos() throws {
        let state = try #require(Samples.segment["reportAddPhotos"])
        let adding = try #require(state.reports.addPhotos)
        assertAppSnapshot(
            of: NavigationStack { TrailAddPhotosView(adding: adding, send: { _ in }) }, size: CGSize(width: 393, height: 700),
            named: "reportAddPhotos")
    }

    @Test func imperialProfile() throws {
        let state = try #require(Samples.segmentVariants["openStreetMap"])
        assertAppSnapshot(
            of: page(state).environment(\.stats, Stats(units: .Imperial)), size: Self.tall, named: "imperial")
    }
}
