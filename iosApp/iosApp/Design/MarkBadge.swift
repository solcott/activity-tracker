import SwiftUI

/// A small tonal label beside a name or title: who may see a figure or an activity ("Only me", "Followers"), or a fact about an athlete
/// ("Follows you", a lock and "Approves followers"). Muted text on the system's fill in a continuous rounded rectangle; nothing when
/// `text` is nil. `description` ("Visible to: Followers") stands for the visible word, so VoiceOver reads it once.
struct MarkBadge: View {
    let text: (any AppText)?
    var description: (any AppText)?
    var icon: AppIcon?

    var body: some View {
        if let text {
            HStack(spacing: 4) {
                if let icon {
                    Image(icon).imageScale(.small)
                }
                Text(text)
            }
            .font(.caption.weight(.medium))
            .foregroundStyle(.secondary)
            .padding(.horizontal, 6)
            .padding(.vertical, 2)
            .background(Color(uiColor: .secondarySystemFill), in: RoundedRectangle(cornerRadius: 6, style: .continuous))
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(description ?? text))
        }
    }
}
