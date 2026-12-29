import SwiftUI

/// The last row of a section whose list the athlete grows (DESIGN.md "Create actions"), as the shared `AppAddRow`: the add icon and its
/// label in the accent, with an optional `help` line under the label in the plain secondary colour (what Add a sport does). A `Button`
/// row, or a `Menu`'s label through `AddRowLabel`.
struct AddRow: View {
    private let title: Text
    private let help: Text?
    private let action: () -> Void
    @Environment(\.openEdges) private var edges

    init(_ title: LocalizedStringResource, help: LocalizedStringResource? = nil, action: @escaping () -> Void) {
        self.title = Text(title)
        self.help = help.map { Text($0) }
        self.action = action
    }

    /// A row whose words are Kotlin's.
    init(_ title: any AppText, help: (any AppText)? = nil, action: @escaping () -> Void) {
        self.title = Text(title)
        self.help = help.map { Text($0) }
        self.action = action
    }

    var body: some View {
        let button = Button(action: action) { AddRowLabel(title: title, help: help) }
        if edges != nil {
            // An open page's plain list draws a row's button in ink, where the grouped list tints it.
            button.buttonStyle(.borderless)
        } else {
            button
        }
    }
}

/// `AddRow`'s look, for a row that opens a menu: the plus beside the label, the help leading-aligned under it, not in the menu's tint.
struct AddRowLabel: View {
    let title: Text
    var help: Text?

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 12) {
            Image(AppIcon.add)
            VStack(alignment: .leading, spacing: 2) {
                title
                if let help {
                    help
                        .font(.footnote)
                        .foregroundStyle(Color(.secondaryLabel))
                        .multilineTextAlignment(.leading)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}
