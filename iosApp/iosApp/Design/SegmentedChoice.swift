import SwiftUI

extension View {
    /// A picker of a page's views, or of a few short values, as the system's segmented control (ui/card-pages "Views and values on iOS"):
    /// no wider than 420 points, so it never stretches across an iPad, at `alignment` in the room it's given. Where its names don't all fit
    /// (the control would cut them), and at accessibility text sizes, which it doesn't follow, it is the system's menu naming the choice, or
    /// "Choose" while nothing is `chosen`.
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
            ViewThatFits(in: .horizontal) {
                NarrowestSegments { content.pickerStyle(.segmented) }
                    .frame(maxWidth: 420)
                    .frame(maxWidth: .infinity, alignment: alignment)
                placedMenu(content)
            }
        } else {
            placedMenu(content)
        }
    }

    /// The menu in the row's room. A menu's button keeps room around its words, so at the leading edge it is moved out by that much: the
    /// words then start where the control and the text around it do.
    private func placedMenu(_ picker: Content) -> some View {
        menu(picker)
            .padding(.leading, alignment == .leading ? -Self.menuInset : 0)
            .frame(maxWidth: .infinity, alignment: alignment)
    }

    private static var menuInset: CGFloat { 12 }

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
                .padding(.horizontal, Self.menuInset)
                .padding(.vertical, 7)
            }
        }
    }
}

/// The segmented control, asking for the narrowest width it still shows every name whole at. Its own is its widest name for every choice
/// with room at each name's sides, and it gives up that room before it cuts a name: about a tenth of the width, for names up to some 180
/// points long.
private struct NarrowestSegments: Layout {
    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        guard let control = subviews.first else { return .zero }
        guard proposal.width == nil else { return control.sizeThatFits(proposal) }
        let own = control.sizeThatFits(proposal)
        return CGSize(width: own.width * 0.9, height: own.height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        subviews.first?.place(at: bounds.origin, proposal: ProposedViewSize(bounds.size))
    }
}

/// A form's choice among a few Kotlin names (a goal's measure, a mark's subject), each a `key` it sends when picked, as a `segmentedChoice` at the
/// row's end.
struct SegmentedKeys: View {
    let keys: [String]
    let chosen: String
    var enabled = true
    let name: (String) -> any AppText
    let choose: (String) -> Void

    var body: some View {
        Picker(selection: Binding(get: { chosen }, set: { choose($0) })) {
            ForEach(keys, id: \.self) { key in Text(name(key)).tag(key) }
        } label: {
            EmptyView()
        }
        .segmentedChoice(alignment: .trailing)
        .labelsHidden()
        .disabled(!enabled)
    }
}
