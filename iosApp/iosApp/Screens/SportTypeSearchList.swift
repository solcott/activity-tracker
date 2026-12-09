import SwiftUI

/// A type picker's sheet (the feed filter's types, the activity form's type): a search field, the quick types while nothing is typed,
/// then each category folded to a row under `foldedTitle`, those in `openCategories` open (Kotlin's `startsOpen`), a sport with
/// sub-sports under it collapsed until disclosed. While something is typed it lists every match `groups` gives for it (the shared
/// rule), expanded, with no quick types. Each picker draws its own rows: `quickRow` for a
/// quick type, `header` for a category's label (given whether a search is on), and `row` for a type, with the sub-sports a collapsed
/// sport hides.
struct SportTypeSearchList<QuickRow: View, Header: View, Row: View, Toolbar: ToolbarContent>: View {
    private let title: Text
    private let foldedTitle: Text
    private let quickTypes: [KotlinActivityType]
    private let groups: (String) -> [SportTypeGroup]
    private let quickRow: (KotlinActivityType) -> QuickRow
    private let header: (SportTypeGroup, _ searching: Bool) -> Header
    private let row: (KotlinActivityType, _ collapsed: [KotlinActivityType]) -> Row
    private let toolbar: Toolbar
    /// The search, which only the sheet uses, so it starts empty each time the sheet opens.
    @State private var query: String
    @State private var expanded: Set<String>
    @State private var openCategories: Set<SportCategory>

    /// `query` starts the search typed and `expanded` the sports disclosed (by their token), for a preview or snapshot.
    init(
        title: Text, foldedTitle: Text, quickTypes: [KotlinActivityType], openCategories: [SportCategory], query: String = "",
        expanded: Set<String> = [], groups: @escaping (String) -> [SportTypeGroup],
        @ViewBuilder quickRow: @escaping (KotlinActivityType) -> QuickRow,
        @ViewBuilder header: @escaping (SportTypeGroup, _ searching: Bool) -> Header,
        @ViewBuilder row: @escaping (KotlinActivityType, _ collapsed: [KotlinActivityType]) -> Row,
        @ToolbarContentBuilder toolbar: () -> Toolbar
    ) {
        self.title = title
        self.foldedTitle = foldedTitle
        self.quickTypes = quickTypes
        self.groups = groups
        self.quickRow = quickRow
        self.header = header
        self.row = row
        self.toolbar = toolbar()
        _query = State(initialValue: query)
        _expanded = State(initialValue: expanded)
        _openCategories = State(initialValue: Set(openCategories))
    }

    var body: some View {
        let searching = SportTypeSearch.shared.searching(query: query)
        let groups = groups(query)
        NavigationStack {
            List {
                if !searching {
                    Section {
                        ForEach(quickTypes, id: \.key) { quickRow($0) }
                    } header: {
                        SectionHeader(Text(.sportPickerQuick))
                    }
                }
                if groups.isEmpty {
                    Text(.sportPickerNoMatches).foregroundStyle(.secondary)
                }
                SportTypeGroupsList(
                    groups: groups, searching: searching, expanded: $expanded, openCategories: $openCategories, foldedTitle: foldedTitle
                ) { group in
                    header(group, searching)
                } row: { type, collapsed in
                    row(type, collapsed)
                }
            }
            .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always), prompt: Text(.sportPickerSearch))
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar { toolbar }
        }
    }
}

/// A type's label in a picker's row: its icon in the tint and its name, with `hidden` (the chosen sub-sport a collapsed sport holds)
/// named under it in the tint.
struct SportTypeLabel: View {
    let type: KotlinActivityType
    var hidden: KotlinActivityType?

    var body: some View {
        SportIcon(type).foregroundStyle(.tint)
        VStack(alignment: .leading, spacing: 2) {
            Text(LabelText.shared.activityType(type: type)).foregroundStyle(.primary)
            if let hidden {
                Text(LabelText.shared.activityType(type: hidden)).font(.footnote).foregroundStyle(.tint)
            }
        }
    }
}
