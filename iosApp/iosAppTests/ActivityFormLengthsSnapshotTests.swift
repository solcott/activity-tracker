import SwiftUI
import Testing

@testable import ActivityTracker

/// The activity forms' Lengths strip and the sheet of every length against their references (feed/length-editor,
/// dev/ios-snapshot-tests). The sheet is recorded on its own, since one doesn't render in a snapshot of the form that opens it.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ActivityFormLengthsSnapshotTests {
    nonisolated private static let strips = ["toCheck", "good", "many", "corrected", "wrongPool", "unreadable"]
    nonisolated private static let sheets = ["list", "opened", "removed", "selecting", "selectingNone"]

    private static let phone = CGSize(width: 393, height: 852)

    @Test(arguments: strips)
    func strip(sample: String) throws {
        let field = try #require(Samples.lengthsStrips[sample])
        assertAppSnapshot(
            of: Form { ActivityFormLengthsStrip(field: field, isOpen: .constant(true)) }, size: CGSize(width: 393, height: 900),
            named: sample)
    }

    @Test(arguments: ["toCheck", "corrected"])
    func stripLargeText(sample: String) throws {
        let field = try #require(Samples.lengthsStrips[sample])
        assertAppSnapshot(
            of: Form { ActivityFormLengthsStrip(field: field, isOpen: .constant(true)) }.environment(\.dynamicTypeSize, .accessibility2),
            size: CGSize(width: 393, height: 1_600), named: sample)
    }

    @Test(arguments: sheets)
    func sheet(sample: String) throws {
        let sheet = try #require(Samples.lengthsSheets[sample])
        assertAppSnapshot(of: LengthsSheetView(sheet: sheet) { _ in }, size: Self.phone, named: sample)
    }

    @Test(arguments: ["opened", "selecting"])
    func sheetLargeText(sample: String) throws {
        let sheet = try #require(Samples.lengthsSheets[sample])
        assertAppSnapshot(
            of: LengthsSheetView(sheet: sheet) { _ in }.environment(\.dynamicTypeSize, .accessibility2),
            size: CGSize(width: 393, height: 1_600), named: sample)
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.lengthsStrips.keys) == Set(Self.strips))
        #expect(Set(Samples.lengthsSheets.keys) == Set(Self.sheets))
    }
}

/// What the list's selection sends (feed/length-editor).
struct LengthSelectionTests {
    @Test func addedAndRemovedLengthsAreSentInOrder() {
        #expect(LengthSelection.changed(from: [3, 5], to: [3, 9, 7]) == [5, 7, 9])
        #expect(LengthSelection.changed(from: [3], to: [3]).isEmpty)
    }
}
