import SwiftUI

/// A state on a small badge (Pending, Cancelled, Full, Retired, a trail's Open or Closed), as the shared `StatusBadge`: the state's icon
/// then its words in `MarkBadge`'s shape, on the secondary container so a state reads apart from a role's quiet `MarkBadge`, or in red on
/// a red tint when Kotlin says it is an alert (a closed trail, as its page's band). Never violet, amber or a trail-sign colour (DESIGN.md
/// "Badges and audience"). On a coloured panel (a place sign) `onPanel` is the panel's ink, and the badge that ink over a faint fill of it.
/// A `neutral` mark (Not asked) is a plain `MarkBadge` with no icon.
struct StatusBadge: View {
    let mark: StatusMark
    var onPanel: Color?

    var body: some View {
        if mark.neutral {
            MarkBadge(text: mark.text)
        } else {
            badge
        }
    }

    private var badge: some View {
        HStack(spacing: 4) {
            if let icon = mark.kind.appIcon { Image(icon).imageScale(.small) }
            Text(mark.text).lineLimit(1)
        }
        .foregroundStyle(onPanel.map { AnyShapeStyle($0) } ?? (mark.alert ? AnyShapeStyle(.error) : AnyShapeStyle(.primary)))
        .badgeShape(fill)
        .fixedSize()
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(mark.text))
    }

    private var fill: AnyShapeStyle {
        // On a sign the badge is the sign's ink, an alert too: the closure's red belongs to the page's band (DESIGN.md "Place sign").
        if let onPanel { return AnyShapeStyle(onPanel.opacity(0.15)) }
        if mark.alert { return AnyShapeStyle(Color.error.opacity(0.12)) }
        return AnyShapeStyle(.secondaryContainer)
    }
}

/// A row of state badges (an event's), wrapping when they don't fit; nothing without any.
struct StatusBadges: View {
    let marks: [StatusMark]

    var body: some View {
        if !marks.isEmpty {
            FlowRow(spacing: 6) {
                ForEach(marks.indices, id: \.self) { StatusBadge(mark: marks[$0]) }
            }
        }
    }
}

extension View {
    /// A badge's shape, `StatusBadge`'s and `MarkBadge`'s: its caption type, padded in a small continuous rounded rectangle of `fill`.
    func badgeShape(_ fill: some ShapeStyle) -> some View {
        font(.caption.weight(.medium))
            .padding(.horizontal, 6)
            .padding(.vertical, 2)
            .background(fill, in: RoundedRectangle(cornerRadius: 6, style: .continuous))
    }
}

extension StatusKind {
    /// Each state's icon, as the shared UI's `StatusKind.icon()`; none for Not asked.
    var appIcon: AppIcon? {
        switch self {
        case .Pending, .TimeChanged, .Proposed: .schedule
        case .Cancelled: .close
        case .Full: .people
        case .Retired, .Duplicate, .Archived: .archive
        case .Open: .check
        case .Banned: .block
        case .Closed: .closed
        case .Advisory: .warning
        case .Live: .live
        case .NotAsked: nil
        }
    }
}
