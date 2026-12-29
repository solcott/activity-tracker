import SwiftUI

/// Figures side by side, each a `StatBlock`, its value over its label at the row's start (DESIGN.md "Stat Block"): a card's, a form's or
/// a map's figures. `columns` lays them in that many even columns, kept even with fewer figures so one row lines up with the next (a
/// card's or an enlarged map's thirds); without it each figure takes an equal share of the row, `spacing` apart.
struct FigureRow: View {
    /// One figure: a value over its label, and an optional muted line under them (a segment's grade over its length).
    struct Figure {
        let value: Text
        let label: Text
        var detail: Text?
    }

    private let figures: [Figure]
    private let columns: Int?
    private let spacing: CGFloat
    private let font: Font
    private let stacksWhenTight: Bool
    private let ink: Color
    private let muted: Color
    private let detailFont: Font
    @Environment(\.dynamicTypeSize) private var typeSize

    /// `font` sizes the values (`StatBlock`'s); `stacksWhenTight` puts the figures one under another when the columns can't hold them
    /// (an activity card's, at large type sizes).
    init(
        _ figures: [LabeledText], columns: Int? = nil, spacing: CGFloat = 12, font: Font = .title3, stacksWhenTight: Bool = false
    ) {
        self.init(
            figures: figures.map { Figure(value: Text($0.value), label: Text($0.label)) }, columns: columns, spacing: spacing, font: font,
            stacksWhenTight: stacksWhenTight)
    }

    /// On a coloured panel (a place sign) `ink` and `muted` are the panel's, and `detailFont` sizes the lines under the figures.
    init(
        figures: [Figure], columns: Int? = nil, spacing: CGFloat = 12, font: Font = .title3, stacksWhenTight: Bool = false,
        ink: Color = Color(uiColor: .label), muted: Color = Color(uiColor: .secondaryLabel), detailFont: Font = .caption
    ) {
        self.figures = figures
        self.columns = columns
        self.spacing = spacing
        self.font = font
        self.stacksWhenTight = stacksWhenTight
        self.ink = ink
        self.muted = muted
        self.detailFont = detailFont
    }

    /// A place's figures (a sign's, a dive site's conditions, a segment's or a new segment's stretch), each with its muted line under it
    /// when it has one.
    init(
        _ figures: [SignFigure], columns: Int? = nil, spacing: CGFloat = 12, font: Font = .title3,
        ink: Color = Color(uiColor: .label), muted: Color = Color(uiColor: .secondaryLabel), detailFont: Font = .caption
    ) {
        self.init(
            figures: figures.map { Figure(value: Text($0.value), label: Text($0.label), detail: $0.detail.map(Text.init)) },
            columns: columns, spacing: spacing, font: font, ink: ink, muted: muted, detailFont: detailFont)
    }

    /// A card's figures, in equal thirds as the shared `StatsRow` lays them out; one under another when they don't fit side by side (a
    /// large text size).
    static func card(_ figures: [LabeledText]) -> FigureRow {
        FigureRow(figures, columns: 3, font: .headline, stacksWhenTight: true)
    }

    var body: some View {
        if let columns {
            if stacksWhenTight {
                ViewThatFits(in: .horizontal) {
                    EqualColumns(columns: columns, spacing: spacing) { blocks }
                    VStack(alignment: .leading, spacing: 8) { blocks }
                }
            } else {
                EqualColumns(columns: columns, spacing: spacing) { blocks }
            }
        } else if typeSize.isAccessibilitySize {
            // A value stays whole: one under another where they don't fit side by side.
            ViewThatFits(in: .horizontal) {
                EqualColumns(spacing: spacing) { blocks }
                VStack(alignment: .leading, spacing: 8) { blocks }
            }
        } else {
            HStack(alignment: .top, spacing: spacing) {
                ForEach(figures.indices, id: \.self) { index in
                    block(figures[index]).frame(maxWidth: .infinity, alignment: .leading)
                }
            }
        }
    }

    private var blocks: some View {
        ForEach(figures.indices, id: \.self) { index in block(figures[index]) }
    }

    @ViewBuilder private func block(_ figure: Figure) -> some View {
        if let detail = figure.detail {
            VStack(alignment: .leading, spacing: 2) {
                StatBlock(value: figure.value, label: figure.label, alignment: .leading, font: font, ink: ink, muted: muted)
                detail.font(detailFont).foregroundStyle(muted)
            }
        } else {
            StatBlock(value: figure.value, label: figure.label, alignment: .leading, font: font, ink: ink, muted: muted)
        }
    }
}
