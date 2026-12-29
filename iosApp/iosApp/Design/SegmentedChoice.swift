import SwiftUI

extension View {
    /// A picker of a page's views, or of a few short values, as the system's segmented control (ui/card-pages "Views and values on iOS"):
    /// no wider than 420 points, so it never stretches across an iPad, at `alignment` in the room it's given. At accessibility text sizes,
    /// which the system's control doesn't follow, it is the system's menu naming the choice, or "Choose" while nothing is `chosen`.
    func segmentedChoice(chosen: Bool = true, alignment: Alignment = .leading) -> some View {
        modifier(SegmentedChoice(chosen: chosen, alignment: alignment))
    }
}

private struct SegmentedChoice: ViewModifier {
    let chosen: Bool
    let alignment: Alignment
    @Environment(\.dynamicTypeSize) private var typeSize

    func body(content: Content) -> some View {
        if !typeSize.isAccessibilitySize {
            content
                .pickerStyle(.segmented)
                .frame(maxWidth: 420)
                .frame(maxWidth: .infinity, alignment: alignment)
        } else {
            menu(content).frame(maxWidth: .infinity, alignment: alignment)
        }
    }

    @ViewBuilder private func menu(_ picker: Content) -> some View {
        if chosen {
            // The menu names the choice; its label, drawn beside it in some rows, would say it twice.
            picker.pickerStyle(.menu).labelsHidden()
        } else {
            Menu {
                picker.pickerStyle(.inline)
            } label: {
                // With the mark and room a menu's own label has, so a choice made changes only the words.
                HStack(spacing: 6) {
                    Text(.choiceUnset)
                    Image(systemName: "chevron.up.chevron.down").imageScale(.small)
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 7)
            }
        }
    }
}
