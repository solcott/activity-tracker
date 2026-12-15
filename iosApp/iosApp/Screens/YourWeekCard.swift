import SwiftUI

/// The Your week card at the head of the athlete's feed (ui/app-shell, DESIGN.md "App shells"), as the shared `YourWeekCard` draws it:
/// on dusk, "Your week" and the dates, this week's time, distance and activities, then seven day bars with today's white. Narrow, the
/// figures sit over the bars; from 560 points wide, beside them. With no activities yet it folds to one row with Add (`ShellAddMenu`),
/// and the week's first activity opens it. VoiceOver reads it as one sentence. Every word and number is Kotlin's (`YourWeekTexts`).
struct YourWeekCard: View {
    let week: WeekSummary
    var canRecord = false
    let add: (ShellAddKind) -> Void
    @Environment(\.stats) private var stats
    @Environment(\.colorScheme) private var scheme
    @State private var width: CGFloat = 0

    static let wideFrom: CGFloat = 560

    var body: some View {
        Group {
            if YourWeekTexts.shared.folded(week: week) {
                folded
            } else if width >= Self.wideFrom {
                full(wide: true)
            } else {
                full(wide: false)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(ShellColors.dusk, in: shape)
        .overlay { shape.strokeBorder(ShellColors.hairline, lineWidth: 1) }
        .onGeometryChange(for: CGFloat.self) {
            $0.size.width
        } action: {
            width = $0
        }
        .animation(.snappy, value: YourWeekTexts.shared.folded(week: week))
    }

    private var shape: RoundedRectangle { RoundedRectangle(cornerRadius: 20, style: .continuous) }
    private var spoken: Text { Text(YourWeekTexts.shared.spoken(week: week, units: stats.units)) }
    private var muted: Color { ShellColors.onDuskMuted(scheme) }

    // MARK: Folded

    private var folded: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                kicker
                Text(YourWeekTexts.shared.nothingYet()).font(.footnote).foregroundStyle(muted)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(spoken)
            ShellAddMenu(canRecord: canRecord, choose: add) {
                HStack(spacing: 6) {
                    Image(AppIcon.add).font(.subheadline.weight(.semibold))
                    Text(ShellAddChoices.shared.label()).font(.subheadline.weight(.semibold))
                }
                .foregroundStyle(ShellColors.onDusk)
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .background(ShellColors.selected, in: Capsule())
                .frame(minHeight: 44)
                .contentShape(Capsule())
            }
        }
        .padding(.leading, 16)
        .padding(.trailing, 10)
        .padding(.vertical, 6)
        .frame(minHeight: 56)
    }

    // MARK: Full

    @ViewBuilder private func full(wide: Bool) -> some View {
        let bars = YourWeekTexts.shared.bars(week: week)
        Group {
            if wide {
                // The heading spans the card, so the dates end it as they do narrow; the figures and the bars share the row under it,
                // their labels and initials along one line.
                VStack(alignment: .leading, spacing: 14) {
                    heading
                    HStack(alignment: .bottom, spacing: 28) {
                        figures.frame(maxWidth: .infinity)
                        DayBars(bars: bars, muted: muted).frame(maxWidth: 360)
                    }
                }
                .padding(20)
            } else {
                VStack(alignment: .leading, spacing: 12) {
                    heading
                    figures
                    DayBars(bars: bars, muted: muted).padding(.top, 2)
                }
                .padding(16)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(spoken)
    }

    private var kicker: some View {
        Text(YourWeekTexts.shared.kicker()).font(.subheadline.weight(.semibold)).foregroundStyle(ShellColors.onDusk)
    }

    private var heading: some View {
        HStack {
            kicker
            Spacer()
            Text(YourWeekTexts.shared.dates(week: week)).font(.caption.weight(.medium)).foregroundStyle(muted)
        }
    }

    private var figures: some View {
        HStack(alignment: .top, spacing: 16) {
            ForEach(Array(YourWeekTexts.shared.figures(week: week, units: stats.units).enumerated()), id: \.offset) { _, figure in
                VStack(alignment: .leading, spacing: 0) {
                    Text(figure.value).font(.title2.weight(.semibold)).foregroundStyle(ShellColors.onDusk)
                    Text(figure.label).font(.caption2).foregroundStyle(muted)
                }
                .lineLimit(1)
                .minimumScaleFactor(0.8)
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
    }
}

/// The week's seven bars, Monday first, each over its initial: past days violet, today white with its initial bold, later days faint,
/// and a day with nothing a low bar.
private struct DayBars: View {
    let bars: [WeekBar]
    let muted: Color
    private let full: CGFloat = 48
    private let empty: CGFloat = 4

    var body: some View {
        HStack(alignment: .bottom, spacing: 6) {
            ForEach(Array(bars.enumerated()), id: \.offset) { _, bar in
                let today = bar.day == .Today
                VStack(spacing: 6) {
                    RoundedRectangle(cornerRadius: 4, style: .continuous)
                        .fill(ShellColors.bar(bar))
                        .frame(height: bar.height(full: full, empty: empty))
                        .frame(height: full, alignment: .bottom)
                    Text(bar.initial)
                        .font(.caption2.weight(today ? .bold : .regular))
                        .foregroundStyle(today ? ShellColors.onDusk : muted)
                }
                .frame(maxWidth: .infinity)
            }
        }
    }
}

extension WeekBar {
    /// The bar's height in a row `full` points tall: its share of the week's longest day, never lower than `empty`, which a day with
    /// nothing is.
    func height(full: CGFloat, empty: CGFloat) -> CGFloat {
        active ? max(full * CGFloat(fraction), empty) : empty
    }
}
