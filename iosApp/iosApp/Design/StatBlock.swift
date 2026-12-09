import SwiftUI

/// A stat (the Numbers Lead Rule): its value set larger and semibold over its label, a muted footnote, so the number scans first. In the
/// system's label colours rather than a tint, so one inside a button (a profile count that opens a list) still reads as a figure. Read
/// as one element, the value then the label.
struct StatBlock: View {
    private let value: Text
    private let label: Text
    private let alignment: HorizontalAlignment
    private let font: Font

    /// `font` sizes the value: `.title3` for a profile's counts, `.headline` for a card's or a tile's smaller figures.
    init(value: Text, label: Text, alignment: HorizontalAlignment = .center, font: Font = .title3) {
        self.value = value
        self.label = label
        self.alignment = alignment
        self.font = font
    }

    var body: some View {
        VStack(alignment: alignment, spacing: 2) {
            value.font(font.weight(.semibold)).monospacedDigit().foregroundStyle(Color(uiColor: .label))
            label.font(.footnote).foregroundStyle(Color(uiColor: .secondaryLabel))
        }
        .accessibilityElement(children: .combine)
    }
}

/// A table's row (DESIGN.md "Stat Block"): its label at the leading edge, wrapping, and its value whole at the trailing edge, in ink at
/// body size and medium weight with even digits (`muted`: regular weight in the secondary colour, a value that is only inherited).
/// `marks` sit just before the value (an effort's rank and PR). Read as one element. A figure's, a gear item's or a zone's line, a
/// lift's or an effort's time.
struct StatTableRow<Label: View, Marks: View>: View {
    private let value: Text
    private let muted: Bool
    private let alignment: VerticalAlignment
    private let label: Label
    private let marks: Marks

    /// `alignment` lines the value up with the label's first line, or (`.center`) with a label of several lines as a whole.
    init(
        value: Text, muted: Bool = false, alignment: VerticalAlignment = .firstTextBaseline, @ViewBuilder label: () -> Label,
        @ViewBuilder marks: () -> Marks
    ) {
        self.value = value
        self.muted = muted
        self.alignment = alignment
        self.label = label()
        self.marks = marks()
    }

    var body: some View {
        HStack(alignment: alignment, spacing: 12) {
            label.frame(maxWidth: .infinity, alignment: .leading)
            marks
            value
                .fontWeight(muted ? .regular : .medium)
                .monospacedDigit()
                .multilineTextAlignment(.trailing)
                .foregroundStyle(muted ? AnyShapeStyle(.secondary) : AnyShapeStyle(.primary))
        }
        .accessibilityElement(children: .combine)
    }
}

extension StatTableRow where Marks == EmptyView {
    /// A row with no marks before its value.
    init(
        value: Text, muted: Bool = false, alignment: VerticalAlignment = .firstTextBaseline, @ViewBuilder label: () -> Label
    ) {
        self.init(value: value, muted: muted, alignment: alignment, label: label) { EmptyView() }
    }
}

extension StatTableRow where Label == Text, Marks == EmptyView {
    /// A plain label and its value.
    init(_ label: Text, value: Text, muted: Bool = false) {
        self.init(value: value, muted: muted) { label }
    }
}
