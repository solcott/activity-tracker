import SwiftUI

/// How every `DisclosureGroup` in the app opens in place (DESIGN.md "Strips"), set once for the whole app (`iOSApp`): its label with the
/// strip's chevron, down while closed and turned up while open, and its content as the rows under it. The system's own arrow points right
/// while closed, which beside rows that open a page reads as a push.
struct StripDisclosureStyle: DisclosureGroupStyle {
    func makeBody(configuration: Configuration) -> some View {
        DisclosureHeader(configuration: configuration)
        if configuration.isExpanded {
            // SwiftUI gives a group inside another group's content the system's style again.
            configuration.content.disclosureGroupStyle(self)
        }
    }
}

/// A strip with something under its header while it is closed, part of the same button (a set of zones' colour blocks, DESIGN.md "Zone
/// blocks"), which folds away as it opens. The row has no insets of its own, so `below` can run to the card's edges; with `flush` it
/// also meets the row's foot, with no hairline under it.
struct StripBelowDisclosureStyle<Below: View>: DisclosureGroupStyle {
    let flush: Bool
    /// The space under what stands below, before what follows it in the card: none for the card's last row.
    var gap: CGFloat = 0
    @ViewBuilder let below: () -> Below

    func makeBody(configuration: Configuration) -> some View {
        let open = configuration.isExpanded
        Button {
            configuration.isExpanded.toggle()
        } label: {
            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 8) {
                    configuration.label.frame(maxWidth: .infinity, alignment: .leading)
                    StripChevron(open: open)
                }
                .padding(.horizontal, 16)
                if !open {
                    below()
                }
            }
            .padding(.top, 11)
            .padding(.bottom, open || !flush ? 11 : gap)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityValue(Text(LabelText.shared.expanded(expanded: open)))
        .listRowInsets(EdgeInsets())
        .listRowSeparator(flush && !open ? .hidden : .automatic, edges: .bottom)
        .alignmentGuide(.listRowSeparatorLeading) { _ in 16 }
        if open {
            configuration.content.disclosureGroupStyle(StripDisclosureStyle())
        }
    }
}

/// The button that opens and closes a disclosure group: its label and the strip's chevron, read with whether it is expanded.
struct DisclosureHeader: View {
    let configuration: DisclosureGroupStyleConfiguration

