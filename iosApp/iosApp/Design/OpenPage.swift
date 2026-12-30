import SwiftUI

/// The open page's spacing (DESIGN.md "Card pages"), as the shared `PageRhythm`: with no box around a group, the space above it, its
/// heading and the hairlines between its rows are what hold it together.
nonisolated enum PageRhythm {
    /// Where the page's text starts and ends.
    static let gutter: CGFloat = 16

    /// Above a heading that names a group.
    static let sectionGap: CGFloat = 40

    /// Between a heading and its group.
    static let headingGap: CGFloat = 10

    /// Between a group with no heading and what comes before it.
    static let groupGap: CGFloat = 24

    /// Above a list's group: its `first` sits close under what leads the page, its heading as the feed's first day does.
    static func top(first: Bool, titled: Bool) -> CGFloat {
        if first { titled ? 16 : 0 } else { titled ? sectionGap : groupGap }
    }
}

/// Where an open page's text starts and ends across its list, which its rows read: the gutter on a phone, more where a wide window's column
/// is centred or a second column stands over the list's trailing side.
nonisolated struct OpenEdges: Equatable {
    var leading = PageRhythm.gutter
    var trailing = PageRhythm.gutter
    /// A picture runs to the list's own edges, as on a phone; on a wider page it keeps to the text's column.
    var bleeds = true

    /// The narrowest page whose pictures keep to its column.
    static let wide: CGFloat = 600

    /// The edges of a page `width` wide whose text is at most `readable` wide, beside a column `column` wide at its trailing side.
    static func of(width: CGFloat, readable: CGFloat = 720, column: CGFloat = 0) -> OpenEdges {
        let side = max(PageRhythm.gutter, (width - column - readable) / 2)
        return OpenEdges(leading: side, trailing: side + column, bleeds: width < wide)
    }
}

extension View {
    /// A content page's list (the feed, an activity, a place): plain rows on the page's own ground, for `OpenGroup`s, their text at most
    /// 720 points wide and centred, or where `edges` or the column it is in (`columnEdges`) says. Settings and forms keep the system's grouped list.
    func openPage(edges: OpenEdges? = nil) -> some View {
        modifier(OpenPage(given: edges))
    }

    /// This view as a row that only spaces or names what follows, or whose own content draws its lines: on the gutter, with no hairline.
    /// A `picture` runs to the list's edges on a phone.
    func openRow(top: CGFloat = 0, bottom: CGFloat = 0, picture: Bool = false) -> some View {
        modifier(OpenRow(top: top, bottom: bottom, picture: picture))
    }

    /// This row of a group between the page's edges, `vertical` points over and under it, keeping its hairlines.
    func openInsets(vertical: CGFloat = 11) -> some View {
        openInsets(top: vertical, bottom: vertical)
    }

    func openInsets(top: CGFloat, bottom: CGFloat) -> some View {
        modifier(OpenInsets(top: top, bottom: bottom))
    }

    /// A marked row's `color` behind it (the viewer's own place, the one chosen), else, with nil, the list's own ground: from edge to edge on
    /// a phone, a map's sheet or a grouped list, else around the text's column.
    func rowBand(_ color: Color?) -> some View {
        modifier(RowBand(color: color))
    }

    /// This list's look: an open page's, or, not `open`, the system's grouped list.
    @ViewBuilder func pageList(open: Bool) -> some View {
        if open { openPage() } else { listStyle(.insetGrouped) }
    }

    /// Leaves out this row's hairlines on an open page, where only the rows of a list of alike things are split.
    func openQuiet(_ quiet: Bool = true) -> some View {
        modifier(OpenQuiet(quiet: quiet))
    }
}

private struct OpenPage: ViewModifier {
    let given: OpenEdges?
    @State private var measured = OpenEdges()
    @Environment(\.columnEdges) private var column
    @Environment(\.pageEdges) private var page

    func body(content: Content) -> some View {
        content
            .listStyle(.plain)
            .listSectionSpacing(0)
            .environment(\.defaultMinListRowHeight, 0)
            .environment(\.openEdges, given ?? column ?? page ?? measured)
            .onGeometryChange(for: OpenEdges.self) {
                .of(width: $0.size.width)
            } action: {
                measured = $0
            }
    }
}

private struct OpenRow: ViewModifier {
    let top: CGFloat
    let bottom: CGFloat
    let picture: Bool
    @Environment(\.openEdges) private var edges

