import SwiftUI

/// The card a map browse selection pins between the heading and the rows (DESIGN.md "Map browse", the shared `BrowseSelectionCard`'s
/// counterpart): the place's mark and name with a clear button, the muted line of what it is, its figures in thirds as `StatBlock`s,
/// and the one filled Open. In its amenity form (places/amenities) it shows the amenity's open lines and source, and an outlined
/// Directions in place of Open, since an amenity has no page. It is a list `Section` of its own above the rows', so it stays while they scroll.
struct BrowseSelectionCard: View {
    let selection: BrowseSelection
    let clear: () -> Void
    let open: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 12) {
                PlaceMark(selection).view
                Text(selection.name).font(.headline).frame(maxWidth: .infinity, alignment: .leading)
                Button(action: clear) {
                    Image(systemName: "xmark.circle.fill").font(.title3).foregroundStyle(.secondary)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Text(MapBrowseTexts.shared.clearSelection))
            }
            Text(selection.line).font(.subheadline).foregroundStyle(.secondary).fixedSize(horizontal: false, vertical: true)
            let figures = selection.shownFigures
            if !figures.isEmpty {
                FigureRow(figures, columns: BrowseSelectionCard.columns, font: .headline)
            }
            if let amenity = selection.amenity {
                AmenityRowDetails(row: amenity, wide: true, directions: open)
            } else {
                AppButton(selection.openLabel, wide: true, action: open)
            }
        }
        .padding(.vertical, 4)
    }

    /// The figures' thirds, kept even with fewer figures, so a name result's two line up with an area row's three.
    static let columns = 3
}
