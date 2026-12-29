import SwiftUI
import Testing

@testable import ActivityTracker

/// The gear and goal pages whole (ui/card-pages, dev/ios-snapshot-tests), below the fold their own suites draw to: the Goals page and a
/// goal's page at a phone's width, every page of the two at an accessibility text size, and a collection, Ignored devices and Goals at an
/// iPad's width, light and dark. The gear list and an item's page are drawn whole by `SettingsListsSnapshotTests` and
/// `GearItemSnapshotTests`.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct GearAndGoalListsSnapshotTests {
    private static let whole = CGSize(width: 393, height: 1_700)
    /// Taller pictures than this come out blank.
    private static let tallest = CGSize(width: 393, height: 2_400)
    /// A 13-inch iPad's width, upright.
    private static let iPad = CGSize(width: 1_032, height: 1_200)

    private func page(@ViewBuilder _ content: () -> some View) -> some View {
        NavigationStack { content() }.environment(\.clock, Samples.clock)
    }

    @Test(arguments: ["loaded", "skipped", "clubNotListed", "allPaused"])
    func goals(sample: String) throws {
        let state = try #require(Samples.goals[sample] ?? Samples.goalsVariants[sample])
        assertAppSnapshot(of: page { GoalsView(state: state) }, size: Self.whole, named: sample)
    }

    @Test(arguments: ["loaded", "span", "mark", "choosingPause"])
    func goal(sample: String) throws {
        let state = try #require(Samples.goalDetail[sample] ?? Samples.goalDetailVariants[sample])
        assertAppSnapshot(of: page { GoalDetailView(state: state) }, size: Self.whole, named: sample)
    }

    @Test func largeText() throws {
        let goals = try #require(Samples.goals["loaded"])
        let goal = try #require(Samples.goalDetail["loaded"])
        let gear = try #require(Samples.gearList["loaded"])
        let item = try #require(Samples.gearVariants["components"])
        let collection = try #require(Samples.gearCollection["loaded"])
        let ignored = try #require(Samples.ignoredSensors["loaded"])
        large(page { GoalsView(state: goals) }, named: "goals")
        large(page { GoalDetailView(state: goal) }, named: "goal")
        large(page { GearListView(state: gear) }, named: "gear")
        large(page { GearItemView(state: item) }, named: "item")
        large(page { GearCollectionView(state: collection) }, named: "collection")
        large(page { IgnoredSensorsView(state: ignored) }, named: "ignored")
    }

    private func large(_ view: some View, named name: String) {
        assertAppSnapshot(of: view.environment(\.dynamicTypeSize, .accessibility2), size: Self.tallest, named: name)
    }

    @Test func onAnIPad() throws {
        let goals = try #require(Samples.goals["loaded"])
        let collection = try #require(Samples.gearCollection["loaded"])
        let ignored = try #require(Samples.ignoredSensors["loaded"])
        assertAppSnapshot(of: page { GoalsView(state: goals) }, size: Self.iPad, named: "goals")
        assertAppSnapshot(of: page { GearCollectionView(state: collection) }, size: Self.iPad, named: "collection")
        assertAppSnapshot(of: page { IgnoredSensorsView(state: ignored) }, size: Self.iPad, named: "ignored")
    }
}
