import SwiftUI

/// A small tonal label beside a name or title: who may see a figure or an activity ("Only me", "Followers"), or a fact about an athlete
/// ("Follows you", a lock and "Approves followers"), or the app's own word for a row (threshold history's "Current"). Muted text on the
/// system's fill in a continuous rounded rectangle; nothing when `text` is nil. `description` ("Visible to: Followers") stands for the
/// visible word, so VoiceOver reads it once.
struct MarkBadge: View {
    private let text: Text?
    private let description: Text?
    private let icon: AppIcon?

    init(text: (any AppText)?, description: (any AppText)? = nil, icon: AppIcon? = nil) {
        self.text = text.map { Text($0) }
        self.description = description.map { Text($0) }
        self.icon = icon
    }

    /// A badge of the app's own words.
    init(_ title: LocalizedStringResource, icon: AppIcon? = nil) {
        text = Text(title)
        description = nil
        self.icon = icon
    }

    var body: some View {
        if let text {
            HStack(spacing: 4) {
                if let icon {
                    Image(icon).imageScale(.small)
                }
                text
            }
            .font(.caption.weight(.medium))
            .foregroundStyle(.secondary)
            .padding(.horizontal, 6)
            .padding(.vertical, 2)
            .background(Color(uiColor: .secondarySystemFill), in: RoundedRectangle(cornerRadius: 6, style: .continuous))
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(description ?? text)
        }
    }
}
