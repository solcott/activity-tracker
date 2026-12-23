import Foundation
import Testing

@testable import ActivityTracker

/// What the recording screen says and offers (record/gps-recording, dev/shared-display-text). The rules are Kotlin's, with their own
/// tests; these hold that Swift reads each on the shared samples, and the catalog words each as the shared screen does.
@MainActor
struct RecordTextTests {
    private func read(_ text: any AppText) -> String { AppStrings.string(text) }

    @Test func eachStatusOffersItsControls() throws {
        let texts = RecordTexts.shared
        let idle = try #require(Samples.record["loaded"])
        #expect(texts.controls(state: idle).map(\.action) == [.Start])
        #expect(texts.typeChangeable(state: idle))
        let recording = try #require(Samples.record["recording"])
        #expect(texts.controls(state: recording).map(\.action) == [.Pause, .Finish])
        #expect(!texts.typeChangeable(state: recording))
        let paused = try #require(Samples.record["paused"])
        #expect(texts.controls(state: paused).map { read($0.label) } == ["Resume", "Finish"])
    }

    @Test func theFiguresReadInTheAthletesUnits() throws {
        let texts = RecordTexts.shared
        let ride = try #require(Samples.record["recording"])
        #expect(read(texts.elapsed(state: ride)) == "42:00")
        let metric = texts.stats(state: ride, units: .Metric).map { read($0.label) }
        #expect(metric == ["Distance", "Speed", "Elevation"])
        let run = try #require(Samples.recordVariants["run"])
        let imperial = texts.stats(state: run, units: .Imperial)
        #expect(read(imperial[0].value).hasSuffix("mi"))
        #expect(read(imperial[1].label) == "Pace")
        #expect(read(imperial[2].value).hasSuffix("ft"))
    }

    @Test func theNoticesAreWorded() throws {
        let texts = RecordTexts.shared
        let refused = try #require(Samples.recordVariants["locationRefused"])
        #expect(read(try #require(texts.readyNotice(state: refused))).contains("Settings"))
        #expect(texts.controls(state: refused).map { read($0.label) } == ["Open Settings"])
        let unasked = try #require(Samples.recordVariants["noPermission"])
        #expect(texts.controls(state: unasked).map(\.action) == [.Start])
        #expect(unasked.enabled(action: .Start))
        #expect(read(texts.discardConfirm).hasPrefix("Discard this recording?"))
    }

    @Test func liveSegmentsAreWorded() throws {
        let texts = RecordTexts.shared
        let on = try #require(Samples.record["onSegment"])
        let card = try #require(on.segments.current)
        #expect(read(texts.segmentProgress(card: card, units: .Metric)) == "1.2 of 2.0 km")
        #expect(texts.segmentFigures(card: card, units: .Metric).map { read($0.value) } == ["4:02", "\u{2212}0:12"])
        let done = try #require(Samples.record["segmentDone"])
        let row = try #require(done.segments.justDone)
        #expect(read(texts.segmentDone) == "Segment done")
        #expect(read(texts.segmentTime(row: row)) == "6:31")
        let rows = done.segments.done.elements(as: DoneSegmentRow.self)
        #expect(rows.map { read(texts.doneLine(row: $0)) } == ["Done \u{00B7} 18 s faster than your best", "Done"])
    }
}
