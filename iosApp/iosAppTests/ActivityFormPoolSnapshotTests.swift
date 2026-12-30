import SwiftUI
import Testing

@testable import ActivityTracker

/// The activity forms' Pool strip and the distance its lengths give, against their references (record/manual-entry,
/// dev/ios-snapshot-tests).
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ActivityFormPoolSnapshotTests {
    nonisolated private static let strips = [
        "none", "yards", "meters", "alone", "other", "suggested", "noPool", "imperial", "wrong",
    ]

    @Test(arguments: strips)
    func strip(sample: String) throws {
        let field = try #require(Samples.poolStrips[sample])
        assertAppSnapshot(
            of: Form { ActivityFormPoolStrip(field: field, isOpen: .constant(true)) }, size: CGSize(width: 393, height: 620), named: sample)
    }

    @Test(arguments: ["yards", "wrong"])
    func stripLargeText(sample: String) throws {
        let field = try #require(Samples.poolStrips[sample])
        assertAppSnapshot(
            of: Form { ActivityFormPoolStrip(field: field, isOpen: .constant(true)) }.environment(\.dynamicTypeSize, .accessibility2),
            size: CGSize(width: 393, height: 1_200), named: sample)
    }

    @Test func figuresFromLengths() throws {
        let fields = try #require(Samples.entries["swim"])
        assertAppSnapshot(of: Form { EntryFormSection(fields: fields) }, size: CGSize(width: 393, height: 620), named: "swim")
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.poolStrips.keys) == Set(Self.strips))
    }
}
