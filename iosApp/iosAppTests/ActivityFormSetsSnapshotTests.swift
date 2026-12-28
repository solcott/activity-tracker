import SwiftUI
import Testing

@testable import ActivityTracker

/// The activity forms' Sets strip, an exercise's sheet and the exercise list against their references (feed/set-editor,
/// dev/ios-snapshot-tests). The sheets are recorded on their own, since one doesn't render in a snapshot of the form that opens it.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ActivityFormSetsSnapshotTests {
    nonisolated private static let strips = ["none", "three", "circuit", "longNames", "unreadable"]
    nonisolated private static let sheets = ["existing", "new", "recorded", "timed", "wrong"]
    nonisolated private static let pickers = ["list", "results", "noResults"]

    private static let phone = CGSize(width: 393, height: 852)

    @Test(arguments: strips)
    func strip(sample: String) throws {
        let field = try #require(Samples.setsStrips[sample])
        assertAppSnapshot(
            of: Form { ActivityFormSetsStrip(field: field, isOpen: .constant(true)) }, size: CGSize(width: 393, height: 480),
            named: sample)
    }

    @Test(arguments: sheets)
    func sheet(sample: String) throws {
        let sheet = try #require(Samples.setSheets[sample])
        assertAppSnapshot(of: SetSheetView(sheet: sheet) { _ in }, size: Self.phone, named: sample)
    }

    /// At an accessibility size each set's fields stack, each under its own label.
    @Test(arguments: ["recorded", "timed"])
    func sheetLargeText(sample: String) throws {
        let sheet = try #require(Samples.setSheets[sample])
        assertAppSnapshot(
            of: SetSheetView(sheet: sheet) { _ in }.environment(\.dynamicTypeSize, .accessibility2),
            size: CGSize(width: 393, height: 1_600), named: sample)
    }

    @Test(arguments: pickers)
    func exerciseList(sample: String) throws {
        let picker = try #require(Samples.exercisePickers[sample])
        assertAppSnapshot(of: ExercisePickerView(picker: picker) { _ in }, size: Self.phone, named: sample)
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.setsStrips.keys) == Set(Self.strips))
        #expect(Set(Samples.setSheets.keys) == Set(Self.sheets))
        #expect(Set(Samples.exercisePickers.keys) == Set(Self.pickers))
    }
}
