import SwiftUI
import Testing

@testable import ActivityTracker

/// A club's Discussions, the New thread sheet and a thread's page in each of their sample states, against their references
/// (clubs/club-discussions, dev/ios-snapshot-tests), on the samples' clock: Discussions in each loading state and beyond (off, Turn on,
/// the count on Feed's control), the sheet written (its share picker grouping recent activities, starred segments and dive sites),
/// sharing a segment, with nothing to share, over its limit and refused, the thread page's shared samples and variants (its
/// author's, an owner's announcement, a reader who isn't a member, an embed the viewer may not see, a pin waiting on signing in as the
/// club, a thread that's gone), and the thread page at an iPad's width with the club's threads beside it. The samples hold no picture
/// URLs, so avatars are their initials and photos their placeholders.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ClubDiscussionSnapshotTests {
    nonisolated private static let discussionSamples = [
        "loading", "failed", "empty", "loaded", "refreshing", "refreshFailed", "loadingMore", "pageFailed", "end",
    ]
    nonisolated private static let discussionVariants = ["off", "turnOn", "moderated", "turnOnSignIn", "unreadOnFeed"]
    nonisolated private static let sheetVariants = [
        "compose", "composeShareSegment", "composeNothingToShare", "composeTooLong", "composeRefused",
    ]
    nonisolated private static let threadSamples = ["loading", "failed", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let threadVariants = [
        "own", "announcement", "reader", "unavailable", "confirmDelete", "pinSignIn", "notFound", "takenDownOwn", "appealSheet", "appealed",
        "reversedOwn", "hiddenOwn", "hidden", "hiddenShown", "takenDown",
    ]
    /// Tall enough for the thread's body and its comments.
    private static let tall = CGSize(width: 393, height: 1_400)
    /// An 11-inch iPad on its side: wide enough for the threads beside the open one.
    private static let iPad = CGSize(width: 1_180, height: 1_000)

    @Test(arguments: discussionSamples + discussionVariants)
    func discussions(sample: String) throws {
        let state = try #require(Samples.clubDiscussions[sample] ?? Samples.clubDiscussionsVariants[sample])
        assertAppSnapshot(of: NavigationStack { ClubPage(state: state) }.environment(\.clock, Samples.clock), named: sample)
    }

    @Test(arguments: sheetVariants)
    func newThread(sample: String) throws {
        let draft = try #require(Samples.clubDiscussionsVariants[sample]?.compose)
        // Tall enough for the open share picker's groups.
        assertAppSnapshot(of: ClubThreadSheet(draft: draft).environment(\.clock, Samples.clock), size: Self.tall, named: sample)
    }

    @Test(arguments: threadSamples + threadVariants)
    func thread(sample: String) throws {
        let state = try #require(Samples.clubThread[sample] ?? Samples.clubThreadVariants[sample])
        assertAppSnapshot(
            of: NavigationStack { ClubThreadPageView(state: state) }.environment(\.clock, Samples.clock), size: Self.tall, named: sample)
    }

    /// The appeal sheet (clubs/club-moderation), drawn on its own, since a sheet doesn't render in a snapshot of the page.
    @Test func appealSheet() throws {
        let state = try #require(Samples.clubThreadVariants["appealSheet"])
        assertAppSnapshot(of: ClubAppealSheet(state: state, sending: false), named: "appealSheet")
    }

    @Test func threadOnAnIPad() throws {
        let state = try #require(Samples.clubThread["loaded"])
        assertAppSnapshot(
            of: NavigationStack { ClubThreadPageView(state: state) }.environment(\.clock, Samples.clock), size: Self.iPad,
            named: "loaded")
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.clubDiscussions.keys) == Set(Self.discussionSamples))
        #expect(Set(Samples.clubDiscussionsVariants.keys) == Set(Self.discussionVariants + Self.sheetVariants))
        #expect(Set(Samples.clubThread.keys) == Set(Self.threadSamples))
        #expect(Set(Samples.clubThreadVariants.keys) == Set(Self.threadVariants))
    }
}
