import SwiftUI
import Testing

@testable import ActivityTracker

/// Looking after trails (clubs/trail-stewards, dev/ios-snapshot-tests), on the samples' clock: the club page's Our trails for a member who
/// may post in each loading state, for a rider, empty, a race organizer's course, and the header's steward badge on About; the status
/// sheet closing a trail, opening one, picking trails for Post to several, waiting to sign in as the club, scheduled for a race and with a
/// schedule that holds Post back, drawn on its own since a sheet doesn't render in a snapshot
/// of the page; and the stewardship application in each of its states. The samples hold no picture URLs, so avatars are their initials.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ClubStewardSnapshotTests {
    nonisolated private static let trailsSamples = ["loading", "failed", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let trailsVariants = [
        "rider", "stewardAbout", "empty", "sheetClosed", "sheetOpen", "sheetPicking", "sheetNeedsSignIn", "races", "sheetRace",
        "sheetScheduleHeld",
    ]
    nonisolated private static let sheets = [
        "sheetClosed", "sheetOpen", "sheetPicking", "sheetNeedsSignIn", "sheetRace", "sheetScheduleHeld",
    ]
    nonisolated private static let applicationSamples = ["blank", "loaded", "submitting", "needsSignIn", "failed", "landManager"]

    @Test(arguments: trailsSamples + trailsVariants)
    func ourTrails(sample: String) throws {
        let state = try #require(Samples.clubTrails[sample] ?? Samples.clubTrailsVariants[sample])
        assertAppSnapshot(of: NavigationStack { ClubPage(state: state) }.environment(\.clock, Samples.clock), named: sample)
    }

    @Test(arguments: sheets)
    func statusSheet(sample: String) throws {
        let sheet = try #require(Samples.clubTrailsVariants[sample]?.statusSheet)
        assertAppSnapshot(of: TrailStatusSheetView(sheet: sheet).environment(\.clock, Samples.clock), named: sample)
    }

    @Test(arguments: applicationSamples)
    func application(sample: String) throws {
        let state = try #require(Samples.stewardshipApplication[sample])
        assertAppSnapshot(of: NavigationStack { StewardshipApplicationView(state: state) }, named: sample)
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.clubTrails.keys) == Set(Self.trailsSamples))
        #expect(Set(Samples.clubTrailsVariants.keys) == Set(Self.trailsVariants))
        #expect(Set(Samples.stewardshipApplication.keys) == Set(Self.applicationSamples))
    }
}
