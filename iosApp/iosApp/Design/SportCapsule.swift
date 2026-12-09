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

/// The capsule that adds a sport (a profile's Add sports, Edit profile's Add), as the shared one: the add icon and `title` in the accent,
/// in `SportCapsule`'s hairline capsule, a button. The caller picks the button style its row needs.
struct AddSportCapsule: View {
    private let title: any AppText
    private let action: () -> Void

    init(_ title: any AppText, action: @escaping () -> Void) {
        self.title = title
        self.action = action
    }

    var body: some View {
        Button(action: action) {
            SportCapsule {
                Image(AppIcon.add).imageScale(.small)
                Text(title)
            }
            .foregroundStyle(.tint)
        }
    }
}
