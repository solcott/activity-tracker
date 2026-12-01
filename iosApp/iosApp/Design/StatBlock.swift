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
