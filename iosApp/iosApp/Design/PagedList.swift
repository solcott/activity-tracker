import AppCommonApi
import IoGithubSolcottUistate
import SwiftUI

/// A list loaded page by page, laid out as ui/content-loading says, from a Kotlin `PagedState`: until the first answer, the first
/// page's progress or failure with Retry, centred as `ContentStateView` draws them; once answered, a grouped list of `top` (the
/// screen's own rows), a refresh's progress or failure, the items, `empty` when it lists nothing, and the next page's progress or
/// failure with Retry. What shows is Kotlin's `PagedShown`, the rule the shared paged list follows too.
///
/// Rows of the screen's own can follow the items (`after`: the viewer's own place on a board), above the empty message and the next
/// page's status, as the shared board orders them. A screen whose `top` rows must stay while a first page loads (a board's choices,
/// since a new choice starts its list again; a notice that explains why nothing loads) sets `keepsTop`: the list is then drawn with
/// `top` before the first answer too, and the first page's progress or failure follows it as a row.
///
/// It asks for the next page (`loadMore`) once the last item loaded is on screen and the state can load more, as the shared
/// `LoadMoreAtEnd` does. The items reach Swift untyped, since Swift export erases the state's type parameters, so the view names
/// their type, and `id` gives each one's identity.
///
/// The items show in one section, or in the `sections` a screen makes of them (a batch's months, each with its heading), in the order
/// given; the next page is still asked for once the last item loaded is on screen, whichever section holds it.
///
/// `open` draws it as an open page (`openPage`): each of `PagedSection.each`'s items (a post's quotes) split from the next by the grey band,
/// any other section a group of rows with hairlines between them, under its heading.
///
/// A screen that lists something else in the items' place for a while (a crag's search results) sets `showsStatus` false then: the
/// list is drawn without the paged state's progress, failures and `empty`, which speak of the items it isn't showing.
struct PagedList<Item, Top: View, Row: View, After: View, Empty: View>: View {
    private let state: KotlinPagedState
    private let errorKind: UiError.Kind
    private let id: (Item) -> String
    private let retry: () -> Void
    private let loadMore: () -> Void
    private let top: Top
    private let row: (Item) -> Row
    private let after: After
    private let empty: Empty
    private let keepsTop: Bool
    private let sections: (([Item]) -> [PagedSection<Item>])?
    private let showsStatus: Bool
    private let open: Bool

    /// The ids of the items on screen, which tell when the last one is.
    @State private var onScreen: Set<String> = []

    init(
        _ state: KotlinPagedState, of item: Item.Type = Item.self, errorKind: UiError.Kind, id: @escaping (Item) -> String,
        keepsTop: Bool = false, sections: (([Item]) -> [PagedSection<Item>])? = nil, showsStatus: Bool = true, open: Bool = false,
        retry: @escaping () -> Void, loadMore: @escaping () -> Void, @ViewBuilder top: () -> Top, @ViewBuilder row: @escaping (Item) -> Row,
        @ViewBuilder after: () -> After, @ViewBuilder empty: () -> Empty
    ) {
        self.state = state
        self.errorKind = errorKind
        self.id = id
        self.keepsTop = keepsTop
        self.sections = sections
        self.showsStatus = showsStatus
        self.open = open
        self.retry = retry
        self.loadMore = loadMore
        self.top = top()
        self.row = row
        self.after = after()
        self.empty = empty()
    }

    var body: some View {
        let shown = PagedShown.Companion.shared.of(state: state, errorKind: errorKind)
        if !showsStatus {
            list(nil)
        } else if shown.firstPage && !keepsTop {
            firstPage(shown.below)
        } else if shown.firstPage {
            // The screen's own rows stay, and the first page's progress or failure follows them.
            List {
                top
                if let below = shown.below {
                    FirstLoadStatus(error: below.failedError, inList: true, retry: retry)
                }
            }
            .pageList(open: open)
        } else {
            list(shown)
        }
    }

