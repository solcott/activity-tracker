import SwiftUI

/// The choices of an open strip (DESIGN.md "Choices in a strip"), as the shared `AppChoiceList` lists them: the system's inline picker
/// inside the strip's `DisclosureGroup`, one row per option with its title over a line saying what it means, the chosen one checked, so
/// VoiceOver reads it as a picker. An option that can't be chosen now is dimmed with why under its line, and every option is while
/// `enabled` is false. What each says is Kotlin's `ChoiceOption`s. One picker can hold its options in groups, each under its title
/// (`ChoiceGroup`), as the shared sheet lists them in one `AppChoiceList` per group.
struct ChoiceList: View {
    let name: Text
    let groups: [ChoiceGroup]
    let selected: String
    let enabled: Bool
    let onSelect: (String) -> Void

    init(_ name: Text, options: [ChoiceOption], selected: String, enabled: Bool = true, onSelect: @escaping (String) -> Void) {
        self.init(name, groups: [ChoiceGroup(title: nil, options: options)], selected: selected, enabled: enabled, onSelect: onSelect)
    }

    init(_ name: Text, groups: [ChoiceGroup], selected: String, enabled: Bool = true, onSelect: @escaping (String) -> Void) {
        self.name = name
        self.groups = groups
        self.selected = selected
        self.enabled = enabled
        self.onSelect = onSelect
    }

    var body: some View {
        Picker(selection: Binding(get: { selected }, set: { if $0 != selected { onSelect($0) } })) {
            ForEach(groups.indices, id: \.self) { index in
                let group = groups[index]
                if let title = group.title {
                    Section {
                        rows(group.options)
                    } header: {
                        // Inside a strip the picker's sections run on as rows, so the title is styled as the heading it is.
                        RowSubheading(title)
                    }
                } else {
                    rows(group.options)
                }
            }
        } label: {
            name
        }
        .pickerStyle(.inline)
        .labelsHidden()
        .disabled(!enabled)
    }

    private func rows(_ options: [ChoiceOption]) -> some View {
        ForEach(options, id: \.key) { option in
            VStack(alignment: .leading, spacing: 2) {
                Text(option.title)
                if let line = option.line {
                    Text(line).font(.subheadline).foregroundStyle(.secondary)
                }
                if let unavailable = option.unavailable {
                    Text(unavailable).font(.footnote).foregroundStyle(.secondary)
                }
            }
            // A picker row ignores `disabled` for its look, so an unavailable option is dimmed as a disabled control is.
            .opacity(option.unavailable == nil ? 1 : 0.4)
            .tag(option.key)
            .disabled(option.unavailable != nil)
        }
    }
}

/// Some of a `ChoiceList`'s options under their `title`; nil for options that lead the list with no title.
struct ChoiceGroup {
    let title: Text?
    let options: [ChoiceOption]
}

/// A setting's or consent's explanation (DESIGN.md "Explanations"), as the shared `AppExplanation`: its one line, then More, which opens
/// the rest in place with the strips' motion and turns into Less. With no rest it is the line alone. Never for what a destructive action
/// deletes or keeps. What it says is Kotlin's `ExplanationText`.
///
/// A footnote in the secondary colour by default, as under a setting; a notice's line (`NoticeCard`) and a promise's (sign-in) give
/// their own `font` and `style`. In a section's footer, whose text is muted already, the style is `.primary`: a second `.secondary` would
/// fade it past reading.
struct Explanation: View {
    private let line: Text
    private let more: Text?
    private let font: Font
    private let style: HierarchicalShapeStyle
    @State private var ownOpen = false
    /// The section's group when it shows one More for all its explanations (`ExplanationGroupMore`); nil for an explanation alone.
    @Environment(\.explanationGroup) private var group

    init(_ text: ExplanationText, font: Font = .footnote, style: HierarchicalShapeStyle = .secondary) {
        self.init(line: Text(text.line), more: text.more.map { Text($0) }, font: font, style: style)
    }

    /// An explanation whose words are already text: the app's own (a notice's catalog strings) or Kotlin's.
    init(line: Text, more: Text?, font: Font = .footnote, style: HierarchicalShapeStyle = .secondary) {
        self.line = line
        self.more = more
        self.font = font
        self.style = style
    }

    private var open: Bool { group?.open ?? ownOpen }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            // Never cut: the line and the rest wrap to their whole height.
            line.font(font).foregroundStyle(style).fixedSize(horizontal: false, vertical: true)
            if let more {
                if open {
                    more.font(font).foregroundStyle(style).fixedSize(horizontal: false, vertical: true)
                        .transition(.opacity.combined(with: .move(edge: .top)))
                }
                // In a group the section's one More opens this rest.
                if group == nil {
                    MoreButton(open: open, hint: Text(.explanationMoreLabel), font: font) { ownOpen.toggle() }
                }
            }
        }
        .stripMotion(open)
    }
}

/// One section's explanations opened together (DESIGN.md "Explanations"): put on a section with `.environment(\.explanationGroup, group)`,
/// its `Explanation`s draw no More of their own, and `ExplanationGroupMore` at its end opens every rest, each under its own line. A view
/// holds one as `@State`, so it lasts as long as the page.
@Observable
final class ExplanationGroup {
    var open = false
}

extension EnvironmentValues {
    /// The group the explanations here belong to; nil outside one.
    @Entry var explanationGroup: ExplanationGroup?
}

/// A group's one More, the last row of its section: shown while any of the explanations the section shows (`shown`, the ones no note
/// stands in for) has a rest, opening them all and turning into Less. The caller names them, since a list's rows can't report up to
/// their section.
struct ExplanationGroupMore: View {
    let group: ExplanationGroup
    let shown: [ExplanationText?]

    var body: some View {
        if shown.contains(where: { $0?.more != nil }) {
            MoreButton(open: group.open, hint: Text(.explanationMoreAllLabel), font: .footnote) { group.open.toggle() }
                .stripMotion(group.open)
        }
    }
}

/// More, or Less while `open`: a semibold borderless text action in the tint, whose hint says what it opens.
private struct MoreButton: View {
    let open: Bool
    let hint: Text
    let font: Font
    let toggle: () -> Void

    var body: some View {
        Button(action: toggle) {
            Text(open ? .explanationLess : .explanationMore)
        }
        .font(font.weight(.semibold))
        .buttonStyle(.borderless)
        // In the accent also inside a group's muted footer.
        .foregroundStyle(.tint)
        .accessibilityHint(open ? Text(verbatim: "") : hint)
    }
}
