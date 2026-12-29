import SwiftUI

/// Settings → AI use (profile/ai-preference), drawn from the states `AiUsePresenter` publishes: another app's account-wide preference as
/// a notice when there is one, the intro with More, the three choices as an inline picker (none checked while Advanced set the uses
/// apart), and an Advanced strip opening to an Allow / Don't allow segmented picker per use. The words, which choice shows as chosen and
/// when one can be changed are Kotlin's (`AiUseTexts`, `AiUseState`), shared with the Compose page.
struct AiUseView: View {
    let state: AiUseState
    @State private var advancedOpen = false

    var body: some View {
        ContentStateView(state.preferences, errorKind: .LoadAiUse, retry: { send(AiUseEvent.Retry.shared) }) {
            form
        }
        .pageTitle(Text(AiUseTexts.shared.title))
    }

    private var form: some View {
        let texts = AiUseTexts.shared
        return Form {
            RefreshStatusView(state: state.preferences, errorKind: .LoadAiUse) { send(AiUseEvent.Retry.shared) }
                .listStatusRow()
            if state.offersNotice, let line = texts.noticeLine(state: state) {
                Section {
                    NoticeCard(title: texts.noticeTitle, line: line, more: texts.noticeMore, framed: false)
                }
            }
            Section {
                // An empty key while the uses are mixed, so no row is checked.
                ChoiceList(
                    Text(texts.title), options: state.choices.elements(as: ChoiceOption.self), selected: state.chosenKey ?? "",
                    enabled: state.canChange
                ) { send(AiUseEvent.Chosen(key: $0)) }
            } header: {
                Explanation(texts.intro)
                    .textCase(nil)
            } footer: {
                if let status = texts.status(state: state) {
                    Text(status)
                }
            }
            Section {
                DisclosureGroup(isExpanded: $advancedOpen) {
                    let uses = state.uses.elements(as: AiUseOption.self)
                    ForEach(uses.indices, id: \.self) { index in
                        useRow(uses[index])
                    }
                } label: {
                    StripLabel(Text(texts.advanced), summary: texts.summary(preferences: state.shown).map { Text($0) })
                }
            }
            FormErrorSection(state.error)
        }
    }

    /// One use: its name, Allow or Don't allow (neither while it isn't said), and what it means.
    private func useRow(_ option: AiUseOption) -> some View {
        let segments = AiUseTexts.shared.segments.elements(as: ChoiceOption.self)
        let selected = state.segmentKey(option: option)
        return VStack(alignment: .leading, spacing: 8) {
            Text(option.title)
            Picker(
                selection: Binding(
                    get: { selected },
                    set: { send(AiUseEvent.UseChanged(use: option.use, allow: $0 == AiUseTexts.shared.ALLOW)) })
            ) {
                ForEach(segments, id: \.key) { Text($0.title).tag($0.key) }
            } label: {
                Text(option.title)
            }
            .segmentedChoice(chosen: segments.contains { $0.key == selected })
            .labelsHidden()
            .disabled(!state.canChange)
            Text(option.line).font(.footnote).foregroundStyle(.secondary)
        }
        .padding(.vertical, 4)
    }

    private func send(_ event: any AiUseEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("AI use") {
        SamplePages(Samples.aiUse) { state in NavigationStack { AiUseView(state: state) } }
    }

    #Preview("AI use, beyond loading") {
        SamplePages(Samples.aiUseVariants) { state in NavigationStack { AiUseView(state: state) } }
    }
#endif
