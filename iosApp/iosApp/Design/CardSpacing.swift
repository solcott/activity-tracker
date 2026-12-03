import SwiftUI

/// The gap between the cards of a page drawn as an inset grouped list, one card to a section (the feed, an activity, a profile, a post, a
/// segment, a dive site): the shared UI's `ITEM_GAP`, where the list's own section spacing, meant for a settings form's groups, would
/// set them three times as far apart. Forms and settings pages keep the system's spacing.
enum CardSpacing {
    static let gap: CGFloat = 12

    /// The corner of an inset grouped section, the card's: what a picture meeting the card's top is clipped to, since the section doesn't
    /// clip what a row draws edge to edge.
    static var sectionCorner: CGFloat {
        if #available(iOS 26, *) { 26 } else { 10 }
    }

    /// A card's top, rounded as its section's corners are, for a picture that meets it.
    static var top: UnevenRoundedRectangle {
        UnevenRoundedRectangle(topLeadingRadius: sectionCorner, topTrailingRadius: sectionCorner, style: .continuous)
    }
}

extension View {
    /// Spaces the sections of the lists in this view as a card page's: `CardSpacing.gap` apart.
    func cardSpacing() -> some View {
        listSectionSpacing(CardSpacing.gap)
    }
}
