import SwiftUI
import Testing

@testable import ActivityTracker

/// The native feed in each of its sample states, against their references (feed/feed-filter, feed/import-cards, data/outbox,
/// dev/ios-snapshot-tests), on the samples' clock, as the Feed tab's first page, which opens in the sky
/// (ui/phone-sky). No host runs in a snapshot, so the filter
/// bar is drawn from its own sample (at the default, or narrowed for a narrowed feed). The samples hold no picture URLs that load, so
/// avatars are their initials.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct FeedSnapshotTests {
    nonisolated private static let samples = [
        "loading", "failed", "empty", "loaded", "refreshing", "refreshFailed", "unsent", "paused", "imported", "posts", "reposted",
        "quotes", "askingGroups", "days", "weekFolded",
    ]
    nonisolated private static let variants = [
        "mine", "emptyFiltered", "emptyManualOnly", "askingSegments", "actionFailed", "pausedTomorrow", "goals", "goalMarks",
        "goalTilesMet", "goalsMet",
        "goalClub", "sideNoEvents", "sideNoClubs", "sideFailed", "emptyBluesky",
    ]
    /// The side pane's samples, drawn where it shows.
    nonisolated private static let wideSamples = ["loaded", "sideNoEvents", "sideNoClubs", "sideFailed"]
    /// A 13-inch iPad's width, upright: wide enough for the side pane beside the timeline.
    private let wide = CGSize(width: 1_032, height: 800)

    @Test(arguments: samples + variants.filter { !wideSamples.contains($0) })
    func feed(sample: String) throws {
        let state = try #require(Samples.feed[sample] ?? Samples.feedVariants[sample])
        assertAppSnapshot(
            of: NavigationStack {
                FeedPage(state: state, filterSample: Samples.feedFilterBar(for: state))
            }
            .environment(\.tabRoot, true)
            .environment(\.clock, Samples.clock),
            named: sample)
    }

    /// On an iPad the side pane stands beside the timeline (feed/feed-cards): Coming up with the next events, with none, gone with no
    /// clubs, or its failure with Retry, over Find athletes.
    @Test(arguments: wideSamples)
    func wide(sample: String) throws {
        let state = try #require(Samples.feed[sample] ?? Samples.feedVariants[sample])
        assertAppSnapshot(
            of: NavigationStack {
                FeedPage(state: state, filterSample: Samples.feedFilterBar(for: state))
            }
            .environment(\.tabRoot, true)
            .environment(\.clock, Samples.clock),
            size: wide, named: "wide-\(sample)", pad: true)
    }

    /// On an iPad the band between items is as wide as the timeline's column.
    @Test func wideItems() throws {
        let state = try #require(Samples.feed["posts"] ?? Samples.feedVariants["posts"])
        assertAppSnapshot(
            of: NavigationStack {
                FeedPage(state: state, filterSample: Samples.feedFilterBar(for: state))
            }
            .environment(\.tabRoot, true)
            .environment(\.clock, Samples.clock),
            size: CGSize(width: 1_032, height: 1_200), named: "wide-posts", pad: true)
    }

    /// From iOS 26.1 the tab bar's accessory holds Add, and the feed's bar leaves it out.
    @Test func withThePillTheBarHasNoAdd() throws {
        let state = try #require(Samples.feed["loaded"])
        assertAppSnapshot(
            of: NavigationStack {
                FeedPage(state: state, filterSample: Samples.feedFilterBar(for: state))
            }
            .environment(\.tabRoot, true)
            .environment(\.clock, Samples.clock)
            .environment(\.feedPillShows, true),
            named: "loaded-pill")
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.feed.keys) == Set(Self.samples))
        #expect(Set(Samples.feedVariants.keys) == Set(Self.variants))
    }
}