    @ViewBuilder private func firstPage(_ status: PagedShown.Status?) -> some View {
        if let status {
            FirstLoadStatus(error: status.failedError, retry: retry)
        } else {
            // A list that isn't loading yet: nothing.
            Color.clear
        }
    }

    /// The list, with `shown`'s statuses, or none without it.
    private func list(_ shown: PagedShown?) -> some View {
        let loaded = state.items.compactMap { $0 as? Item }
        let groups = sections?(loaded) ?? [PagedSection(id: "items", items: loaded)]
        let last = loaded.last.map(id)
        let wantsMore = state.canLoadMore && last.map(onScreen.contains) == true
        return List {
            top
            if let above = shown?.above {
                PagedStatusRow(status: above, layout: .row, retry: retry)
            }
            if open {
                ForEach(groups, id: \.id) { group in
                    let first = group.id == groups.first?.id
                    if group.isItem, let title = group.title {
                        // Under its band, as the feed's later days are.
                        if !first { Section { ItemBand() }.listSectionSeparator(.hidden) }
                        OpenGroup(top: first ? group.top ?? PageRhythm.top(first: true, titled: true) : 0) {
                            rows(group)
                        } heading: {
                            SectionHeader(title)
                        }
                    } else if group.isItem {
                        OpenItem(divided: !first) { rows(group) }
                    } else if !group.items.isEmpty {
                        // The first sits close under the bar or the page's own rows, as the feed's first day does.
                        OpenGroup(
                            top: group.top ?? PageRhythm.top(first: first, titled: group.title != nil), titled: group.title != nil
                        ) {
                            rows(group)
                        } heading: {
                            if let title = group.title { SectionHeader(title) }
                        }
                    }
                }
            } else {
                ForEach(groups, id: \.id) { group in
                    Section {
                        rows(group)
                    } header: {
                        if let title = group.title {
                            SectionHeader(title)
                        }
                    }
                }
            }
            after
            if shown?.showsEmpty == true {
                empty.listStatusRow()
            }
            if let below = shown?.below {
                PagedStatusRow(status: below, retry: retry)
            }
        }
        .pageList(open: open)
        .onChange(of: wantsMore, initial: true) { _, wants in
            if wants { loadMore() }
        }
    }

    private func rows(_ group: PagedSection<Item>) -> some View {
        ForEach(group.items.map { Identified(id: id($0), item: $0) }, id: \.id) { identified in
            row(identified.item)
                .onAppear { onScreen.insert(identified.id) }
                .onDisappear { onScreen.remove(identified.id) }
        }
    }

    /// An item with the identity `id` gives it, which `ForEach` needs as a key path.
    private struct Identified {
        let id: String
        let item: Item
    }
}

extension PagedList where After == EmptyView {
    /// A paged list with no rows after its items.
    init(
        _ state: KotlinPagedState, of item: Item.Type = Item.self, errorKind: UiError.Kind, id: @escaping (Item) -> String,
        keepsTop: Bool = false, sections: (([Item]) -> [PagedSection<Item>])? = nil, showsStatus: Bool = true, open: Bool = false,
        retry: @escaping () -> Void, loadMore: @escaping () -> Void, @ViewBuilder top: () -> Top, @ViewBuilder row: @escaping (Item) -> Row,
        @ViewBuilder empty: () -> Empty
    ) {
        self.init(
            state, of: item, errorKind: errorKind, id: id, keepsTop: keepsTop, sections: sections, showsStatus: showsStatus, open: open,
            retry: retry, loadMore: loadMore, top: top, row: row, after: { EmptyView() }, empty: empty)
    }
}

/// Some of a paged list's items under an optional heading, in the order the screen gives them. A `title` is a group's heading
/// (`SectionHeader`, mixed case: a list of people's relationship and count, a batch's month).
struct PagedSection<Item> {
    let id: String
    var title: Text?
    /// The space over it on an open page; nil for the usual, the first section close under what leads the list.
    var top: CGFloat?
    /// It holds one of a list's alike items (a card, a post) rather than rows of a group.
    var isItem = false
    let items: [Item]

