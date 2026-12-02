import SwiftUI

/// The choices of an open strip (DESIGN.md "Choices in a strip"), as the shared `AppChoiceList` lists them: the system's inline picker
/// inside the strip's `DisclosureGroup`, one row per option with its title over a line saying what it means, the chosen one checked, so
/// VoiceOver reads it as a picker. An option that can't be chosen now is dimmed with why under its line, and every option is while
/// `enabled` is false. What each says is Kotlin's `ChoiceOption`s.
struct ChoiceList: View {
    let name: Text
    let options: [ChoiceOption]
    let selected: String
    let enabled: Bool
    let onSelect: (String) -> Void

    init(_ name: Text, options: [ChoiceOption], selected: String, enabled: Bool = true, onSelect: @escaping (String) -> Void) {
        self.name = name
        self.options = options
        self.selected = selected
        self.enabled = enabled
        self.onSelect = onSelect
    }

    var body: some View {
        Picker(selection: Binding(get: { selected }, set: { if $0 != selected { onSelect($0) } })) {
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
        } label: {
            name
        }
        .pickerStyle(.inline)
        .labelsHidden()
        .disabled(!enabled)
    }
}

/// A setting's or consent's explanation (DESIGN.md "Explanations"), as the shared `AppExplanation`: its one line, then More, which opens
/// the rest in place with the strips' motion and turns into Less. With no rest it is the line alone. Never for what a destructive action
/// deletes or keeps. What it says is Kotlin's `ExplanationText`.
struct Explanation: View {
    let text: ExplanationText
    @State private var open = false

    init(_ text: ExplanationText) {
        self.text = text
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            // Never cut: the line and the rest wrap to their whole height.
            Text(text.line).font(.footnote).foregroundStyle(.secondary).fixedSize(horizontal: false, vertical: true)
            if let more = text.more {
                if open {
                    Text(more).font(.footnote).foregroundStyle(.secondary).fixedSize(horizontal: false, vertical: true)
                        .transition(.opacity.combined(with: .move(edge: .top)))
                }
                Button {
                    open.toggle()
                } label: {
                    Text(open ? .explanationLess : .explanationMore)
                }
                .font(.footnote.weight(.semibold))
                .buttonStyle(.borderless)
                .accessibilityHint(open ? Text(verbatim: "") : Text(.explanationMoreLabel))
            }
        }
        .stripMotion(open)
    }
}
