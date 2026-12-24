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
        .onChange(of: mentions?.announced.map(AppStrings.string)) { _, count in
            if let count { AccessibilityNotification.Announcement(count).post() }
        }
    }
}

/// The people and places an @ can name (feed/mentions), as one card in the system's grouped look: Kotlin's rows (`MentionRow`), people
/// first, as tall as they are up to about five of them or the room there is, then scrolling. A tap picks one.
struct MentionList: View {
    let state: MentionPickerState
    /// Five rows and the start of another, so a longer list shows that it scrolls; taller with the athlete's text size.
    @ScaledMetric(relativeTo: .body) private var most: CGFloat = 318

    var body: some View {
        let rows = state.rows.elements(as: (any MentionRow).self)
        AtMost(height: most) {
            ViewThatFits(in: .vertical) {
                list(rows)
                ScrollView { list(rows) }
            }
        }
        .background(Color(.secondarySystemGroupedBackground))
        .clipShape(Self.shape)
        .overlay { Self.shape.strokeBorder(Color(.separator), lineWidth: 0.5) }
        .frame(maxWidth: 700)
        // From the top again whenever the rows change, where the best matches are.
        .id(rows.map(\.key))
    }

    /// The corner of the system's grouped card, which the list lies over at the same width.
    private static var shape: RoundedRectangle {
        if #available(iOS 26, *) {
            RoundedRectangle(cornerRadius: 26, style: .continuous)
        } else {
            RoundedRectangle(cornerRadius: 10, style: .continuous)
        }
    }

    private func list(_ rows: [any MentionRow]) -> some View {
        VStack(spacing: 0) {
            ForEach(Array(rows.enumerated()), id: \.element.key) { index, row in
                if index > 0 {
                    Divider().padding(.leading, 16 + MentionRowView.picture + 12)
                }
                MentionRowView(row: row) { state.eventSink(MentionEvent.Pick(key: row.key)) }
            }
        }
    }
}

/// Its one view in the room there is, up to `height`, and no taller than the view wants: a `frame(maxHeight:)` would stretch a short one.
private struct AtMost: Layout {
    let height: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        subviews.first?.sizeThatFits(room(proposal)) ?? .zero
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        subviews.first?.place(at: bounds.origin, proposal: ProposedViewSize(bounds.size))
    }

    private func room(_ proposal: ProposedViewSize) -> ProposedViewSize {
        ProposedViewSize(width: proposal.width, height: min(proposal.height ?? height, height))
    }
}

/// One suggestion: a person's picture or a place's mark in one slot, so every name lines up, its name and a muted line under it. One that
/// can't be picked is dimmed, but not its line, which says why. VoiceOver reads the row as one phrase (`MentionRow.spoken`).
struct MentionRowView: View {
    static let picture: CGFloat = 36

    let row: any MentionRow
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
            .padding(.horizontal, 16)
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

/// A text and its mentions (feed/mentions, Kotlin's `MentionText`), each in semibold violet. Given `open`, each is a link that calls it
/// with whom or what it mentions; without, they are only coloured, for text in something that opens as a whole.
struct MentionedText: View {
    let text: MentionText
    /// The font around it, which a mention takes in semibold.
    var font = Font.body
    var open: ((String) -> Void)?

    var body: some View {
        let targets = text.links.elements(as: MentionLink.self).map(\.target)
        Text(Self.attributed(text, links: open != nil, font: font))
            .font(font)
            .environment(
                \.openURL,
                OpenURLAction { url in
                    guard let open, let index = Self.index(of: url), targets.indices.contains(index) else { return .systemAction }
                    open(targets[index])
                    return .handled
                })
    }

    /// The text as SwiftUI draws it. A mention's link names it by its place in the text's mentions (`mention:1`), which `index(of:)`
    /// reads back.
    static func attributed(_ text: MentionText, links: Bool, font: Font = .body) -> AttributedString {
        var drawn = AttributedString(text.text)
        for (index, link) in text.links.elements(as: MentionLink.self).enumerated() {
            let units = NSRange(location: Int(link.start), length: Int(link.end - link.start))
            guard let range = Range(units, in: text.text), let words = Range(range, in: drawn) else { continue }
            drawn[words].font = font.weight(.semibold)
            drawn[words].foregroundColor = .accentColor
            if links { drawn[words].link = URL(string: "\(scheme):\(index)") }
        }
        return drawn
    }

    static func index(of url: URL) -> Int? {
        guard url.scheme == scheme else { return nil }
        return Int(url.absoluteString.dropFirst(scheme.count + 1))
    }

    private static let scheme = "mention"
}

#if DEBUG
    #Preview("Mentions") {
        SamplePages(Samples.commentsVariants.filter { $0.key.hasPrefix("mention") }) { state in
            NavigationStack { CommentsView(state: state) }
        }
    }
#endif