    var body: some View {
        Button {
            configuration.isExpanded.toggle()
        } label: {
            HStack(spacing: 8) {
                configuration.label.frame(maxWidth: .infinity, alignment: .leading)
                StripChevron(open: configuration.isExpanded)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityValue(Text(LabelText.shared.expanded(expanded: configuration.isExpanded)))
    }
}

/// A strip's label, for a `DisclosureGroup` folded to one row (settings strips, the zone pages, edit profile's details): its title in the
/// body style over what it holds in brief, muted and at most two lines, and an optional mark at the end (who may see it), or under them at
/// an accessibility text size where it doesn't fit beside the title.
struct StripLabel<Mark: View>: View {
    @Environment(\.dynamicTypeSize) private var typeSize
    private let title: Text
    private let summary: Text?
    private let mark: Mark

    init(_ title: Text, summary: Text?, @ViewBuilder mark: () -> Mark) {
        self.title = title
        self.summary = summary
        self.mark = mark()
    }

    var body: some View {
        if Mark.self != EmptyView.self && typeSize.isAccessibilitySize {
            // A mark keeps its width, which at these sizes would leave the title too little room for a word.
            ViewThatFits(in: .horizontal) {
                HStack(spacing: 8) {
                    VStack(alignment: .leading, spacing: 2) {
                        titleLine.frame(maxWidth: .infinity, alignment: .leading)
                        // Wraps under the title, so it doesn't count toward whether the mark fits.
                        summaryLine.frame(minWidth: 0, idealWidth: 0, maxWidth: .infinity, alignment: .leading)
                    }
                    mark
                }
                VStack(alignment: .leading, spacing: 4) {
                    titleLine
                    summaryLine
                    mark
                }
            }
        } else {
            HStack(spacing: 8) {
                VStack(alignment: .leading, spacing: 2) {
                    titleLine
                    summaryLine
                }
                if Mark.self != EmptyView.self {
                    Spacer(minLength: 8)
                    mark
                }
            }
        }
    }

    private var titleLine: some View { title.foregroundStyle(.primary) }

    @ViewBuilder private var summaryLine: some View {
        if let summary {
            summary.font(.subheadline).foregroundStyle(.secondary).lineLimit(2)
        }
    }
}

extension StripLabel where Mark == EmptyView {
    init(_ title: Text, summary: Text?) {
        self.init(title, summary: summary) { EmptyView() }
    }
}

/// The first row of a strip of figures that opens in place (the activity page's metric cards, feed/activity-page-layout), the same height
/// open or closed: its title, its figures under it, a glance at the end (a sparkline, a zone bar) that fades as it opens but keeps its
/// place so nothing moves (left out with `showsGlance` false), and a chevron that turns. A tap sends `toggle`, read as `spoken` with
/// `hint`; without one (a table, always open) it is a plain header with no chevron. At an accessibility text size the glance goes under
/// the title and figures, which need the row's width.
struct FigureStripHeader<Title: View, Figures: View, Glance: View>: View {
    let open: Bool
    let toggle: (() -> Void)?
    let spoken: Text
    let hint: Text
    @Environment(\.dynamicTypeSize) private var typeSize
    private let title: Title
    private let figures: Figures
    private let glance: Glance?

    init(
        open: Bool, toggle: (() -> Void)?, spoken: Text, hint: Text, showsGlance: Bool = true, @ViewBuilder title: () -> Title,
        @ViewBuilder figures: () -> Figures, @ViewBuilder glance: () -> Glance
    ) {
        self.open = open
        self.toggle = toggle
        self.spoken = spoken
        self.hint = hint
        self.title = title()
        self.figures = figures()
        self.glance = showsGlance ? glance() : nil
    }

    var body: some View {
        if let toggle {
            Button(action: toggle) { row.contentShape(Rectangle()) }
                .buttonStyle(.plain)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(spoken)
                .accessibilityHint(hint)
                .accessibilityAddTraits(open ? [.isButton, .isHeader] : .isButton)
        } else {
            row.accessibilityElement(children: .combine).accessibilityAddTraits(.isHeader)
        }
    }

    private var row: some View {
        HStack(spacing: 12) {
            if typeSize.isAccessibilitySize {
                VStack(alignment: .leading, spacing: 8) {
                    lines
                    fadingGlance
                }
            } else {
                lines
                fadingGlance.frame(width: glance == nil ? nil : 104)
            }
            if toggle != nil {
                StripChevron(open: open)
            }
        }
    }

    private var lines: some View {
        VStack(alignment: .leading, spacing: 2) {
            title
            figures
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    @ViewBuilder private var fadingGlance: some View {
        if let glance {
            VStack(spacing: 4) { glance }
                // Kept in the layout, so the title and figures don't move as it fades.
                .opacity(open ? 0 : 1)
                .accessibilityHidden(open)
        }
    }
}

/// Two pieces of a strip's header side by side (its title and badge, a value and its label): at an accessibility text size the second
/// goes under the first when both don't fit whole, so neither breaks inside a word.
struct StripPair<First: View, Second: View>: View {
    private let alignment: VerticalAlignment
    private let spacing: CGFloat
    private let first: First
    private let second: Second
    @Environment(\.dynamicTypeSize) private var typeSize

    init(
        alignment: VerticalAlignment = .center, spacing: CGFloat = 8, @ViewBuilder first: () -> First, @ViewBuilder second: () -> Second
    ) {
        self.alignment = alignment
        self.spacing = spacing
        self.first = first()
        self.second = second()
    }

    var body: some View {
        if typeSize.isAccessibilitySize {
            ViewThatFits(in: .horizontal) {
                beside
                VStack(alignment: .leading, spacing: 2) {
                    first
                    second
                }
            }
        } else {
            beside
        }
    }

    private var beside: some View {
        HStack(alignment: alignment, spacing: spacing) {
            first
            second
        }
    }
}

/// A strip's chevron: pointing down while it is closed, turned up while it is open.
struct StripChevron: View {
    let open: Bool

    var body: some View {
        Image(.chevronDown)
            .font(.footnote.weight(.semibold))
            .foregroundStyle(.secondary)
            .rotationEffect(.degrees(open ? 180 : 0))
            .accessibilityHidden(true)
    }
}

extension Animation {
    /// How a strip opens or closes: a smooth spring with no bounce, as the shared UI's `StripMotion` moves (DESIGN.md "Strips").
    static let strip = Animation.smooth(duration: 0.35)
}

extension View {
    /// Animates strips opening or closing as `value` changes: a strip grows or shrinks in place and what follows moves to its new place,
    /// with `Animation.strip`. With Reduce Motion the change is immediate.
    func stripMotion(_ value: some Equatable) -> some View {
        modifier(StripMotion(value: value))
    }
}

private struct StripMotion<Value: Equatable>: ViewModifier {
    let value: Value
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func body(content: Content) -> some View {
        content.animation(reduceMotion ? nil : .strip, value: value)
    }
}

extension Binding where Value == Bool {
    /// A strip's open state as a disclosure group binds it: open while `isOpen` says so, and opening or closing sends `toggle`, the screen's
    /// own event, so which strip is open stays the presenter's.
    static func strip(isOpen: @escaping () -> Bool, toggle: @escaping () -> Void) -> Binding<Bool> {
        Binding(get: { isOpen() }, set: { open in if open != isOpen() { toggle() } })
    }

    /// Whether the strip `key` is the open one of `open`, the one open strip of a card the view itself keeps: opening it closes any
    /// other.
    static func strip<Key: Equatable>(_ key: Key, of open: Binding<Key?>) -> Binding<Bool> {
        Binding(get: { open.wrappedValue == key }, set: { open.wrappedValue = $0 ? key : nil })
    }
}
