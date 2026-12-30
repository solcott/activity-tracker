import SwiftUI
import Testing

@testable import ActivityTracker

/// The activity forms' Dive strip and a tank's sheet against their references (feed/dive-editor, dev/ios-snapshot-tests). The sheet is
/// recorded on its own, since one doesn't render in a snapshot of the form that opens it.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ActivityFormDiveSnapshotTests {
    nonisolated private static let strips = [
        "none", "twoTanks", "more", "imperial", "wrong", "freediving", "sparseTanks", "recorded", "recordedCorrected", "recordedGaps",
    ]
    nonisolated private static let sheets = [
        "existing", "new", "storedSize", "otherMix", "imperial", "wrong", "recorded", "recordedOther", "recordedStart",
    ]

    @Test(arguments: strips)
    func strip(sample: String) throws {
        let field = try #require(Samples.diveStrips[sample])
        assertAppSnapshot(
            of: Form { ActivityFormDiveStrip(field: field, isOpen: .constant(true)) }, size: CGSize(width: 393, height: 1_000),
            named: sample)
    }

    @Test(arguments: ["more", "wrong", "recordedCorrected"])
    func stripLargeText(sample: String) throws {
        let field = try #require(Samples.diveStrips[sample])
        assertAppSnapshot(
            of: Form { ActivityFormDiveStrip(field: field, isOpen: .constant(true)) }.environment(\.dynamicTypeSize, .accessibility2),
            size: CGSize(width: 393, height: 2_200), named: sample)
    }

    @Test(arguments: sheets)
    func sheet(sample: String) throws {
        let sheet = try #require(Samples.tankSheets[sample])
        assertAppSnapshot(of: TankSheetView(sheet: sheet) { _ in }, size: CGSize(width: 393, height: 1_250), named: sample)
    }

    @Test(arguments: ["otherMix", "imperial", "recorded"])
    func sheetLargeText(sample: String) throws {
        let sheet = try #require(Samples.tankSheets[sample])
        assertAppSnapshot(
            of: TankSheetView(sheet: sheet) { _ in }.environment(\.dynamicTypeSize, .accessibility2),
            size: CGSize(width: 393, height: 2_200), named: sample)
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.diveStrips.keys) == Set(Self.strips))
        #expect(Set(Samples.tankSheets.keys) == Set(Self.sheets))
    }
}
