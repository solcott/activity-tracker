import SwiftUI

/// A month grid over a dated list (DESIGN.md "Month grid"; the shared `MonthGridCard`), drawn from Kotlin's cells (`MonthGrid`,
/// `GridCell`): the month's title between previous and next (each nil at its end), the weekday initials, each day with a dot for an
/// ordinary item and a diamond for one that needs a decision, never by colour alone, a tapped range's ends filled with the accent and the
/// days between tinted. A day with items is a button (`tapped`); the legend names the marks, the diamond's only when `showsDiamond`.
struct MonthGridView: View {
    let title: any AppText
    let cells: [GridCell]
    let tapped: (KotlinLocalDate) -> Void
    var previous: (() -> Void)?
    var next: (() -> Void)?
    var showsDiamond = true

    var body: some View {
        let grid = MonthGrid.shared
        VStack(alignment: .leading, spacing: 6) {
            HStack {
                Text(title).font(.headline).accessibilityAddTraits(.isHeader)
                Spacer()
                Button {
                    previous?()
                } label: {
                    Image(.chevronBack)
                }
                .disabled(previous == nil)
                .accessibilityLabel(Text(grid.previousMonth))
                Button {
                    next?()
                } label: {
                    Image(.chevron)
                }
                .disabled(next == nil)
                .accessibilityLabel(Text(grid.nextMonth))
            }
            .buttonStyle(.borderless)
            let weekdays = grid.weekdays.elements(as: (any AppText).self)
            // Plain rows, not a lazy grid: a list row sizes itself from them, which a lazy grid inside one can't settle.
            HStack(spacing: 2) {
                ForEach(weekdays.indices, id: \.self) { index in
                    Text(weekdays[index]).font(.caption2).foregroundStyle(.secondary).frame(maxWidth: .infinity)
                }
            }
            VStack(spacing: 2) {
                ForEach(0..<(cells.count / 7), id: \.self) { week in
                    HStack(spacing: 2) {
                        ForEach(0..<7, id: \.self) { day in
                            DayCell(cell: cells[week * 7 + day], tapped: tapped)
                        }
                    }
                }
            }
            HStack(spacing: 16) {
                legend(diamond: false, Text(grid.dotLegend))
                if showsDiamond { legend(diamond: true, Text(grid.diamondLegend)) }
            }
            .padding(.top, 2)
        }
        .frame(maxWidth: 420)
    }

    private func legend(diamond: Bool, _ label: Text) -> some View {
        HStack(spacing: 6) {
            DayMark(diamond: diamond).foregroundStyle(diamond ? Color.primary : Color("AccentColor"))
            label.font(.caption2).foregroundStyle(.secondary)
        }
    }
}

private struct DayCell: View {
    let cell: GridCell
    let tapped: (KotlinLocalDate) -> Void

    var body: some View {
        if let date = cell.date {
            let marks = cell.marks
            let end = cell.rangeEnd
            let content = VStack(spacing: 2) {
                Text(verbatim: cell.label)
                    .font(.footnote.weight(marks == nil ? .regular : .semibold))
                    .foregroundStyle(end ? Color("OnAccentColor") : .primary)
                HStack(spacing: 2) {
                    if marks?.dot == true { DayMark(diamond: false).foregroundStyle(end ? Color("OnAccentColor") : Color("AccentColor")) }
                    if marks?.diamond == true { DayMark(diamond: true).foregroundStyle(end ? Color("OnAccentColor") : .primary) }
                }
                .frame(height: 6)
            }
            .frame(maxWidth: .infinity, minHeight: 36)
            .background {
                if end {
                    Capsule().fill(Color("AccentColor"))
                } else if cell.inRange {
                    Capsule().fill(Color(.secondarySystemFill))
                }
            }
            if marks != nil {
                Button {
                    tapped(date)
                } label: {
                    content
                }
                .buttonStyle(.plain)
                .accessibilityLabel(MonthGrid.shared.spoken(cell: cell).map { Text($0) } ?? Text(verbatim: cell.label))
            } else {
                content.accessibilityHidden(true)
            }
        } else {
            Color.clear.frame(minHeight: 36).accessibilityHidden(true)
        }
    }
}

/// A day's mark: a dot, or a diamond for an item that needs a decision.
private struct DayMark: View {
    let diamond: Bool

    var body: some View {
        Group {
            if diamond {
                Rectangle().frame(width: 5, height: 5).rotationEffect(.degrees(45))
            } else {
                Circle().frame(width: 6, height: 6)
            }
        }
        .frame(width: 7, height: 7)
    }
}

/// The chip naming a month grid's range with its clear, how many of the list show, and Show all.
struct RangeChipRow: View {
    let range: GridRange
    let shown: (any AppText)?
    let clear: () -> Void

    var body: some View {
        HStack(spacing: 8) {
            AppChip(filled: true, action: clear) {
                HStack(spacing: 4) {
                    Text(MonthGrid.shared.rangeLabel(range: range))
                    Image(systemName: "xmark").font(.caption.weight(.semibold))
                }
            }
            .accessibilityHint(Text(MonthGrid.shared.clearRange))
            if let shown { Text(shown).font(.footnote).foregroundStyle(.secondary) }
            Spacer()
            AppTextButton(MonthGrid.shared.showAll, action: clear)
        }
    }
}
