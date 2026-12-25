import SwiftUI

extension View {
    /// The list an @ opens in the field of the bar below this view (feed/mentions), over this view's foot, right above that bar and the
    /// keyboard, which stay where they are. Apply it under the bar's own modifier (`pageBar`), so it keeps clear of the bar.
    func mentionList(_ mentions: MentionPickerState?) -> some View {
        overlay(alignment: .bottom) {
            if let mentions, mentions.open {
                MentionList(state: mentions)
                    // From the field's own edge where there's more room than the list takes.
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal, 16)
                    .padding(.bottom, 8)
                    // Read last, after the field and Send, so going on from the field reaches it.
                    .accessibilityElement(children: .contain)
                    .accessibilitySortPriority(-1)
            }
        }
        .announcesMentions(mentions)
    }

    /// Says how many suggestions there are whenever that changes.
    func announcesMentions(_ mentions: MentionPickerState?) -> some View {
        onChange(of: mentions?.announced.map(AppStrings.string)) { _, count in
            if let count { AccessibilityNotification.Announcement(count).post() }
        }
    }
}

/// The people and places an @ can name (feed/mentions), as one card in the system's grouped look: Kotlin's rows (`MentionRow`), people
/// first, as tall as they are up to about five of them or the room there is, then scrolling. A tap picks one.
struct MentionList: View {
    let state: MentionPickerState
    /// Over a form's foot: as wide as the form's cards however wide they are, and with less room than it takes at most it ends after a
    /// whole row, one at least.
    var overForm = false
    /// Inside the card, beside its rows: a form's own cards have more of it at some widths.
    var inset: CGFloat = 16
    /// How tall each row is, the line over it included: one whose words wrap is taller.
    @State private var heights: [Int: CGFloat] = [:]
    /// Five rows and the start of another, so a longer list shows that it scrolls; taller with the athlete's text size.
    @ScaledMetric(relativeTo: .body) private var most: CGFloat = 318

    var body: some View {
        let rows = state.rows.elements(as: (any MentionRow).self)
        AtMost(height: most, rows: overForm ? rows.indices.map { heights[$0] ?? 0 } : []) {
            ViewThatFits(in: .vertical) {
                list(rows)
                ScrollView { list(rows) }
            }
        }
        .background(Color(.secondarySystemGroupedBackground))
        .clipShape(Self.shape)
        .overlay { Self.shape.strokeBorder(Color(.separator), lineWidth: 0.5) }
        .frame(maxWidth: overForm ? .infinity : 700)
        // From the top again whenever the rows change, where the best matches are.
        .id(rows.map(\.key))
    }

    /// The corner of the system's grouped card, which the list lies over at the same width.
    static var corner: CGFloat { if #available(iOS 26, *) { 26 } else { 10 } }
    private static var shape: RoundedRectangle { RoundedRectangle(cornerRadius: corner, style: .continuous) }

    /// A form's own separators stop short of the card's edge since iOS 26.
    private var dividerEnd: CGFloat { if #available(iOS 26, *), overForm { inset } else { 0 } }

    private func list(_ rows: [any MentionRow]) -> some View {
        VStack(spacing: 0) {
            ForEach(Array(rows.enumerated()), id: \.element.key) { index, row in
                VStack(spacing: 0) {
                    if index > 0 {
                        Divider().padding(.leading, inset + MentionRowView.picture + 12).padding(.trailing, dividerEnd)
                    }
                    MentionRowView(row: row, inset: inset) { state.eventSink(MentionEvent.Pick(key: row.key)) }
                }
                .onGeometryChange(for: CGFloat.self, of: { $0.size.height }, action: { heights[index] = $0 })
            }
        }
    }
}

/// Its one view in the room there is, up to `height`, and no taller than the view wants: a `frame(maxHeight:)` would stretch a short one.
/// Given how tall its `rows` are, less room than `height` is as many whole ones as fit, one at least.
private struct AtMost: Layout {
    let height: CGFloat
    let rows: [CGFloat]

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        subviews.first?.sizeThatFits(room(proposal)) ?? .zero
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        subviews.first?.place(at: bounds.origin, proposal: ProposedViewSize(bounds.size))
    }

    private func room(_ proposal: ProposedViewSize) -> ProposedViewSize {
        let room = proposal.height ?? height
        guard room < height, var whole = rows.first, whole > 0 else {
            return ProposedViewSize(width: proposal.width, height: min(room, height))
        }
        for row in rows.dropFirst() {
            guard whole + row <= room else { break }
            whole += row
        }
        return ProposedViewSize(width: proposal.width, height: whole)
    }
}

/// One suggestion: a person's picture or a place's mark in one slot, so every name lines up, its name and a muted line under it. One that
/// can't be picked is dimmed, but not its line, which says why. VoiceOver reads the row as one phrase (`MentionRow.spoken`).
struct MentionRowView: View {
    static let picture: CGFloat = 36

    let row: any MentionRow
    var inset: CGFloat = 16
    let pick: () -> Void

    var body: some View {
        Button(action: pick) {
            HStack(spacing: 12) {
                leading
                    .frame(width: Self.picture)
                    .opacity(row.available ? 1 : 0.5)
                VStack(alignment: .leading, spacing: 1) {
                    Text(row.name)
                        .font(.body.weight(.semibold))
                        .foregroundStyle(.primary)
                        .lineLimit(1)
                        .opacity(row.available ? 1 : 0.5)
                    if let line = row.line {
                        Text(line).font(.subheadline).foregroundStyle(.secondary).lineLimit(2)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(.horizontal, inset)
            .padding(.vertical, 8)
            .contentShape(Rectangle())
        }
        .buttonStyle(MentionRowStyle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(row.spoken))
        .accessibilityAddTraits(.isButton)
        .accessibilityAction { if row.available { pick() } }
        .disabled(!row.available)
    }

    @ViewBuilder private var leading: some View {
        if let person = row as? MentionRow.Person {
            Avatar(
                url: person.account.avatar, name: AppStrings.string(row.name), size: Self.picture,
                blurred: ModerationTexts.shared.avatarBlurred(account: person.account)
            )
        } else if let place = row as? MentionRow.Place {
            // Rows are told apart by what leads them, so an unrated trail has its mark here too, the map's grey line.
            PlaceMark(place.mark).view(showsUnrated: true)
        }
    }
}

/// A row lit while it is pressed, as a list's rows are, and never dimmed by being disabled: its name is dimmed, its reason isn't.
private struct MentionRowStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.background(configuration.isPressed ? Color(.systemGray4) : .clear)
    }
}

#if DEBUG
    #Preview("Mentions") {
        SamplePages(Samples.commentsVariants.filter { $0.key.hasPrefix("mention") }) { state in
            NavigationStack { CommentsView(state: state) }
        }
    }
#endif
