import SwiftUI

/// A week from Monday to Sunday as seven equal columns (DESIGN.md "Week strip"), as the shared `WeekStrip` draws Kotlin's `WeekDay`s: each
/// day's initial over a 28-point mark, today's initial in bold ink and past days' muted; a marked day ringed in ink (muted once past) round
/// a dot, an unmarked one a small grey dot, lighter once past. The strip reads as one sentence (`spoken`, Kotlin's), and each marked day is a button of its
/// own named by what it holds ("Saturday: Saturday ride"), sending `onDay`.
struct WeekStrip: View {
    let days: [WeekDay]
    let spoken: String
    let onDay: (WeekDay) -> Void

    var body: some View {
        HStack(spacing: 0) {
            ForEach(days.indices, id: \.self) { index in
                day(days[index]).frame(maxWidth: .infinity)
            }
        }
        .accessibilityElement(children: .contain)
        .accessibilityLabel(Text(verbatim: spoken))
    }

    @ViewBuilder
    private func day(_ day: WeekDay) -> some View {
        let column = VStack(spacing: 6) {
            Text(day.label)
                .font(.caption.weight(day.today ? .bold : .medium))
                .foregroundStyle(day.today ? Color.primary : Color.secondary)
            ZStack {
                if day.marked {
                    Circle().strokeBorder(day.past ? Color.secondary : Color.primary, lineWidth: Self.ring)
                }
                Circle()
                    .fill(dotColor(day))
                    .frame(width: Self.dot, height: Self.dot)
            }
            .frame(width: Self.mark, height: Self.mark)
        }
        if day.marked, let spoken = day.spoken {
            Button {
                onDay(day)
            } label: {
                column.contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(Text(spoken))
        } else {
            column.accessibilityHidden(true)
        }
    }

    private func dotColor(_ day: WeekDay) -> Color {
        if day.marked { return day.past ? .secondary : .primary }
        if day.today { return .primary }
        return day.past ? Color(.quaternaryLabel) : Color(.tertiaryLabel)
    }

    private static let mark: CGFloat = 28
    private static let ring: CGFloat = 2
    private static let dot: CGFloat = 6
}
