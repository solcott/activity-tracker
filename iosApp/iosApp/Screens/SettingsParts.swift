import SwiftUI

/// The pieces Settings' native pages and its search results share (DESIGN.md "Strips", "Choices in a strip", "Explanations"), as the
/// shared UI's `SettingsParts` are, so a setting looks the same wherever it is changed.

/// A setting's switch row with what it does in one line and More, or `note` (saving, sign in again) in place of the line while it applies.
struct SettingSwitchRow: View {
    let title: Text
    let isOn: Bool
    let enabled: Bool
    let explanation: ExplanationText?
    let note: (any AppText)?
    let change: (Bool) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Toggle(isOn: Binding(get: { isOn }, set: { if $0 != isOn { change($0) } })) {
                title.fixedSize(horizontal: false, vertical: true)
            }
            // The brand's violet on toggles, as the shared UI's switches are (DESIGN.md's own world).
            .tint(.accentColor)
            .disabled(!enabled)
            SettingNote(explanation: explanation, note: note)
        }
    }
}

/// A choice in a strip: `title` over the chosen option (`summary`), or with a mark of it at the trailing end (`accessory`, such as
/// Edit activity's `AudienceMark`), opening in place to `options` as a list, each with what it means. `help` leads the list (what the
/// choice covers) and `note` follows it.
struct ChoiceStripRow<Accessory: View>: View {
    let title: Text
    let summary: Text?
    let options: [ChoiceOption]
    let selected: String
    let enabled: Bool
    @Binding var isOpen: Bool
    let help: (any AppText)?
    let note: (any AppText)?
    let accessory: Accessory
    let choose: (String) -> Void

    init(
        title: Text, summary: Text?, options: [ChoiceOption], selected: String, enabled: Bool, isOpen: Binding<Bool>,
        help: (any AppText)? = nil, note: (any AppText)? = nil, @ViewBuilder accessory: () -> Accessory,
        choose: @escaping (String) -> Void
    ) {
        self.title = title
        self.summary = summary
        self.options = options
        self.selected = selected
        self.enabled = enabled
        _isOpen = isOpen
        self.help = help
        self.note = note
        self.accessory = accessory()
        self.choose = choose
    }

    var body: some View {
        DisclosureGroup(isExpanded: $isOpen) {
            if let help {
                Text(help).font(.footnote).foregroundStyle(.secondary)
            }
            ChoiceList(title, options: options, selected: selected, enabled: enabled, onSelect: choose)
            if let note {
                Text(note).font(.footnote).foregroundStyle(.secondary)
            }
        } label: {
            StripLabel(title, summary: summary) { accessory }
        }
        .stripMotion(isOpen)
    }
}

extension ChoiceStripRow where Accessory == EmptyView {
    init(
        title: Text, summary: Text?, options: [ChoiceOption], selected: String, enabled: Bool, isOpen: Binding<Bool>,
        help: (any AppText)? = nil, note: (any AppText)? = nil, choose: @escaping (String) -> Void
    ) {
        self.init(
            title: title, summary: summary, options: options, selected: selected, enabled: enabled, isOpen: isOpen, help: help, note: note,
            accessory: { EmptyView() }, choose: choose)
    }
}

/// Under a setting: `note` while one applies, else its explanation; nothing when neither.
struct SettingNote: View {
    let explanation: ExplanationText?
    let note: (any AppText)?

    var body: some View {
        if let note {
            Text(note).font(.footnote).foregroundStyle(.secondary)
        } else if let explanation {
            Explanation(explanation)
        }
    }
}

extension Binding where Value == Bool {
    /// Whether the strip `key` is the open one of `open`, the one open strip of a card: opening it closes any other.
    static func strip(_ key: String, of open: Binding<String?>) -> Binding<Bool> {
        Binding(get: { open.wrappedValue == key }, set: { open.wrappedValue = $0 ? key : nil })
    }
}
