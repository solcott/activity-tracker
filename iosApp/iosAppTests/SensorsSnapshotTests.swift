import SwiftUI
import Testing

@testable import ActivityTracker

/// Sensors (record/sensors) in each of its sample states, as Settings' page and as Record's sheet, against their references
/// (dev/ios-snapshot-tests).
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct SensorsSnapshotTests {
    nonisolated private static let samples = ["loaded", "none", "looking", "nothingFound", "lost", "bluetoothOff", "notAllowed"]

    @Test(arguments: samples)
    func sensors(sample: String) throws {
        let state = try #require(Samples.sensors[sample])
        // The sheet holds its own stack; the page goes in Settings' stack.
        if state.sheet {
            assertAppSnapshot(of: SensorsView(state: state), named: sample)
        } else {
            assertAppSnapshot(of: NavigationStack { SensorsView(state: state) }, named: sample)
        }
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.sensors.keys) == Set(Self.samples))
    }
}