    func body(content: Content) -> some View {
        let edges = edges ?? OpenEdges()
        let flush = picture && edges.bleeds
        content
            .listRowInsets(
                EdgeInsets(top: top, leading: flush ? 0 : edges.leading, bottom: bottom, trailing: flush ? 0 : edges.trailing)
            )
            .listRowSeparator(.hidden)
            .listRowBackground(Color.clear)
    }
}

/// A map's sheet or panel shows through its rows, lifted off the page's ground in dark. Elsewhere it sets nothing at all: a background of
/// nil would take away a row's own tint, such as the comment a link lands on.
private struct ColumnGround: ViewModifier {
    let clears: Bool

    func body(content: Content) -> some View {
        if clears { content.listRowBackground(Color.clear) } else { content }
    }
}

private struct RowBand: ViewModifier {
    let color: Color?
    @Environment(\.openEdges) private var edges
    @Environment(\.columnEdges) private var column

    /// How far the band stands outside the column's text, so the words don't touch its edge.
    private static let outset: CGFloat = 12

    func body(content: Content) -> some View {
        content.listRowBackground(ground)
    }

    /// Nil leaves the list's own background; a map's sheet shows through its rows.
    private var ground: AnyView? {
        guard let color else { return column == nil ? nil : AnyView(Color.clear) }
        guard let edges, !edges.bleeds, column == nil else { return AnyView(color) }
        return AnyView(
            RoundedRectangle(cornerRadius: 12, style: .continuous).fill(color)
                .padding(.leading, max(edges.leading - Self.outset, 0))
                .padding(.trailing, max(edges.trailing - Self.outset, 0)))
    }
}

private struct OpenInsets: ViewModifier {
    let top: CGFloat
    let bottom: CGFloat
    @Environment(\.openEdges) private var edges
    @Environment(\.columnEdges) private var column

    func body(content: Content) -> some View {
        if let edges {
            content
                .frame(maxWidth: .infinity, alignment: .leading)
                // The hairlines run the text's width, however the list is inset.
                .alignmentGuide(.listRowSeparatorLeading) { _ in 0 }
                .alignmentGuide(.listRowSeparatorTrailing) { $0.width }
                .listRowInsets(EdgeInsets(top: top, leading: edges.leading, bottom: bottom, trailing: edges.trailing))
                .modifier(ColumnGround(clears: column != nil))
        } else {
            content
        }
    }
}

private struct OpenQuiet: ViewModifier {
    let quiet: Bool
    @Environment(\.openEdges) private var edges

    func body(content: Content) -> some View {
        content.listRowSeparator(quiet && edges != nil ? .hidden : .automatic)
    }
}

/// A group of content on an open page, as the shared `AppGroup`: its heading as a row of its own, not a section header, which a plain
/// list would pin under the bar, then its rows. It owns the space above it. Its last row draws no hairline, since only rows of one group
/// are split.
struct OpenGroup<Heading: View, Content: View>: View {
    private let top: CGFloat
    private let titled: Bool
    private let heading: Heading
    private let content: Content

    /// A group named by `heading`, usually a `SectionHeader`; with `titled` false it has none, only its `top`.
    init(
        top: CGFloat = PageRhythm.sectionGap, titled: Bool = true, @ViewBuilder content: () -> Content, @ViewBuilder heading: () -> Heading
    ) {
        self.top = top
        self.titled = titled && Heading.self != EmptyView.self
        self.heading = heading()
        self.content = content()
    }

    var body: some View {
        Section {
            if titled {
                heading.environment(\.onOpenPage, true).openRow(top: top, bottom: PageRhythm.headingGap)
            } else {
                Color.clear.frame(height: top).openRow().accessibilityHidden(true)
            }
            // A row that sets its own insets keeps them.
            Group { content }.openInsets()
        }
        .listSectionSeparator(.hidden)
    }
}

extension OpenGroup where Heading == EmptyView {
    /// A group with no name, closer to what comes before it.
    init(top: CGFloat = PageRhythm.groupGap, @ViewBuilder content: () -> Content) {
        self.init(top: top, content: content) { EmptyView() }
    }
}

/// A named group on a page that scrolls without a list (Record's sheet, a sent report): its heading as an open page's, `top` under what
/// comes before it, over its content.
struct OpenBlock<Content: View>: View {
    private let title: Text
    private let top: CGFloat
    private let content: Content

    init(_ title: any AppText, top: CGFloat = PageRhythm.sectionGap, @ViewBuilder content: () -> Content) {
        self.title = Text(title)
        self.top = top
        self.content = content()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            SectionHeader(title).environment(\.onOpenPage, true)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.bottom, PageRhythm.headingGap)
            content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.top, top)
    }
}