    init(id: String, title: Text? = nil, top: CGFloat? = nil, items: [Item]) {
        self.id = id
        self.title = title
        self.top = top
        self.items = items
    }

    /// Each item in a section of its own, as every list of cards is.
    static func each(_ items: [Item], id: (Item) -> String) -> [PagedSection] {
        items.map {
            var section = PagedSection(id: id($0), items: [$0])
            section.isItem = true
            return section
        }
    }
}

extension PagedSection where Item == ProfileViewBasic {
    /// The relationship groups Kotlin made of a people list's loaded accounts (`PeopleGroup`), each under its heading and count.
    static func people(_ groups: some KotlinCollection) -> [PagedSection] {
        groups.elements(as: PeopleGroup.self).map { group in
            PagedSection(id: group.section.description, title: Text(group.title), items: group.accounts.elements(as: ProfileViewBasic.self))
        }
    }
}

extension View {
    /// A list's row that says how the list stands (progress, a failure, the empty message) rather than listing something: no
    /// background or separator, so it reads as part of the page.
    func listStatusRow() -> some View {
        listRowBackground(Color.clear).listRowSeparator(.hidden).openInsets()
    }
}

/// A list's items loaded page by page, as rows of a list the screen draws (a profile's posts, a club's past events, who went to an
/// event), what `PagedList` is to a page of its own as `ContentStateRows` is to `ContentStateView`: a refresh's progress or failure,
/// each item in a section of its own (the first, or the empty message's, under `header`), `empty` when Kotlin's `PagedShown` says the
/// list answered with nothing, and the next page's progress or failure, each failure with Retry. On an open page the cards are split by the
/// grey band and `rows` are groups.
///
/// It asks for the next page (`loadMore`) whenever the last item loaded is on screen and the state can load more, and asks again when a
/// page arrives that leaves it there, as `PagedList` does. `items` are the state's items as the screen reads them from a typed getter.
struct PagedRows<Item, Header: View, Row: View, Empty: View>: View {
    private let state: KotlinPagedState
    private let items: [Item]
    private let errorKind: UiError.Kind
    private let id: (Item) -> String
    private let retry: () -> Void
    private let loadMore: () -> Void
    private let header: Header
    private let row: (Item) -> Row
    private let empty: Empty
    /// Whether the items are rows of one section (a list of organizations) rather than each a card in a section of its own.
    private let rows: Bool
    /// A heading Kotlin chose over the item at an index (a mixed members tab's relation), starting a section of rows under it.
    private let heading: ((Int) -> (any AppText)?)?
    /// Whether it shows a refresh's own progress or failure; false for a page that says them itself, with its other lists'.
    private let showsRefresh: Bool

    @Environment(\.openEdges) private var edges
    /// The ids of the items on screen, which tell when the last one is.
    @State private var onScreen: Set<String> = []

    init(
        _ state: KotlinPagedState, items: [Item], errorKind: UiError.Kind, id: @escaping (Item) -> String,
        retry: @escaping () -> Void, loadMore: @escaping () -> Void, rows: Bool = false,
        heading: ((Int) -> (any AppText)?)? = nil, showsRefresh: Bool = true,
        @ViewBuilder header: () -> Header, @ViewBuilder row: @escaping (Item) -> Row,
        @ViewBuilder empty: () -> Empty
    ) {
        self.state = state
        self.rows = rows
        self.heading = heading
        self.showsRefresh = showsRefresh
        self.items = items
        self.errorKind = errorKind
        self.id = id
        self.retry = retry
        self.loadMore = loadMore
        self.header = header()
        self.row = row
        self.empty = empty()
    }

