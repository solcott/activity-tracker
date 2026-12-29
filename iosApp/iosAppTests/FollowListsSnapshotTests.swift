import SwiftUI
import Testing

@testable import ActivityTracker

/// The follow lists and the Inbox in each of their sample states, against their references (graph/follow-requests, graph/people-inbox,
/// dev/ios-snapshot-tests). The samples hold no picture URLs, so avatars are their initials.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct FollowListsSnapshotTests {
    nonisolated private static let listSamples = [
        "loading", "failed", "empty", "loaded", "refreshing", "refreshFailed", "loadingMore", "pageFailed", "end",
    ]
    nonisolated private static let listVariants = ["following", "followingEmpty", "removable"]
    nonisolated private static let inboxSamples = ["loading", "failed", "empty", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let inboxVariants = [
        "invitesOnly", "nothingWaiting", "invitesFailed", "needsSignIn", "clubNeedsSignIn", "answering", "clubAnswerFailed",
        "clubReportsFailed", "onlyNew", "folded", "commentsFailed", "olderSession", "texts", "clubs", "people",
        "yourClubs", "yourClubsFolded",
    ]

    @Test(arguments: listSamples + listVariants)
    func followList(sample: String) throws {
        let state = try #require(Samples.followList[sample] ?? Samples.followListVariants[sample])
        assertAppSnapshot(of: NavigationStack { FollowListView(state: state) }.environment(\.clock, Samples.clock), named: sample)
    }

    @Test(arguments: inboxSamples + inboxVariants)
    func inbox(sample: String) throws {
        let state = try #require(Samples.inbox[sample] ?? Samples.inboxVariants[sample])
        // Drawn tall enough to reach the comments under the cards and the Declined fold.
        assertAppSnapshot(
            of: NavigationStack { InboxView(state: state) }, size: CGSize(width: Snapshots.screen.width, height: 2_500), named: sample)
    }

    /// The Declined fold open, its notes and rows on the page.
    @Test func inboxDeclinedOpen() throws {
        let state = try #require(Samples.inbox["loaded"])
        assertAppSnapshot(
            of: NavigationStack { InboxView(state: state, declinedOpen: true) },
            size: CGSize(width: Snapshots.screen.width, height: 2_400), named: "loaded")
    }

    /// The decisions themselves in large text: the person, what they ask and the answers of each.
    @Test func inboxDecisionsInLargeText() throws {
        let state = try #require(Samples.inbox["loaded"])
        assertAppSnapshot(
            of: NavigationStack { InboxView(state: state) }.environment(\.dynamicTypeSize, .accessibility2),
            size: CGSize(width: Snapshots.screen.width, height: 2_400), named: "loaded")
    }

    /// Each row's button under its person.
    @Test func followListInLargeText() throws {
        let state = try #require(Samples.followListVariants["removable"])
        assertAppSnapshot(
            of: NavigationStack { FollowListView(state: state) }.environment(\.clock, Samples.clock)
                .environment(\.dynamicTypeSize, .accessibility2), named: "removable")
    }

    /// A row's sentence wraps here, its dot staying by the first line.
    @Test func inboxCommentsInLargeText() throws {
        let state = try #require(Samples.inboxVariants["onlyNew"])
        assertAppSnapshot(
            of: NavigationStack { InboxView(state: state) }.environment(\.dynamicTypeSize, .accessibility2),
            size: CGSize(width: Snapshots.screen.width, height: 1_400), named: "onlyNew")
    }

    /// What others did, a long sentence wrapped beside its dot (graph/inbox-reactions).
    @Test func inboxPeopleInLargeText() throws {
        let state = try #require(Samples.inboxVariants["people"])
        assertAppSnapshot(
            of: NavigationStack { InboxView(state: state) }.environment(\.clock, Samples.clock)
                .environment(\.dynamicTypeSize, .accessibility2),
            size: CGSize(width: Snapshots.screen.width, height: 2_200), named: "people")
    }

    /// A club's card and its events' rows, their badges under wrapped lines (clubs/club-updates).
    @Test func inboxYourClubsInLargeText() throws {
        let state = try #require(Samples.inboxVariants["yourClubsFolded"])
        assertAppSnapshot(
            of: NavigationStack { InboxView(state: state) }.environment(\.clock, Samples.clock)
                .environment(\.dynamicTypeSize, .accessibility2),
            size: CGSize(width: Snapshots.screen.width, height: 1_600), named: "yourClubsFolded")
    }

    /// Your clubs at an 11-inch iPad's width, upright.
    @Test func inboxYourClubsOnIPad() throws {
        let state = try #require(Samples.inboxVariants["yourClubsFolded"])
        assertAppSnapshot(
            of: NavigationStack { InboxView(state: state) }.environment(\.clock, Samples.clock),
            size: CGSize(width: 834, height: 1_194), named: "yourClubsFolded")
    }

    /// A thread's title is cut before its club and the time, which go under it in large text.
    @Test(arguments: [("narrow", 320, DynamicTypeSize.large), ("largeText", 393, .accessibility2)])
    func inboxClubs(name: String, width: Int, text: DynamicTypeSize) throws {
        let state = try #require(Samples.inboxVariants["clubs"])
        assertAppSnapshot(
            of: NavigationStack { InboxView(state: state) }.environment(\.clock, Samples.clock).environment(\.dynamicTypeSize, text),
            size: CGSize(width: width, height: 1_100), named: name)
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.followList.keys) == Set(Self.listSamples))
        #expect(Set(Samples.followListVariants.keys) == Set(Self.listVariants))
        #expect(Set(Samples.inbox.keys) == Set(Self.inboxSamples))
        #expect(Set(Samples.inboxVariants.keys) == Set(Self.inboxVariants))
    }
}
