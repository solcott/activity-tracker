import SwiftUI
import Testing

@testable import ActivityTracker

/// The native goal pages (goals/goals-page, goals/goal-pauses) in each of their sample states, light and dark, against their references
/// (dev/ios-snapshot-tests), on the samples' clock: the Goals page, a goal's page, the goal form and Pause goals at an iPhone's size, and
/// the Goals page and a goal's page again at an iPad's width.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct GoalsSnapshotTests {
    nonisolated private static let content = ["loading", "failed", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let goalsSamples = content + ["empty"]
    nonisolated private static let goalsVariants = [
        "skipped", "others", "othersEmpty", "weekMet", "skipFailed", "allPaused", "twoMarks", "oneClubGoal", "clubNotListed", "clubRemoved",
        "fromYourClubs", "allMet", "nothingYet", "pausedUntil", "longAndLarge",
    ]
    nonisolated private static let detailVariants = [
        "span", "others", "choosingPause", "confirmingEnd", "saveWaiting", "firstWeek", "sayWhenMet", "paused", "mark", "ftpMark",
    ]
    nonisolated private static let newGoalSamples = ["loading", "failed", "loaded", "invalid"]
    nonisolated private static let newGoalVariants = [
        "blank", "event", "change", "saving", "sayWhenMet", "saveFailed", "confirmDiscard", "mark", "distanceMark", "ftpMark",
    ]
    nonisolated private static let pausesVariants = ["until", "pauseFailed"]
    nonisolated private static let clubGoalVariants = ["notJoined", "nonMember", "owner", "confirmingDelete"]
    nonisolated private static let newClubGoalVariants = ["blank", "privateClub", "ended", "confirmDiscard", "recentSpans"]

    /// An 11-inch iPad's width, upright.
    private let pad = CGSize(width: 834, height: 1194)

    @Test(arguments: goalsSamples + goalsVariants)
    func goals(sample: String) throws {
        let state = try #require(Samples.goals[sample] ?? Samples.goalsVariants[sample])
        assertAppSnapshot(of: page { GoalsView(state: state) }, named: sample)
    }

    @Test(arguments: content + detailVariants)
    func goal(sample: String) throws {
        let state = try #require(Samples.goalDetail[sample] ?? Samples.goalDetailVariants[sample])
        assertAppSnapshot(of: page { GoalDetailView(state: state) }, named: sample)
    }

    @Test(arguments: newGoalSamples + newGoalVariants)
    func newGoal(sample: String) throws {
        let state = try #require(Samples.newGoal[sample] ?? Samples.newGoalVariants[sample])
        assertAppSnapshot(of: page { NewGoalView(state: state) }, named: sample)
    }

    @Test(arguments: content + pausesVariants)
    func pauses(sample: String) throws {
        let state = try #require(Samples.goalPauses[sample] ?? Samples.goalPausesVariants[sample])
        assertAppSnapshot(of: page { GoalPausesView(state: state) }, named: sample)
    }

    @Test(arguments: content + clubGoalVariants)
    func clubGoal(sample: String) throws {
        let state = try #require(Samples.clubGoal[sample] ?? Samples.clubGoalVariants[sample])
        assertAppSnapshot(of: page { ClubGoalPage(state: state) }, named: sample)
    }

    @Test(arguments: newGoalSamples + newClubGoalVariants)
    func newClubGoal(sample: String) throws {
        let state = try #require(Samples.newClubGoal[sample] ?? Samples.newClubGoalVariants[sample])
        assertAppSnapshot(of: page { NewClubGoalView(state: state) }, named: sample)
    }

    @Test func goalsOnAnIPad() throws {
        let state = try #require(Samples.goals["loaded"])
        assertAppSnapshot(of: page { GoalsView(state: state) }, size: pad, named: "loaded")
    }

    @Test func goalOnAnIPad() throws {
        let state = try #require(Samples.goalDetail["loaded"])
        assertAppSnapshot(of: page { GoalDetailView(state: state) }, size: pad, named: "loaded")
    }

    /// The panels at an accessibility size: what's left goes under the figure and each panel grows.
    @Test(arguments: ["loaded", "skipped", "allMet"])
    func goalsAtAnAccessibilitySize(sample: String) throws {
        let state = try #require(Samples.goals[sample] ?? Samples.goalsVariants[sample])
        assertAppSnapshot(of: page { GoalsView(state: state) }.environment(\.dynamicTypeSize, .accessibility3), named: sample)
    }

    /// Far enough down to reach a longer goal's panel, whose audience mark goes under its name at these sizes.
    @Test func longerGoalsAtAnAccessibilitySize() throws {
        let state = try #require(Samples.goals["loaded"])
        assertAppSnapshot(
            of: page { GoalsView(state: state) }.environment(\.dynamicTypeSize, .accessibility3),
            size: CGSize(width: Snapshots.screen.width, height: 2600), named: "loaded")
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.goals.keys) == Set(Self.goalsSamples))
        #expect(Set(Samples.goalsVariants.keys) == Set(Self.goalsVariants))
        #expect(Set(Samples.goalDetail.keys) == Set(Self.content))
        #expect(Set(Samples.goalDetailVariants.keys) == Set(Self.detailVariants))
        #expect(Set(Samples.newGoal.keys) == Set(Self.newGoalSamples))
        #expect(Set(Samples.newGoalVariants.keys) == Set(Self.newGoalVariants))
        #expect(Set(Samples.goalPauses.keys) == Set(Self.content))
        #expect(Set(Samples.goalPausesVariants.keys) == Set(Self.pausesVariants))
        #expect(Set(Samples.clubGoal.keys) == Set(Self.content))
        #expect(Set(Samples.clubGoalVariants.keys) == Set(Self.clubGoalVariants))
        #expect(Set(Samples.newClubGoal.keys) == Set(Self.newGoalSamples))
        #expect(Set(Samples.newClubGoalVariants.keys) == Set(Self.newClubGoalVariants))
    }

    private func page(@ViewBuilder _ content: () -> some View) -> some View {
        NavigationStack { content() }.environment(\.clock, Samples.clock)
    }
}
