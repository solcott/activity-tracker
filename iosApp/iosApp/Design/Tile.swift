import SwiftUI

extension View {
    /// A grey tile on the page, for what is not a row of a group (a notice, quoted words, a live figure): the content across the width on
    /// the fill a field uses, in a rounded box, `vertical` points from its top and bottom.
    func insetTile(vertical: CGFloat = 12) -> some View {
        frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 12)
            .padding(.vertical, vertical)
            .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
    }

    /// Clips a map or picture that keeps to the page's column to a tile's rounded corners.
    func tileShape() -> some View {
        clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}
