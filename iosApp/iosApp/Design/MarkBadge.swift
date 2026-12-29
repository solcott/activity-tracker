import SwiftUI

/// A small tonal label beside a name or title: who may see a figure or an activity ("Only me", "Followers"), or a fact about an athlete
/// ("Follows you", a lock and "Approves followers"), or the app's own word for a row (threshold history's "Current"). Muted text on the
/// system's fill in a continuous rounded rectangle; nothing when `text` is nil. `description` ("Visible to: Followers") stands for the
/// visible word, so VoiceOver reads it once. `solid` turns it round, the background's colour on ink, for the one mark that leads its
/// list (a PR on an effort's row, Best on a segment's page). On the violet header its fill is a step of the header's own.
struct MarkBadge: View {
    private let text: Text?
    private let description: Text?
    private let icon: AppIcon?
    private let solid: Bool
    @Environment(\.onHeader) private var onHeader

    init(text: (any AppText)?, description: (any AppText)? = nil, icon: AppIcon? = nil, solid: Bool = false) {
        self.text = text.map { Text($0) }
        self.description = description.map { Text($0) }
        self.icon = icon
        self.solid = solid
    }

    /// A badge of the app's own words.
    init(_ title: LocalizedStringResource, icon: AppIcon? = nil) {
        text = Text(title)
        description = nil
        self.icon = icon
        solid = false
    }

    var body: some View {
        if let text {
            HStack(spacing: 4) {
                if let icon {
                    Image(icon).imageScale(.small)
                }
                text
            }
            .foregroundStyle(
                solid
                    ? AnyShapeStyle(Color(uiColor: .systemBackground))
                    : onHeader ? AnyShapeStyle(HeaderColors.ink) : AnyShapeStyle(.secondary)
            )
            .badgeShape(onHeader && !solid ? HeaderColors.badge : Color(uiColor: solid ? .label : .secondarySystemFill))
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(description ?? text)
        }
    }
}