/// A row that is one action in words (View uploads, Cancel, Done): the list's tinted button. An open page's plain list would draw it in ink.
struct ActionRow: View {
    private let title: Text
    private let role: ButtonRole?
    private let action: () -> Void
    @Environment(\.openEdges) private var edges

    init(_ title: any AppText, role: ButtonRole? = nil, action: @escaping () -> Void) {
        self.init(Text(title), role: role, action: action)
    }

    init(_ title: Text, role: ButtonRole? = nil, action: @escaping () -> Void) {
        self.title = title
        self.role = role
        self.action = action
    }

    var body: some View {
        let button = Button(role: role, action: action) { title }
        if edges != nil { button.buttonStyle(.borderless).openQuiet() } else { button }
    }
}

/// One of a list's alike items (an activity, a post, a thread), as the shared `AppPageItem`: on an open page with no container, split from
/// the item before when it is `divided`, by a grey band or, not `banded`, a hairline from the text's edge (comments); elsewhere a section of
/// the system's grouped list.
struct OpenItem<Content: View>: View {
    var divided = true
    var banded = true
    @ViewBuilder let content: () -> Content
    @Environment(\.openEdges) private var edges

    var body: some View {
        if edges != nil {
            Section {
                if divided {
                    if banded { ItemBand() } else { Hairline().openRow().accessibilityHidden(true) }
                }
                content()
            }
            .listSectionSeparator(.hidden)
        } else {
            Section { content() }
        }
    }
}

/// The grey band between two feed items (DESIGN.md "Card pages"), a row of its own: from edge to edge on a phone or a map's sheet,
/// else the column's width.
struct ItemBand: View {
    /// An item's own actions, with their touch height, are at its foot, so it needs less over the band than under it.
    private static let top: CGFloat = 8
    private static let bottom: CGFloat = 16
    @Environment(\.columnEdges) private var column

    var body: some View {
        // Across a map's sheet or panel whatever its width, where a picture may keep to the gutter.
        Color(.itemBand).frame(height: 10)
            .openRow(top: Self.top, bottom: Self.bottom, picture: true)
            .transformEnvironment(\.openEdges) { if column != nil { $0?.bleeds = true } }
            .accessibilityHidden(true)
    }
}

/// The system's separator as a row of its own; `Divider` turns upright where a row lays its content out sideways.
struct Hairline: View {
    @Environment(\.displayScale) private var scale

    var body: some View {
        Color(.separator).frame(height: 1 / scale).frame(maxWidth: .infinity)
    }
}

/// A group drawn by pages of both kinds: an `OpenGroup` on an open page, its note under its rows, and a section of the system's grouped list
/// in a form (an import's preview, whose cards are the activity page's).
struct PageGroup<Heading: View, Content: View, Footer: View>: View {
    private let titled: Bool
    private let top: CGFloat?
    private let content: Content
    private let heading: Heading
    private let footer: Footer
    @Environment(\.openEdges) private var edges

    init(
        top: CGFloat? = nil, titled: Bool = true, @ViewBuilder content: () -> Content, @ViewBuilder heading: () -> Heading,
        @ViewBuilder footer: () -> Footer = { EmptyView() }
    ) {
        self.top = top
        self.titled = titled && Heading.self != EmptyView.self
        self.content = content()
        self.heading = heading()
        self.footer = footer()
    }

    var body: some View {
        if edges != nil {
            OpenGroup(top: top ?? (titled ? PageRhythm.sectionGap : PageRhythm.groupGap), titled: titled) {
                content
                if Footer.self != EmptyView.self {
                    footer.font(.footnote).foregroundStyle(.secondary).openRow(top: 4)
                }
            } heading: {
                heading
            }
        } else {
            Section {
                content
            } header: {
                if titled { heading }
            } footer: {
                footer
            }
        }
    }
}

extension EnvironmentValues {
    /// Where an open page's text starts and ends (`openPage`); nil outside one, such as in a form's grouped list.
    @Entry var openEdges: OpenEdges?

    /// Where the text of an open page starts and ends in a column that says so (a map's sheet or panel, whose list keeps to the gutter its
    /// sign or heading is on, however wide); nil where the page measures its own width.
    @Entry var columnEdges: OpenEdges?

    /// Where the text of a page's lists starts and ends when it leaves room for a trailing column laid over them, for lists that don't take
    /// their edges as `openPage(edges:)` does; nil where the page measures its own width.
    @Entry var pageEdges: OpenEdges?

    /// Whether a `SectionHeader` heads an open page's group, so it is set at the section size rather than as a grouped list's header.
    @Entry var onOpenPage = false
}
