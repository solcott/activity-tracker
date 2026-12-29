import SwiftUI

/// Your goals, at the head of the athlete's own Following feed (goals/goals-page), as the shared `FeedGoalTiles` draws Kotlin's
/// `GoalGlance`: a heading with All goals, then a tile per goal in progress in a row that scrolls sideways, this week's first. Each tile is
/// its kind and period, its figure, and its bar or session marks, and reads as its goal, value and target.
struct FeedGoalTiles: View {
    let goals: GoalGlance
    let onAll: () -> Void
    let onGoal: (String) -> Void
    @Environment(\.openEdges) private var edges

    var body: some View {
        OpenGroup(top: 16) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(goals.shown.elements(as: GoalView.self), id: \.uri.value) { goal in tile(goal) }
                }
                .padding(.leading, edges?.leading ?? PageRhythm.gutter)
                .padding(.trailing, edges?.trailing ?? PageRhythm.gutter)
            }
            .listRowInsets(EdgeInsets())
        } heading: {
            SectionHeader(Text(.goalYourGoals), trailing: { AppTextButton(.goalAll, action: onAll).textCase(nil) })
        }
    }

    private func tile(_ goal: GoalView) -> some View {
        Button {
            onGoal(goal.uri.value)
        } label: {
            VStack(alignment: .leading, spacing: 6) {
                Text(goals.kicker(goal: goal)).font(.caption.weight(.semibold)).foregroundStyle(.secondary).lineLimit(1)
                Text(goals.progress(goal: goal) ?? TextPackage.AppText.Written(text: "")).font(.headline).foregroundStyle(Color(.label))
                    .lineLimit(1)
                let marks = Int(goals.marks(goal: goal))
                if marks > 0 {
                    SessionMarks(count: marks, done: Int(goals.marksDone(goal: goal))).padding(.vertical, 2)
                } else if goals.showsBar(goal: goal) {
                    GoalBar(share: goals.share(goal: goal), pace: goals.paceShare(goal: goal))
                }
            }
            .padding(12)
            // Two and a half tiles across the row, so the next one's edge says it scrolls.
            .containerRelativeFrame(.horizontal, count: 5, span: 2, spacing: 8, alignment: .leading)
            .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(goals.spoken(goal: goal)))
        .accessibilityAddTraits(.isButton)
    }
}

/// The profile's Goals card (goals/goals-page, "What's left now"), as the shared `ProfileGoalsCard` draws Kotlin's `GoalGlance`: on the
/// athlete's own profile this week's line, then up to three goals in progress, each its name, figure and bar, and All goals opening the
/// Goals page.
struct ProfileGoalsCard: View {
    let goals: GoalGlance
    let onAll: () -> Void
    let onGoal: (String) -> Void

    var body: some View {
        OpenGroup {
            if let line = goals.weekLine {
                Text(line).font(.subheadline.weight(.semibold)).listRowSeparator(.hidden, edges: .bottom)
            }
            ForEach(goals.rows, id: \.uri.value) { goal in
                Button {
                    onGoal(goal.uri.value)
                } label: {
                    VStack(alignment: .leading, spacing: 6) {
                        HStack(spacing: 8) {
                            Text(goals.name(goal: goal)).foregroundStyle(Color(.label)).lineLimit(1)
                                .frame(maxWidth: .infinity, alignment: .leading)
                            if let progress = goals.progress(goal: goal) {
                                Text(progress).font(.subheadline).foregroundStyle(.secondary)
                            }
                        }
                        if goals.showsBar(goal: goal) {
                            GoalBar(share: goals.share(goal: goal), pace: goals.paceShare(goal: goal))
                        }
                    }
                    .foregroundStyle(Color(.label))
                    .padding(.vertical, 4)
                }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text(goals.spoken(goal: goal)))
                .accessibilityAddTraits(.isButton)
            }
        } heading: {
            SectionHeader(Text(.goalsTitle), trailing: { AppTextButton(.goalAll, action: onAll).textCase(nil) })
        }
    }
}
