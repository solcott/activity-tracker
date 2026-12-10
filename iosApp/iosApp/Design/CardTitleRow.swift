import SwiftUI

/// A card's title inside it, a heading in the headline's weight: its first row, for a section the page's section bar already names (All
/// data's), or the title over a card's own content (the month grid's, a comparison's, a confirmation's question).
struct CardTitleRow: View {
    let title: Text

    init(_ title: Text) {
        self.title = title
    }

    var body: some View {
        title.font(.headline).accessibilityAddTraits(.isHeader)
    }
}
