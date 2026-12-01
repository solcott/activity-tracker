import SwiftUI

/// Activity types by category (`SportTypeGroups`), one section each, for a sheet's `List`: a sport with sub-sports under it
/// (`SportTypeRow.nested`) discloses them, collapsed until opened, and while `searching` every one is open, so no match hides behind a
/// collapsed sport. Each page draws its own rows and headers: `row` gets a type and, for a collapsed sport's own row, the sub-sports it
/// hides (empty otherwise).
///
/// Given `openCategories`, the categories fold instead: one section (headed `foldedTitle`) holds a disclosure row per category, its
/// `header` as the label, and its types show only while it is open (or `searching`), so the list opens short.
struct SportTypeGroupsList<Header: View, Row: View>: View {
    let groups: [SportTypeGroup]
    var searching = false
    /// The sports disclosed, by their token.
    @Binding var expanded: Set<String>
    /// The categories open, when they fold; nil for a section per category.
    var openCategories: Binding<Set<SportCategory>>?
    var foldedTitle: Text?
    @ViewBuilder let header: (SportTypeGroup) -> Header
    @ViewBuilder let row: (KotlinActivityType, _ collapsed: [KotlinActivityType]) -> Row

    var body: some View {
        if let openCategories, !searching {
            Section {
                ForEach(groups, id: \.category) { group in
                    DisclosureGroup(isExpanded: isOpen(group.category, in: openCategories)) {
                        sports(group)
                    } label: {
                        header(group).fontWeight(.semibold)
                    }
                }
            } header: {
                foldedTitle
            }
        } else {
            ForEach(groups, id: \.category) { group in
                Section {
                    sports(group)
                } header: {
                    header(group)
                }
            }
        }
    }

    private func sports(_ group: SportTypeGroup) -> some View {
        ForEach(group.rows.elements(as: SportTypeRow.self), id: \.type.key) { sport in
            let nested = sport.nested.elements(as: KotlinActivityType.self)
            if nested.isEmpty {
                row(sport.type, [])
            } else {
                let open = searching || expanded.contains(sport.type.sport)
                DisclosureGroup(isExpanded: searching ? .constant(true) : isExpanded(sport.type.sport)) {
                    ForEach(nested, id: \.key) { row($0, []) }
                } label: {
                    row(sport.type, open ? [] : nested)
                }
            }
        }
    }

    private func isOpen(_ category: SportCategory, in open: Binding<Set<SportCategory>>) -> Binding<Bool> {
        Binding(
            get: { open.wrappedValue.contains(category) },
            set: { isOpen in
                if isOpen { open.wrappedValue.insert(category) } else { open.wrappedValue.remove(category) }
            })
    }

    private func isExpanded(_ sport: String) -> Binding<Bool> {
        Binding(
            get: { expanded.contains(sport) },
            set: { open in if open { expanded.insert(sport) } else { expanded.remove(sport) } })
    }
}

/// The categories of `groups` holding a type `isChosen` picks, which a folding picker opens with.
func categoriesHolding(_ groups: [SportTypeGroup], _ isChosen: (KotlinActivityType) -> Bool) -> Set<SportCategory> {
    Set(groups.filter { $0.types.elements(as: KotlinActivityType.self).contains(where: isChosen) }.map(\.category))
}
