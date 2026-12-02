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

    /// The ids of the items on screen, which tell when the last one is.
    @State private var onScreen: Set<String> = []

    init(
        _ state: KotlinPagedState, of item: Item.Type = Item.self, errorKind: UiError.Kind, id: @escaping (Item) -> String,
        keepsTop: Bool = false, sections: (([Item]) -> [PagedSection<Item>])? = nil, retry: @escaping () -> Void,
        loadMore: @escaping () -> Void, @ViewBuilder top: () -> Top, @ViewBuilder row: @escaping (Item) -> Row,
        @ViewBuilder after: () -> After, @ViewBuilder empty: () -> Empty
    ) {
        self.state = state
        self.errorKind = errorKind
        self.id = id
        self.keepsTop = keepsTop
        self.sections = sections
        self.retry = retry
        self.loadMore = loadMore
        self.top = top()
        self.row = row
        self.after = after()
        self.empty = empty()
    }

    var body: some View {
        let shown = PagedShown.Companion.shared.of(state: state, errorKind: errorKind)
        if shown.firstPage && !keepsTop {
            firstPage(shown.below)
        } else if shown.firstPage {
            // The screen's own rows stay, and the first page's progress or failure follows them.
            List {
                top
                if let below = shown.below {
                    FirstLoadStatus(error: below.failedError, inList: true, retry: retry)
                }
            }
            .listStyle(.insetGrouped)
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

    private func list(_ shown: PagedShown) -> some View {
        let loaded = state.items.compactMap { $0 as? Item }
        let groups = sections?(loaded) ?? [PagedSection(id: "items", items: loaded)]
        let last = loaded.last.map(id)
        let wantsMore = state.canLoadMore && last.map(onScreen.contains) == true
        return List {
            top
            if let above = shown.above {
                PagedStatusRow(status: above, layout: .row, retry: retry)
            }
            ForEach(groups, id: \.id) { group in
                Section {
                    ForEach(group.items.map { Identified(id: id($0), item: $0) }, id: \.id) { identified in
                        row(identified.item)
                            .onAppear { onScreen.insert(identified.id) }
                            .onDisappear { onScreen.remove(identified.id) }
                    }
                } header: {
                    if let title = group.title {
                        SectionHeader(title)
                    } else if let header = group.header {
                        Text(verbatim: header)
                    }
                }
            }
            after
            if shown.showsEmpty {
                empty.listStatusRow()
            }
            if let below = shown.below {
                PagedStatusRow(status: below, retry: retry)
            }
        }
        .listStyle(.insetGrouped)
        .onChange(of: wantsMore, initial: true) { _, wants in
            if wants { loadMore() }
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
        keepsTop: Bool = false, sections: (([Item]) -> [PagedSection<Item>])? = nil, retry: @escaping () -> Void,
        loadMore: @escaping () -> Void, @ViewBuilder top: () -> Top, @ViewBuilder row: @escaping (Item) -> Row,
        @ViewBuilder empty: () -> Empty
    ) {
        self.init(
            state, of: item, errorKind: errorKind, id: id, keepsTop: keepsTop, sections: sections, retry: retry, loadMore: loadMore,
            top: top, row: row, after: { EmptyView() }, empty: empty)
    }
}

/// Some of a paged list's items under an optional heading, in the order the screen gives them. A `title` is a group's heading
/// (`SectionHeader`, mixed case: a list of people's relationship and count); a `header` is the system's own (a batch's month).
struct PagedSection<Item> {
    let id: String
    var header: String?
    var title: Text?
    let items: [Item]

    init(id: String, header: String? = nil, title: Text? = nil, items: [Item]) {
        self.id = id
        self.header = header
        self.title = title
        self.items = items
    }

    /// Each item in a section of its own, as every list of cards is.
    static func each(_ items: [Item], id: (Item) -> String) -> [PagedSection] {
        items.map { PagedSection(id: id($0), items: [$0]) }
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
        listRowBackground(Color.clear).listRowSeparator(.hidden)
    }
}
