import SwiftUI

/// Views side by side in equal columns, each at its column's start, as the shared UI's weighted rows lay them out (an activity page's
/// hero, a card's figures): at least `columns` of them, the ones with no view left empty, so a card's figures line up with the next
/// card's. Its ideal width is the widest view's times the number of columns, so a `ViewThatFits` takes it only when every view fits its
/// equal share.
struct EqualColumns: Layout {
    var columns = 0
    var spacing: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        guard !subviews.isEmpty else { return .zero }
        let count = CGFloat(max(columns, subviews.count))
        let gaps = spacing * (count - 1)
        let widest = subviews.map { $0.sizeThatFits(.unspecified).width }.max() ?? 0
        let width = proposal.width ?? widest * count + gaps
        let column = (width - gaps) / count
        let height = subviews.map { $0.sizeThatFits(ProposedViewSize(width: column, height: nil)).height }.max() ?? 0
        return CGSize(width: width, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let count = CGFloat(max(columns, subviews.count))
        let column = (bounds.width - spacing * (count - 1)) / count
        for (index, subview) in subviews.enumerated() {
            subview.place(
                at: CGPoint(x: bounds.minX + CGFloat(index) * (column + spacing), y: bounds.minY), anchor: .topLeading,
                proposal: ProposedViewSize(width: column, height: nil))
        }
    }
}
