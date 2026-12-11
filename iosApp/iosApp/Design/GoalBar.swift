import SwiftUI

/// A goal's progress bar (DESIGN.md "Goal bar"), as the shared `GoalBar` draws it: the share done in the accent on a grey track, faint
/// while `dimmed` (skipped or paused), and an ink tick where even pace stands today (`pace`, none outside the period). Decorative: its row
/// reads the figure.
struct GoalBar: View {
    let share: Double
    let pace: Double?
    var dimmed = false

    var body: some View {
        GeometryReader { geometry in
            let width = geometry.size.width
            ZStack(alignment: .leading) {
                Capsule().fill(Color(.systemGray5)).frame(height: 8)
                Capsule()
                    .fill(dimmed ? Color(.secondaryLabel).opacity(0.4) : Color.accentColor)
                    .frame(width: width * min(max(share, 0), 1), height: 8)
                if let pace {
                    Rectangle()
                        .fill(Color(.label))
                        .frame(width: 2, height: 14)
                        .offset(x: min(max(width * min(max(pace, 0), 1) - 1, 0), width - 2))
                }
            }
            .frame(maxHeight: .infinity)
        }
        .frame(height: 14)
        .accessibilityHidden(true)
    }
}

/// A sessions goal's progress as a dot per session (the feed's tile): filled for each one done, ringed for each to go. Decorative.
struct SessionMarks: View {
    let count: Int
    let done: Int

    var body: some View {
        HStack(spacing: 6) {
            ForEach(0..<count, id: \.self) { index in
                if index < done {
                    Circle().fill(Color.accentColor).frame(width: 10, height: 10)
                } else {
                    Circle().strokeBorder(Color(.secondaryLabel), lineWidth: 1.5).frame(width: 10, height: 10)
                }
            }
        }
        .accessibilityHidden(true)
    }
}
