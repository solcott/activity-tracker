import SwiftUI

/// A state on a small badge (Pending, Cancelled, Full, Retired, a trail's Open or Closed), as the shared `StatusBadge`: the state's icon
/// then its words in `MarkBadge`'s shape, on the secondary container so a state reads apart from a role's quiet `MarkBadge`, or in red on
/// a red tint when Kotlin says it is an alert (a closed trail, as its page's band). Never violet, amber or a trail-sign colour (DESIGN.md
/// "Badges and audience"). On a coloured panel (a place sign) `onPanel` is the panel's ink, and the badge that ink over a faint fill of it.
struct StatusBadge: View {
    let mark: StatusMark
    var onPanel: Color?

    var body: some View {
        HStack(spacing: 4) {
            Image(mark.kind.appIcon).imageScale(.small)
            Text(mark.text).lineLimit(1)
        }
        .font(.caption.weight(.medium))
        .foregroundStyle(mark.alert ? AnyShapeStyle(.error) : onPanel.map { AnyShapeStyle($0) } ?? AnyShapeStyle(.primary))
        .padding(.horizontal, 6)
        .padding(.vertical, 2)
        .background(fill, in: RoundedRectangle(cornerRadius: 6, style: .continuous))
        .fixedSize()
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(mark.text))
    }

    private var fill: AnyShapeStyle {
        if mark.alert { return AnyShapeStyle(Color.error.opacity(0.12)) }
        if let onPanel { return AnyShapeStyle(onPanel.opacity(0.15)) }
        return AnyShapeStyle(.secondaryContainer)
    }
}

extension StatusKind {
    /// Each state's icon, as the shared UI's `StatusKind.icon()`.
    var appIcon: AppIcon {
        switch self {
        case .Pending, .TimeChanged, .Proposed: .schedule
        case .Cancelled: .close
        case .Full: .people
        case .Retired, .Duplicate, .Archived: .archive
        case .Open, .Active: .check
        case .Banned: .block
        case .Closed: .closed
        }
    }
}
