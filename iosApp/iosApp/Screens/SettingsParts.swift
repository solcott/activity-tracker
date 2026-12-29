import AppCommonApi
import ExportedKotlinPackages
import SwiftUI

/// The pieces Settings' native pages and its search results share (DESIGN.md "Strips", "Choices in a strip", "Explanations"), as the
/// shared UI's `SettingsParts` are, so a setting looks the same wherever it is changed.

/// A setting's switch row with what it does in one line and More, or `note` (saving, sign in again) in place of the line while it applies.
/// Every switch row in the app is this one, so each has the same tint and the same help line under it.
struct SettingSwitchRow: View {
    let title: Text
    let isOn: Bool
    let enabled: Bool
    let explanation: ExplanationText?
    let note: Text?
    /// What VoiceOver calls the switch where `title` alone doesn't tell it from its neighbours.
    var spokenTitle: Text?
    let change: (Bool) -> Void

    /// A setting with its explanation, and `note` in its place while one applies.
    init(
        title: Text, isOn: Bool, enabled: Bool, explanation: ExplanationText?, note: (any AppText)?, change: @escaping (Bool) -> Void
    ) {
        self.title = title
        self.isOn = isOn
        self.enabled = enabled
        self.explanation = explanation
        self.note = note.map { Text($0) }
        self.change = change
    }

    /// A setting with its explanation, or its note in its place while one applies (`setting`, which its section's one More counts too).
    init(title: Text, isOn: Bool, enabled: Bool, setting: SettingExplanation, change: @escaping (Bool) -> Void) {
        self.init(title: title, isOn: isOn, enabled: enabled, explanation: setting.explanation, note: setting.note, change: change)
    }

    /// A switch with one plain help line under it (`note`, when there is one), such as Manage club's Show members.
    init(title: Text, isOn: Bool, enabled: Bool = true, note: Text?, spokenTitle: Text? = nil, change: @escaping (Bool) -> Void) {
        self.spokenTitle = spokenTitle
        self.title = title
        self.isOn = isOn
        self.enabled = enabled
        self.explanation = nil
        self.note = note
        self.change = change
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Toggle(isOn: Binding(get: { isOn }, set: { if $0 != isOn { change($0) } })) {
                title.fixedSize(horizontal: false, vertical: true)
            }
            // The brand's violet on toggles, as the shared UI's switches are (DESIGN.md's own world).
            .tint(.accentColor)
            .accessibilityLabel(spokenTitle ?? title)
            .disabled(!enabled)
            if let note {
                note.font(.footnote).foregroundStyle(.secondary).fixedSize(horizontal: false, vertical: true)
            } else if let explanation {
                Explanation(explanation)
            }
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

/// A setting's explanation and the note that stands in for it while one applies (saving, sign in again): what its row draws, and what
/// its section's one More counts (`ExplainedSection`).
struct SettingExplanation {
    let explanation: ExplanationText?
    let note: (any AppText)?

    /// The explanation under the row: none while a note stands in for it.
    var shown: ExplanationText? { note == nil ? explanation : nil }
}

/// A section of settings whose explanations open together (DESIGN.md "Explanations", as `AppExplanationGroup`): `rows`, each drawing
/// no More of its own, then one More while any of `settings` shows a rest, then `after` (rows that explain nothing, such as Bring in
/// all). `settings` are the rows' own, in their order, only those `rows` show, since a list's rows can't report up to their section.
struct ExplainedSection<Rows: View, After: View>: View {
    let settings: [SettingExplanation]
    let header: Text?
    @ViewBuilder let rows: () -> Rows
    @ViewBuilder let after: () -> After
    /// The section's one More, open or not, for as long as the page.
    @State private var group = ExplanationGroup()

    init(
        settings: [SettingExplanation], header: Text? = nil, @ViewBuilder rows: @escaping () -> Rows,
        @ViewBuilder after: @escaping () -> After
    ) {
        self.settings = settings
        self.header = header
        self.rows = rows
        self.after = after
    }

    var body: some View {
        Section {
            rows()
            ExplanationGroupMore(group: group, shown: settings.map(\.shown))
            after()
        } header: {
            if let header { SectionHeader(header) }
        }
        .environment(\.explanationGroup, group)
    }
}

extension ExplainedSection where After == EmptyView {
    init(settings: [SettingExplanation], header: Text? = nil, @ViewBuilder rows: @escaping () -> Rows) {
        self.init(settings: settings, header: header, rows: rows, after: { EmptyView() })
    }
}

/// Under a setting: `note` while one applies, else its explanation; nothing when neither. In a section's footer its `style` is `.primary`,
/// as an `Explanation`'s is.
struct SettingNote: View {
    let explanation: ExplanationText?
    let note: (any AppText)?
    var style: HierarchicalShapeStyle = .secondary

    var body: some View {
        if let note {
            Text(note).font(.footnote).foregroundStyle(style)
        } else if let explanation {
            Explanation(explanation, style: style)
        }
    }
}

/// That the page's last change is still waiting to upload (`text`, by default `SettingsTexts.saveWaiting`; data/outbox), in a section of
/// its own at the top as the shared pages put it; nothing while none is.
struct SaveWaitingSection: View {
    let waiting: Bool
    var text: any AppText = SettingsTexts.shared.saveWaiting

    var body: some View {
        if waiting {
            Section {
                Text(text).foregroundStyle(.secondary)
            }
        }
    }
}

/// The units' choices for a picker of `UnitSystem` (Settings' units, the manual entry form's): Metric, then Imperial, each tagged with
/// its system.
struct UnitSystemChoices: View {
    var body: some View {
        Text(.unitsMetric).tag(UnitSystem.Metric)
        Text(.unitsImperial).tag(UnitSystem.Imperial)
    }
}

/// The signed-in account at the top of Settings and of Account: the avatar, the display name (or handle) over the `@handle`, and any
/// line under them (Settings' "sign in again").
struct AccountHeader: View {
    let avatar: String?
    let name: String
    let handle: String
    var summary: (any AppText)?

    var body: some View {
        HStack(spacing: 12) {
            Avatar(url: avatar, name: name, size: 48)
            VStack(alignment: .leading, spacing: 2) {
                Text(LabelText.shared.name(name: name)).font(.headline)
                if let line = LabelText.shared.handleLine(handle: handle) {
                    Text(line).font(.subheadline).foregroundStyle(.secondary)
                }
                if let summary {
                    Text(summary).font(.footnote).foregroundStyle(.secondary)
                }
            }
        }
    }
}