    var body: some View {
        let shown = PagedShown.Companion.shared.of(state: state, errorKind: errorKind)
        let wantsMore = state.canLoadMore && items.last.map(id).map(onScreen.contains) == true
        if showsRefresh, let above = shown.above {
            PagedStatusRow(status: above, layout: .row, retry: retry)
        }
        ForEach(groups, id: \.first!.id) { group in
            let first = group[0].index == 0
            let text = heading?(group[0].index)
            if edges != nil, !rows {
                OpenItem(divided: !first) { rows(of: group, wantsMore: wantsMore) }
            } else {
                let headed = first && Header.self != EmptyView.self
                PageGroup(
                    top: headed ? PageRhythm.sectionGap : PageRhythm.top(first: first, titled: text != nil), titled: headed || text != nil
                ) {
                    rows(of: group, wantsMore: wantsMore)
                } heading: {
                    if first { header }
                    if let text { SectionHeader(text) }
                }
            }
        }
        if items.isEmpty {
            // A header stays over an empty list; without one, the empty row joins the rows above as a status row does.
            if Header.self == EmptyView.self {
                if shown.showsEmpty {
                    empty.listStatusRow()
                }
            } else {
                PageGroup {
                    if shown.showsEmpty {
                        empty.listStatusRow()
                    }
                } heading: {
                    header
                }
            }
        }
        if let below = shown.below {
            PagedStatusRow(status: below, layout: .row, retry: retry)
        }
    }

    private func rows(of group: [Numbered], wantsMore: Bool) -> some View {
        ForEach(group, id: \.id) { numbered in
            row(numbered.item)
                .onAppear { onScreen.insert(numbered.id) }
                .onDisappear { onScreen.remove(numbered.id) }
                // Asked for again whenever more can load while the last item shows, so a page that leaves it on screen asks for the next.
                .onChange(of: wantsMore && numbered.index == items.count - 1, initial: true) { _, wants in
                    if wants { loadMore() }
                }
        }
    }

    /// The items as sections: each alone when they are cards, and as rows a section each run under a heading (one when there are none).
    private var groups: [[Numbered]] {
        let numbered = items.enumerated().map { Numbered(index: $0.offset, id: id($0.element), item: $0.element) }
        guard rows else { return numbered.map { [$0] } }
        var groups: [[Numbered]] = []
        for item in numbered {
            if groups.isEmpty || heading?(item.index) != nil { groups.append([item]) } else { groups[groups.count - 1].append(item) }
        }
        return groups
    }

    /// An item with its place in the list and the identity `id` gives it.
    private struct Numbered {
        let index: Int
        let id: String
        let item: Item
    }
}

extension PagedRows where Header == EmptyView {
    /// Paged rows with no heading over the first, as cards or `rows`, and any `heading` Kotlin gives over an item.
    init(
        _ state: KotlinPagedState, items: [Item], errorKind: UiError.Kind, id: @escaping (Item) -> String,
        retry: @escaping () -> Void, loadMore: @escaping () -> Void, rows: Bool = false,
        heading: ((Int) -> (any AppText)?)? = nil, @ViewBuilder row: @escaping (Item) -> Row, @ViewBuilder empty: () -> Empty
    ) {
        self.init(
            state, items: items, errorKind: errorKind, id: id, retry: retry, loadMore: loadMore, rows: rows, heading: heading,
            header: { EmptyView() }, row: row, empty: empty)
    }
}

extension PagedRows where Header == EmptyView, Empty == EmptyView {
    /// Paged rows with no heading and nothing said when the list is empty.
    init(
        _ state: KotlinPagedState, items: [Item], errorKind: UiError.Kind, id: @escaping (Item) -> String,
        retry: @escaping () -> Void, loadMore: @escaping () -> Void, @ViewBuilder row: @escaping (Item) -> Row
    ) {
        self.init(
            state, items: items, errorKind: errorKind, id: id, retry: retry, loadMore: loadMore, header: { EmptyView() }, row: row,
            empty: { EmptyView() })
    }
}
