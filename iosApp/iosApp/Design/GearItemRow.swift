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
    /// The photo's description (feed/photo-descriptions), read out for the photo; with none it is "Photo of" the item.
    var photoAlt: String?
    var visibility: String?
    var retired = false
    var total: (value: Text, unit: Text)?
    var opens: (() -> Void)?
    @ViewBuilder var trailing: () -> Trailing
    @Environment(\.dynamicTypeSize) private var typeSize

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
            GearTile(type: type, photoUrl: photoUrl, label: PhotoLabels.shared.of(alt: photoAlt, index: 0, count: 1, subject: name))
            VStack(alignment: .leading, spacing: 2) {
                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    Text(verbatim: name).font(.body.weight(.semibold)).foregroundStyle(.primary).lineLimit(2)
                    if retired {
                        StatusBadge(mark: GearTexts.shared.retired)
                    }
                }
                // At the largest text the mark goes under the kind, which it would leave a letter or two.
                let kindLine =
                    typeSize.isAccessibilitySize
                    ? AnyLayout(VStackLayout(alignment: .leading, spacing: 2)) : AnyLayout(HStackLayout(spacing: 8))
                kindLine {
                    kind.font(.caption).foregroundStyle(.secondary).lineLimit(1)
                    if let visibility {
                        AudienceMark(visibility: visibility)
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
        name: String, type: String, kind: Text, photoUrl: String? = nil, photoAlt: String? = nil, visibility: String? = nil,
        retired: Bool = false, total: (value: Text, unit: Text)? = nil, opens: (() -> Void)? = nil
    ) {
        self.init(
            name: name, type: type, kind: kind, photoUrl: photoUrl, photoAlt: photoAlt, visibility: visibility, retired: retired,
            total: total, opens: opens
        ) { EmptyView() }
    }
}

/// The item's photo, or its type's icon on a tile one tonal step up from the row.
struct GearTile: View {
    let type: String
    let photoUrl: String?
    /// What a screen reader says for the photo, which is silent without one (a row that names the item already); the type's icon is
    /// never read.
    var label: (any AppText)?
    var size: CGFloat = 44

    var body: some View {
        Group {
            if let photoUrl {
                if let label {
                    Thumbnail(url: photoUrl, size: size)
                        .accessibilityElement()
                        .accessibilityLabel(Text(label))
                        .accessibilityAddTraits(.isImage)
                } else {
                    Thumbnail(url: photoUrl, size: size).accessibilityHidden(true)
                }
            } else {
                SportIcon(KotlinActivityType(sport: GearTexts.shared.iconSport(type: type), subSport: nil), size: size / 2)
                    .foregroundStyle(.secondary)
                    .frame(width: size, height: size)
                    .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 8, style: .continuous))
                    .accessibilityHidden(true)
            }
        }
    }
}
