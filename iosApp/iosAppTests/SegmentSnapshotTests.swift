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
        "conditionsAsk", "conditionsOfficialClosed", "conditionsOfficialOpen",
    ]
    nonisolated private static let variants = [
        "openStreetMap", "boardsFailed", "duplicate", "group", "oneWay", "groupByClimb", "localDataset",
    ]
    /// Tall enough for the whole page down to its efforts.
    private static let tall = CGSize(width: 393, height: 1_700)

    private func page(_ state: SegmentState) -> some View {
        NavigationStack { SegmentPage(state: state) }.environment(\.clock, Samples.clock)
    }

    @Test(arguments: samples)
    func segment(sample: String) throws {
        let state = try #require(Samples.segment[sample])
        assertAppSnapshot(of: page(state), size: Self.tall, named: sample, precision: Snapshots.barButtons)
    }

    @Test(arguments: variants)
    func segmentVariant(sample: String) throws {
        let state = try #require(Samples.segmentVariants[sample])
        assertAppSnapshot(of: page(state), size: Self.tall, named: sample, precision: Snapshots.barButtons)
    }

    /// A detail's sheet and the suggest picker (segments/trail-detail-suggestions), drawn alone as their sheets show them.
    @Test func trailSheet() throws {
        let state = try #require(Samples.segment["trailSheet"])
        let sheet = try #require(state.trail.sheet)
        assertAppSnapshot(
            of: TrailSheetView(sheet: sheet, fields: state.trail), size: CGSize(width: 393, height: 700), named: "trailSheet",
            precision: Snapshots.barButtons)
    }

    @Test func trailPicker() throws {
        let state = try #require(Samples.segment["trailSuggest"])
        let picker = try #require(state.trail.picker)
        assertAppSnapshot(
            of: TrailPickerView(picker: picker, send: { _ in }), size: CGSize(width: 393, height: 700), named: "trailPicker",
            precision: Snapshots.barButtons)
    }

    /// The report sheet (segments/trail-reports), drawn alone as its sheet shows it, and adding photos from the viewer's rides as the
    /// sheet's stack pushes it.
    @Test func reportSheet() throws {
        let state = try #require(Samples.segment["reportSheet"])
        let sheet = try #require(state.reports.sheet)
        assertAppSnapshot(
            of: TrailReportSheetView(sheet: sheet, fields: state.reports), size: CGSize(width: 393, height: 1_500), named: "reportSheet",
            precision: Snapshots.barButtons)
    }

    @Test func reportAddPhotos() throws {
        let state = try #require(Samples.segment["reportAddPhotos"])
        let adding = try #require(state.reports.addPhotos)
        assertAppSnapshot(
            of: NavigationStack { TrailAddPhotosView(adding: adding, send: { _ in }) }, size: CGSize(width: 393, height: 700),
            named: "reportAddPhotos", precision: Snapshots.barButtons)
    }

    @Test func imperialProfile() throws {
        let state = try #require(Samples.segmentVariants["openStreetMap"])
        assertAppSnapshot(
            of: page(state).environment(\.stats, Stats(units: .Imperial)), size: Self.tall, named: "imperial",
            precision: Snapshots.barButtons)
    }
}
