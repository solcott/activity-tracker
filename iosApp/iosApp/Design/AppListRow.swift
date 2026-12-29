import SwiftUI

/// One row of a list (ui/ios-design-system): its title, a summary of its value when it has one, and either the system's disclosure
/// mark, when tapping it opens something, or the control that changes it. It goes in the system's `List` and `Section`, which draw the
/// grouped look. A row whose page shows beside its list is `selected`: filled with the system's selection grey, and read as selected.
/// A row that opens something can draw its own content in place of the title and summary (`init(selected:opens:content:)`).
struct AppListRow<Trailing: View>: View {
    private let title: Text
    private let summary: Text?
    private let icon: AppIcon?
    private let selected: Bool
    private let opens: (() -> Void)?
    private let trailing: Trailing
    /// Whether `trailing` is the row's own content, drawn before the disclosure mark in place of the title and summary.
    private var custom = false
    /// The row's background while it isn't selected; nil leaves the list's own.
    private var background: Color?
    @Environment(\.columnEdges) private var column

    /// A row with a control at its trailing edge, or with nothing there when `trailing` is left out of a row that only shows a value.
    init(_ title: Text, summary: Text? = nil, icon: AppIcon? = nil, @ViewBuilder trailing: () -> Trailing) {
        self.title = title
        self.summary = summary
        self.icon = icon
        selected = false
        opens = nil
        self.trailing = trailing()
    }

    /// A row that opens something when tapped, drawing `content` (an account's header, a strip's label, a trail's lines) across the row
    /// before the disclosure mark. `selected` marks the row whose page is the one showing beside the list; `background` is the row's
    /// otherwise (clear on a page that draws its own ground).
    init(
        selected: Bool = false, background: Color? = nil, opens action: @escaping () -> Void, @ViewBuilder content: () -> Trailing
    ) {
        title = Text(verbatim: "")
        summary = nil
        icon = nil
        self.selected = selected
        opens = action
        trailing = content()
        custom = true
        self.background = background
    }

    var body: some View {
        row
            // nil leaves the list's own background; a map's sheet shows through its rows.
            .listRowBackground(selected ? Color.selectedRow : background ?? (column == nil ? nil : Color.clear))
            .accessibilityAddTraits(selected ? .isSelected : [])
    }

    @ViewBuilder private var row: some View {
        if let opens {
            // The whole row is the button, so a tap anywhere on it opens what it opens.
            Button(action: opens) { content.contentShape(Rectangle()) }
                .buttonStyle(.plain)
        } else {
            content
        }
    }

    @ViewBuilder private var content: some View {
        if custom {
            HStack(spacing: 12) {
                trailing.frame(maxWidth: .infinity, alignment: .leading)
                DisclosureMark()
            }
        } else {
            standard
        }
    }

    private var standard: some View {
        HStack(spacing: 12) {
            if let icon {
                Image(icon).foregroundStyle(.tint).frame(minWidth: 28)
            }
            // The title keeps its line; a long summary is what wraps, and only once it has all the room the title leaves: without a
            // priority over the spacer it is offered half of that, and wraps beside empty space.
            title.foregroundStyle(.primary).layoutPriority(2)
            Spacer(minLength: 8)
            // The disclosure mark sits close to the summary, as the system's does.
            HStack(spacing: 6) {
                summary?.foregroundStyle(.secondary).multilineTextAlignment(.trailing)
                if opens != nil {
                    DisclosureMark()
                } else {
                    trailing
                }
            }
            .layoutPriority(1)
        }
    }
}

extension AppListRow where Trailing == EmptyView {
    /// A row that opens something when tapped. `opens` is written out, not trailing, so it can't be read as a row's control.
    /// `selected` marks the row whose page is the one showing beside the list.
    init(_ title: Text, summary: Text? = nil, icon: AppIcon? = nil, selected: Bool = false, opens action: @escaping () -> Void) {
        self.title = title
        self.summary = summary
        self.icon = icon
        self.selected = selected
        opens = action
        trailing = EmptyView()
    }

    /// A row that only shows a value.
    init(_ title: Text, summary: Text? = nil, icon: AppIcon? = nil) {
        self.init(title, summary: summary, icon: icon) { EmptyView() }
    }
}

extension Color {
    /// A selected row's fill, the one every list in the app marks its selected row with (a settings row beside its page, a browse or
    /// trail row whose line the map shows): what UIKit fills a selected cell of a grouped table with. The shared UI's is the theme's
    /// secondary container (`Modifier.highlight`).
    static let selectedRow = Color(.systemGray4)
}
