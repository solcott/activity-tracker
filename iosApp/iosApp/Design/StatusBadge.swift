import SwiftUI

/// A state on a small badge (Pending, Cancelled, Full, Retired, a trail's Open or Closed), as the shared `StatusBadge`: the state's icon
/// then its words in `MarkBadge`'s shape, on the secondary container so a state reads apart from a role's quiet `MarkBadge`, or in red on
/// a red tint when Kotlin says it is an alert (a closed trail, as its page's band). Never violet, amber or a trail-sign colour (DESIGN.md
/// "Badges and audience").
struct StatusBadge: View {
    let mark: StatusMark

    var body: some View {
        HStack(spacing: 4) {
            Image(mark.kind.appIcon).imageScale(.small)
            Text(mark.text).lineLimit(1)
        }
        .font(.caption.weight(.medium))
        .foregroundStyle(mark.alert ? AnyShapeStyle(.error) : AnyShapeStyle(.primary))
        .padding(.horizontal, 6)
        .padding(.vertical, 2)
        .background(
            mark.alert ? AnyShapeStyle(Color.error.opacity(0.12)) : AnyShapeStyle(.secondaryContainer),
            in: RoundedRectangle(cornerRadius: 6, style: .continuous)
        )
        .fixedSize()
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(mark.text))
    }
}

extension StatusKind {
    /// Each state's icon, as the shared UI's `StatusKind.icon()`.
    var appIcon: AppIcon {
        switch self {
        case .Pending, .TimeChanged: .schedule
        case .Cancelled: .close
        case .Full: .people
        case .Retired: .archive
        case .Open: .check
        case .Banned: .block
        case .Closed: .closed
        }
    }
}
