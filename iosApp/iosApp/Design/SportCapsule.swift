import SwiftUI

/// A sport in a hairline capsule, as the profile lists an athlete's sports and edit profile offers them: its icon and name, or another
/// short label (Add), in the subheadline style. Read as one element.
struct SportCapsule<Content: View>: View {
    @ViewBuilder let content: () -> Content

    var body: some View {
        HStack(spacing: 6) { content() }
            .font(.subheadline)
            .padding(.leading, 10)
            .padding(.trailing, 12)
            .padding(.vertical, 6)
            .overlay(Capsule().strokeBorder(Color(uiColor: .separator)))
            .contentShape(Capsule())
            .accessibilityElement(children: .combine)
    }
}
