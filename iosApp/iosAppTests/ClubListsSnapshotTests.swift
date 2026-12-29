import SwiftUI
import Testing

@testable import ActivityTracker

/// A club's lists whole (ui/card-pages, dev/ios-snapshot-tests), the parts below a phone's fold too: each view of a club's page and the
/// Clubs tab at a phone's width, light and dark; some at an accessibility text size; and the pages with a side pane at an iPad's width.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ClubListsSnapshotTests {
    private static let whole = CGSize(width: 393, height: 1_700)
    /// Taller pictures than this come out blank.
    private static let tallest = CGSize(width: 393, height: 2_400)
    /// A 13-inch iPad's width, upright.
    private static let iPad = CGSize(width: 1_032, height: 1_000)

    @Test(arguments: ["loaded", "member", "visitorGoal", "limited"])
    func about(sample: String) throws {
        let state = try #require(Samples.club[sample] ?? Samples.clubVariants[sample])
        draw(ClubPage(state: state), named: sample)
    }

    @Test func aboutWithEveryMember() throws {
        let state = try #require(Samples.clubWeek["allMembers"])
        draw(ClubPage(state: state), size: Self.tallest, named: "allMembers")
    }

    @Test(arguments: ["loaded", "notListed", "other"])
    func stats(sample: String) throws {
        let state = try #require(Samples.clubStats[sample] ?? Samples.clubStatsVariants[sample])
        draw(ClubPage(state: state), named: sample)
    }

    @Test(arguments: ["loaded", "withPast", "empty"])
    func events(sample: String) throws {
        let state = try #require(Samples.clubEvents[sample] ?? Samples.clubEventsVariants[sample])
        draw(ClubPage(state: state), named: sample)
    }

    @Test(arguments: ["loaded", "moderated"])
    func discussions(sample: String) throws {
        let state = try #require(Samples.clubDiscussions[sample] ?? Samples.clubDiscussionsVariants[sample])
        draw(ClubPage(state: state), named: sample)
    }

    @Test(arguments: ["loaded", "races"])
    func trails(sample: String) throws {
        let state = try #require(Samples.clubTrails[sample] ?? Samples.clubTrailsVariants[sample])
        draw(ClubPage(state: state), named: sample)
    }

    @Test(arguments: ["loaded", "comingUp", "threeInvites"])
    func home(sample: String) throws {
        let state = try #require(Samples.clubsHome[sample] ?? Samples.clubsHomeVariants[sample])
        draw(ClubsHomeView(state: state), named: sample)
    }

    @Test func largeText() throws {
        let about = try #require(Samples.club["loaded"])
        let stats = try #require(Samples.clubStats["loaded"])
        let events = try #require(Samples.clubEventsVariants["withPast"])
        let discussions = try #require(Samples.clubDiscussions["loaded"])
        let home = try #require(Samples.clubsHomeVariants["comingUp"])
        let event = try #require(Samples.clubEvent["loaded"])
        let large = DynamicTypeSize.accessibility2
        draw(ClubPage(state: about).environment(\.dynamicTypeSize, large), size: Self.tallest, named: "about")
        draw(ClubPage(state: stats).environment(\.dynamicTypeSize, large), size: Self.tallest, named: "stats")
        draw(ClubPage(state: events).environment(\.dynamicTypeSize, large), size: Self.tallest, named: "events")
        draw(
            ClubPage(state: discussions).environment(\.dynamicTypeSize, large), size: Self.tallest,
            named: "discussions")
        draw(ClubsHomeView(state: home).environment(\.dynamicTypeSize, large), size: Self.tallest, named: "home")
        draw(ClubEventPageView(state: event).environment(\.dynamicTypeSize, large), size: Self.tallest, named: "event")
    }

    @Test func onAnIPad() throws {
        let about = try #require(Samples.clubWeek["memberOnAbout"])
        let stats = try #require(Samples.clubStats["loaded"])
        let discussions = try #require(Samples.clubDiscussions["loaded"])
        let home = try #require(Samples.clubsHomeVariants["comingUp"])
        let event = try #require(Samples.clubEvent["loaded"])
        let race = try #require(Samples.racePage["results"])
        draw(NavigationStack { ClubPage(state: about) }, size: Self.iPad, named: "about")
        draw(NavigationStack { ClubPage(state: stats) }, size: Self.iPad, named: "stats")
        draw(NavigationStack { ClubPage(state: discussions) }, size: Self.iPad, named: "discussions")
        draw(NavigationStack { ClubsHomeView(state: home).environment(\.tabRoot, true) }, size: Self.iPad, named: "home")
        draw(NavigationStack { ClubEventPageView(state: event) }, size: Self.iPad, named: "event")
        draw(NavigationStack { ClubEventPageView(state: race) }, size: Self.iPad, named: "race")
    }

    private func draw(_ view: some View, size: CGSize = whole, named: String, testName: String = #function) {
        assertAppSnapshot(of: view.environment(\.clock, Samples.clock), size: size, named: named, testName: testName)
    }
}
