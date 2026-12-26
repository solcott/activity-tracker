import SwiftUI

extension View {
    /// Lets text be selected and copied (ui/text-selection), as Compose's `SelectableText` does: what someone wrote, where it's read in
    /// full, and the title or name that heads a page. A long press selects a part of it on iOS 27 and later, and copies all of it before.
    /// Keep it off text inside something that opens when pressed.
    @ViewBuilder func selectable(_ on: Bool = true) -> some View {
        if on { textSelection(.enabled) } else { self }
    }
}
