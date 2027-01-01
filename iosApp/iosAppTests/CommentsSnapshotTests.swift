import SwiftUI
import Testing

@testable import ActivityTracker

/// The Comments screen in each of its states, its field at the foot, against their references (feed/comments, dev/ios-snapshot-tests).
/// `reportable` has a labeler configured, so others' comments show Report in their menus.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct CommentsSnapshotTests {
    nonisolated private static let screens = ["loading", "failed", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let variants = [
        "justDeleted", "empty", "ownHidden", "replying", "moreReplies", "commentsFailed", "sendFailed", "reportable", "mentionList",
        "mentionSearch",
        "mentionRefused", "mentionUnseen", "mentionUnseenTwo", "mentioned", "landing", "notThere",
    ]

    @Test(arguments: screens + variants)
    func comments(sample: String) throws {
        let state = try #require(Samples.comments[sample] ?? Samples.commentsVariants[sample])
        assertAppSnapshot(of: NavigationStack { CommentsView(state: state) }.environment(\.clock, Samples.clock), named: sample)
    }

    /// The room a small phone leaves above its keyboard, where the list scrolls rather than reach over the bar.
    @Test func theListInAShortRoom() throws {
        let state = try #require(Samples.commentsVariants["mentionSearch"])
        assertAppSnapshot(
            of: NavigationStack { CommentsView(state: state) }.environment(\.clock, Samples.clock), size: CGSize(width: 375, height: 400),
            named: "mentionSearch")
    }

    @Test func theListInLargeText() throws {
        let state = try #require(Samples.commentsVariants["mentionSearch"])
        assertAppSnapshot(
            of: NavigationStack { CommentsView(state: state) }.environment(\.clock, Samples.clock)
                .environment(\.dynamicTypeSize, .accessibility2), named: "mentionSearch")
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.comments.keys) == Set(Self.screens))
        #expect(Set(Samples.commentsVariants.keys) == Set(Self.variants))
    }
}
