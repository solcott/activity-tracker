import SwiftUI

/// A group of content that belongs together, like a metric with its chart: an inset section on the grouped background, as the shared
/// UI's card is on iOS.
struct AppCard<Content: View>: View {
    private let content: Content

    init(@ViewBuilder content: () -> Content) {
        self.content = content()
    }

    var body: some View {
        content
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}

/// Work in progress with no known end: the system's spinner, small where it sits over content that is already there.
struct AppProgress: View {
    var small = false

    var body: some View {
        ProgressView().controlSize(small ? .small : .regular)
    }
}

extension View {
    /// A tile inset in a card or row (a post's name proposal, a threshold's overview): the content across the width on the fill a field
    /// uses, in a rounded box, `vertical` points from its top and bottom.
    func insetTile(vertical: CGFloat = 12) -> some View {
        frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 12)
            .padding(.vertical, vertical)
            .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}

/// A form's work in progress, a section of its own holding the spinner across the row (a save, a file being read).
struct FormProgressSection: View {
    var body: some View {
        Section { AppProgress().frame(maxWidth: .infinity) }
    }
}
