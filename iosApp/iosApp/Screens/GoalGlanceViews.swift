import SwiftUI

/// Your goals, at the head of the athlete's own Following feed (goals/goals-page), as the shared `FeedGoalTiles` draws Kotlin's
/// `GoalGlance`: a heading with All goals, then a tile per goal in progress in a row that scrolls sideways, this week's first. Each tile is
/// its kind and period, its figure, and its bar or session marks, and reads as its goal, value and target.
struct FeedGoalTiles: View {
    let goals: GoalGlance
    let onAll: () -> Void
    let onGoal: (String) -> Void
    let onMetPlayed: (String) -> Void
    @Environment(\.openEdges) private var edges

    var body: some View {
        OpenGroup(top: 16) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(goals.shown.elements(as: GoalView.self), id: \.uri.value) { goal in
                        GoalTile(goals: goals, goal: goal, onOpen: { onGoal(goal.uri.value) }, onMetPlayed: { onMetPlayed(goal.uri.value) })
                    }
                }
                .padding(.leading, edges?.leading ?? PageRhythm.gutter)
                .padding(.trailing, edges?.trailing ?? PageRhythm.gutter)
            }
            .listRowInsets(EdgeInsets())
        } heading: {
            SectionHeader(Text(.goalYourGoals), trailing: { AppTextButton(.goalAll, action: onAll).textCase(nil) })
        }
    }
}

/// One goal's tile: its name, its figure, and its bar, session marks or a mark's line, all one height, with a check once met. The first
/// time the athlete sees it met in its period (`GoalGlance.celebrates`) the bar fills to its end, or the last session's mark, then the
/// check lands with one success tap; after that, and with Reduce Motion on, it is still.
private struct GoalTile: View {
    let goals: GoalGlance
    let goal: GoalView
    let onOpen: () -> Void
    let onMetPlayed: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    /// The moment under way: nil while there is none, and the tile is still.
    @State private var moment: Moment?
    /// The share the bar last drew before the goal was met; nothing on a feed just opened.
    @State private var before = 0.0
    @State private var visible = false
    @State private var landings = 0

    private enum Moment { case filling, landing }

    var body: some View {
        let met = goals.isMet(goal: goal)
        let waiting = moment == nil && goals.celebrates(goal: goal) && !reduceMotion
        let landed = !waiting && moment != .filling
        Button(action: onOpen) {
            VStack(alignment: .leading, spacing: 6) {
                Text(goals.kicker(goal: goal)).font(.caption.weight(.semibold)).foregroundStyle(.secondary).lineLimit(1)
                HStack(spacing: 4) {
                    Text(goals.progress(goal: goal) ?? TextPackage.AppText.Written(text: "")).font(.headline)
                        .foregroundStyle(Color(.label)).lineLimit(1)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    if met {
                        Image(systemName: "checkmark").font(.subheadline.weight(.semibold)).foregroundStyle(Color(.label))
                            .modifier(Landing(landed: landed))
                    }
                }
                foot(met: met, waiting: waiting, landed: landed)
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
        .onScrollVisibilityChange(threshold: 0.6) { visible = $0 }
        .onChange(of: goals.share(goal: goal), initial: true) { _, share in if !goals.isMet(goal: goal) { before = share } }
        .onChange(of: visible && goals.celebrates(goal: goal), initial: true) { _, plays in if plays { play() } }
        .sensoryFeedback(.success, trigger: landings)
    }

    /// The tile's last line, one line of text high whatever it holds, so every tile is the same height.
    private func foot(met: Bool, waiting: Bool, landed: Bool) -> some View {
        ZStack(alignment: .leading) {
            Text(verbatim: " ").font(.caption)
            let marks = Int(goals.marks(goal: goal))
            if marks > 0 {
                SessionMarks(
                    count: marks, done: waiting ? min(Int(goals.marksDone(goal: goal)), marks - 1) : Int(goals.marksDone(goal: goal)))
            } else if goals.showsBar(goal: goal) {
                // Met, the bar is full and where even pace stands no longer matters.
                GoalBar(share: waiting ? before : goals.share(goal: goal), pace: met ? nil : goals.paceShare(goal: goal))
            } else if let line = goals.line(goal: goal) {
                Text(line).font(.caption).foregroundStyle(.secondary).lineLimit(1)
                    .modifier(Landing(landed: landed || !met))
            }
        }
    }

    private func play() {
        guard moment == nil else { return }
        if !reduceMotion {
            withMotion(.easeOut(duration: 0.7)) {
                moment = .filling
            } completion: {
                landings += 1
                withMotion(.easeOut(duration: 0.25)) {
                    moment = .landing
                } completion: {
                    moment = nil
                }
            }
        }
        onMetPlayed()
    }
}

/// The check, or a mark's Met, landing: it rises the last few points into place as it fades in.
private struct Landing: ViewModifier {
    let landed: Bool

    func body(content: Content) -> some View { content.opacity(landed ? 1 : 0).offset(y: landed ? 0 : 4) }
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
