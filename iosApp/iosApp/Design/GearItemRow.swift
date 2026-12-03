import SwiftUI

/// One gear item, drawn one way in every list of gear (DESIGN.md "Gear item row"; the gear list, a collection, Edit collection): a 44-point
/// thumbnail (the photo, or the type's icon on a tonal tile, `GearTexts.iconSport`), the name in semibold with the small Retired badge when
/// retired, its kind with the owner's audience mark, and its main total trailing as value over unit. Tapping it opens what `opens` opens;
/// a `trailing` control (a move or remove button) stays outside the row's own button. It goes in the system's `List`, as the Compose
/// `GearItemRow` does in a card of rows.
struct GearItemRow<Trailing: View>: View {
    let name: String
    let type: String
    let kind: Text
    var photoUrl: String?
    var visibility: String?
    var retired = false
    var total: (value: Text, unit: Text)?
    var opens: (() -> Void)?
    @ViewBuilder var trailing: () -> Trailing

    var body: some View {
        HStack(spacing: 12) {
            if let opens {
                // Plain, so this button alone takes the taps on it: a list row's buttons in the default style would all fire.
                Button(action: opens) { content.contentShape(Rectangle()) }
                    .buttonStyle(.plain)
            } else {
                content
            }
            trailing()
        }
    }

    private var content: some View {
        HStack(spacing: 12) {
            GearTile(type: type, photoUrl: photoUrl)
            VStack(alignment: .leading, spacing: 2) {
                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    Text(verbatim: name).font(.body.weight(.semibold)).foregroundStyle(.primary).lineLimit(2)
                    if retired {
                        MarkBadge(.gearRetired)
                    }
                }
                HStack(spacing: 8) {
                    kind.font(.caption).foregroundStyle(.secondary).lineLimit(1)
                    if let visibility {
                        AudienceMark(
                            audience: VisibilityTexts.shared.mark(visibility: visibility),
                            description: VisibilityTexts.shared.markDescription(visibility: visibility),
                            icon: VisibilityTexts.shared.markIcon(visibility: visibility))
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            if let total {
                VStack(alignment: .trailing, spacing: 0) {
                    total.value.font(.headline).monospacedDigit().foregroundStyle(.primary)
                    total.unit.font(.caption).foregroundStyle(.secondary)
                }
                .lineLimit(1)
                .fixedSize()
            }
        }
        .accessibilityElement(children: .combine)
    }
}

extension GearItemRow where Trailing == EmptyView {
    /// A row with nothing at its trailing end but its total.
    init(
        name: String, type: String, kind: Text, photoUrl: String? = nil, visibility: String? = nil, retired: Bool = false,
        total: (value: Text, unit: Text)? = nil, opens: (() -> Void)? = nil
    ) {
        self.init(
            name: name, type: type, kind: kind, photoUrl: photoUrl, visibility: visibility, retired: retired, total: total, opens: opens
        ) { EmptyView() }
    }
}

/// The item's photo, or its type's icon on a tile one tonal step up from the row.
struct GearTile: View {
    let type: String
    let photoUrl: String?
    var size: CGFloat = 44

    var body: some View {
        Group {
            if let photoUrl {
                Thumbnail(url: photoUrl, size: size)
            } else {
                SportIcon(KotlinActivityType(sport: GearTexts.shared.iconSport(type: type), subSport: nil), size: size / 2)
                    .foregroundStyle(.secondary)
                    .frame(width: size, height: size)
                    .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 8, style: .continuous))
            }
        }
        .accessibilityHidden(true)
    }
}
