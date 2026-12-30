import SwiftUI
import Testing

@testable import ActivityTracker

/// Races in each of their sample states, against their references (clubs/race-events, segments/race-boards, dev/ios-snapshot-tests), on
/// the samples' clock: the race page upcoming, live, with its results, cancelled, a non-member's and with the results switch refused; the
/// race board in each loading state and beyond (not shown yet with Show me, filtered, the sign-in note); and Edit event's Race card on,
/// off, searching for a segment and with no course, and its Course closures row in each grant state with the sheet where it's open
/// (segments/trail-updates). Each page's band is read at the sample's own time. The samples hold no picture URLs
/// and no session, so avatars are initials and maps their stand-ins.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct RaceSnapshotTests {
    nonisolated private static let pageSamples = ["upcoming", "live", "results", "cancelled", "nonMember", "refused"]
    nonisolated private static let boardSamples = [
        "loading", "failed", "empty", "loaded", "refreshing", "refreshFailed", "loadingMore", "pageFailed", "end",
    ]
    nonisolated private static let boardVariants = ["notShown", "moved", "filtered", "signIn"]
    nonisolated private static let editSamples = ["race", "raceOff", "raceSearching", "raceNoCourse"]
    nonisolated private static let grantSamples = [
        "grantNotAsked", "grantWaiting", "grantApproved", "grantDeclined", "grantRevoked", "grantChanged", "grantNotVerified",
        "grantAsking", "grantChallenge",
    ]
    /// The grant samples whose Course closures sheet is open.
    nonisolated private static let grantSheets = ["grantWaiting", "grantNotVerified", "grantAsking", "grantChallenge"]
    /// Tall enough for the race page.
    private static let tall = CGSize(width: 393, height: 1_600)
    /// Tall enough for the whole form down to its Race card, the last of its sections.
    private static let form = CGSize(width: 393, height: 2_600)

    @Test(arguments: pageSamples)
    func page(sample: String) throws {
        let state = try #require(Samples.racePage[sample])
        assertAppSnapshot(
            of: NavigationStack { ClubEventPageView(state: state) }.environment(\.clock, Samples.clock), size: Self.tall, named: sample)
    }

    @Test(arguments: boardSamples + boardVariants)
    func board(sample: String) throws {
        let state = try #require(Samples.raceBoard[sample] ?? Samples.raceBoardVariants[sample])
        assertAppSnapshot(of: NavigationStack { RaceBoardView(state: state) }, named: sample)
    }

    @Test(arguments: editSamples)
    func edit(sample: String) throws {
        let state = try #require(Samples.raceEdit[sample])
        assertAppSnapshot(
            of: NavigationStack { ClubEventEditView(state: state) }.environment(\.clock, Samples.clock), size: Self.form,
            named: sample)
    }

    /// The Race card's Course closures row in each grant state (segments/trail-updates).
    @Test(arguments: grantSamples)
    func grant(sample: String) throws {
        let state = try #require(Samples.courseGrant[sample])
        assertAppSnapshot(
            of: NavigationStack { ClubEventEditView(state: state) }.environment(\.clock, Samples.clock), size: Self.form,
            named: sample)
    }

    /// The Course closures sheet, drawn on its own since a sheet doesn't render in a snapshot of the page.
    @Test(arguments: grantSheets)
    func grantSheet(sample: String) throws {
        let state = try #require(Samples.courseGrant[sample])
        assertAppSnapshot(
            of: CourseGrantSheetView(state: state).environment(\.clock, Samples.clock), size: CGSize(width: 393, height: 1_100),
            named: "\(sample)Sheet")
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.racePage.keys) == Set(Self.pageSamples))
        #expect(Set(Samples.raceBoard.keys) == Set(Self.boardSamples))
        #expect(Set(Samples.raceBoardVariants.keys) == Set(Self.boardVariants))
        #expect(Set(Samples.raceEdit.keys) == Set(Self.editSamples))
        #expect(Set(Samples.courseGrant.keys) == Set(Self.grantSamples))
        #expect(Set(Samples.courseGrant.filter { $0.value.grantSheetOpen }.keys) == Set(Self.grantSheets))
    }
}
