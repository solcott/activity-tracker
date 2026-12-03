import SwiftUI

/// The iOS side of the app's one section heading rule (Compose: `AppSectionHeader`): a heading that names a group sits in its section's
/// `header:`, in the system's own header type, with an optional line of help under it saying what the group holds. A note about the whole
/// group goes in the section's `footer:`, and a title naming a row itself stays in that row.
struct SectionHeader<Help: View>: View {
    private let title: Text?
    private let help: Help?

    /// A heading in the header's own type with `help` under it, such as a check mark beside its words.
    init(_ title: Text, @ViewBuilder help: () -> Help) {
        self.title = title
        self.help = help()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            if let title {
                title.accessibilityAddTraits(.isHeader)
            }
            if let help {
                // The secondary label colour itself: `.secondary` is relative to the header's own secondary style, which dims it twice.
                help.font(.footnote).foregroundStyle(Color(uiColor: .secondaryLabel))
            }
        }
        // Mixed case, as the shared heading reads, rather than the header's small caps.
        .textCase(nil)
    }
}

extension SectionHeader where Help == Text {
    /// A heading, and its help when there is one.
    init(_ title: Text, help: Text? = nil) {
        self.title = title
        self.help = help
    }

    /// A heading from the catalog.
    init(_ title: LocalizedStringResource, help: LocalizedStringResource? = nil) {
        self.init(Text(title), help: help.map { Text($0) })
    }

    /// A heading from the catalog with help Kotlin chose.
    init(_ title: LocalizedStringResource, help: any AppText) {
        self.init(Text(title), help: Text(help))
    }

    /// A heading Kotlin chose, such as the Trail details title.
    init(_ title: any AppText, help: (any AppText)? = nil) {
        self.init(Text(title), help: help.map { Text($0) })
    }

    /// Only help over a section with no heading of its own, such as what privacy zones are over the list of them.
    init(help: Text) {
        self.title = nil
        self.help = help
    }
}
