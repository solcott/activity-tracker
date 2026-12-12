import SwiftUI

/// Views side by side in columns, each at its column's start, as the shared UI's weighted rows lay them out (an activity page's hero, a
/// card's figures, a review's answers): at least `columns` of them, the ones with no view left empty, so a card's figures line up with
/// the next card's. The columns are equal unless `weights` gives each one's share of the width (by position; 1 for a column past them).
/// Its ideal width gives every column room for the widest view at its share, so a `ViewThatFits` takes it only when every view fits.
/// Each view sits at its column's top, or with `centered` halfway down the row (a button beside figures).
struct EqualColumns: Layout {
    var columns = 0
    var spacing: CGFloat
    var weights: [CGFloat] = []
    var centered = false

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        guard !subviews.isEmpty else { return .zero }
        let shares = shares(subviews)
        let gaps = spacing * CGFloat(shares.count - 1)
        let widest = subviews.map { $0.sizeThatFits(.unspecified).width }.max() ?? 0
        let width = proposal.width ?? widest / (shares.min() ?? 1) * shares.reduce(0, +) + gaps
        let widths = columnWidths(width, shares)
        let height = zip(subviews, widths).map { $0.sizeThatFits(ProposedViewSize(width: $1, height: nil)).height }.max() ?? 0
        return CGSize(width: width, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = bounds.minX
        for (subview, width) in zip(subviews, columnWidths(bounds.width, shares(subviews))) {
            let column = ProposedViewSize(width: width, height: nil)
            if centered {
                subview.place(at: CGPoint(x: x, y: bounds.midY), anchor: .leading, proposal: column)
            } else {
                subview.place(at: CGPoint(x: x, y: bounds.minY), anchor: .topLeading, proposal: column)
            }
            x += width + spacing
        }
    }

    /// Each column's share of the width, for at least `columns` columns.
    private func shares(_ subviews: Subviews) -> [CGFloat] {
        (0..<max(columns, subviews.count)).map { $0 < weights.count ? weights[$0] : 1 }
    }

    private func columnWidths(_ width: CGFloat, _ shares: [CGFloat]) -> [CGFloat] {
        let room = max(width - spacing * CGFloat(shares.count - 1), 0)
        let total = shares.reduce(0, +)
        return shares.map { room * $0 / total }
    }
}
