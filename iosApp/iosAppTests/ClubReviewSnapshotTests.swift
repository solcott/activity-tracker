import SwiftUI
import Testing

@testable import ActivityTracker

/// A club's review in each of its sample states, against their references (clubs/club-moderation, dev/ios-snapshot-tests), on the
/// samples' clock: the queue's loading states, a thread, a comment, an event and a member under review, the history closed and open,
/// each confirmation, the last report, All reviewed, the report's details failing, an answer failing or on its way, no session as the
/// club, a queue of one, an author's appeal and reports answered in this pass; then the Take down and notes sheets on their own, since a
/// sheet doesn't render in a snapshot of the page. The samples hold no picture URLs, so avatars are their initials.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ClubReviewSnapshotTests {
    nonisolated private static let samples = ["loading", "failed", "empty", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let variants = [
        "comment", "event", "member", "history", "historyOpen", "notes", "confirmTakeDown", "confirmRemove", "confirmBan", "last", "done",
        "detailFailed", "answerFailed", "answering", "signIn", "single", "appealed", "confirmReverse", "answeredPane",
    ]

    @Test(arguments: samples + variants)
    func review(sample: String) throws {
        let state = try #require(Samples.clubReview[sample] ?? Samples.clubReviewVariants[sample])
        assertAppSnapshot(of: NavigationStack { ClubReviewView(state: state) }.environment(\.clock, Samples.clock), named: sample)
    }

    @Test func takeDownSheet() throws {
        let state = try #require(Samples.clubReviewVariants["confirmTakeDown"])
        assertAppSnapshot(of: ClubTakeDownSheet(state: state), named: "confirmTakeDown")
    }

    @Test func notesSheet() throws {
        let state = try #require(Samples.clubReviewVariants["notes"])
        assertAppSnapshot(of: ClubReviewNotesSheet(state: state).environment(\.clock, Samples.clock), named: "notes")
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.clubReview.keys) == Set(Self.samples))
        #expect(Set(Samples.clubReviewVariants.keys) == Set(Self.variants))
    }
}
