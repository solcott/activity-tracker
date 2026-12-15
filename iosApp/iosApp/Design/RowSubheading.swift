import SwiftUI

/// A heading over some of a section's rows, inside the section (a grade band's routes, a place's proposed names): a semibold footnote in
/// the secondary colour, read as a heading.
struct RowSubheading: View {
    private let text: Text

    init(_ text: Text) {
        self.text = text
    }

    var body: some View {
        text.font(.footnote.weight(.semibold)).foregroundStyle(.secondary).accessibilityAddTraits(.isHeader)
    }
}
