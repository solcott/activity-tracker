import SwiftUI

/// Pause goals (goals/goal-pauses), drawn from the states `GoalPausesPresenter` publishes as the shared `GoalPausesUi` lays it out: the
/// athlete's goals that can pause, each with a checkbox, the optional Until date and a note; Pause sits in `SaveBar`, naming how many and
/// until when, at the bottom. What it says is Kotlin's (`GoalPausesState`).
struct GoalPausesView: View {
    let state: GoalPausesState
    @State private var note: TextFieldModel

    init(state: GoalPausesState) {
        self.state = state
        _note = State(initialValue: TextFieldModel(state.note, rules: TextFieldRules(maxLength: 300)))
    }

    var body: some View {
        ContentStateView(state.content, as: GoalPauseList.self, errorKind: .LoadGoals, retry: { send(GoalPausesEvent.Retry.shared) }) {
            _ in
            form
                .safeAreaInset(edge: .bottom, spacing: 0) {
                    SaveBar(
                        title: Text(state.pauseLabel), line: Text(state.untilSummary), saveLabel: state.saveLabel,
                        enabled: state.canPause, busy: state.saving
                    ) { send(GoalPausesEvent.Pause.shared) }
                }
        }
        .pageTitle(Text(state.title), back: { send(GoalPausesEvent.Back.shared) })
    }

    private var form: some View {
        Form {
            RefreshStatusView(state: state.content, errorKind: .LoadGoals) { send(GoalPausesEvent.Retry.shared) }
            FormErrorSection(state.error)
            Section {
                ForEach(state.goals, id: \.uri.value) { goal in
                    let available = state.isAvailable(goal: goal)
                    AppCheckRow(checked: state.isChosen(goal: goal)) {
                        send(GoalPausesEvent.Toggle(uri: goal.uri.value))
                    } label: {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(state.name(goal: goal)).foregroundStyle(available ? Color(.label) : Color(.secondaryLabel))
                            if let help = state.help(goal: goal) {
                                Text(help).font(.subheadline).foregroundStyle(.secondary)
                            }
                        }
                    }
                    .disabled(!available)
                }
            } header: {
                SectionHeader(Text(.goalPauseWhich))
            } footer: {
                Text(state.explanation)
            }
            Section {
                OptionalDayRow(
                    label: .goalUntil, shown: state.untilShown, day: state.until, chooseLabel: .goalChooseDate, clearLabel: .goalClearDate,
                    pick: { send(GoalPausesEvent.UntilChanged(until: $0)) }, clear: { send(GoalPausesEvent.UntilChanged(until: nil)) },
                    future: true)
                AppTextField(label: .goalPauseNoteLabel, model: note, state: state.note, layout: .multiline)
            }
        }
        .disabled(state.saving)
    }

    private func send(_ event: any GoalPausesEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Pause goals") {
        SamplePages(Samples.goalPauses.merging(Samples.goalPausesVariants) { a, _ in a }) { state in
            NavigationStack { GoalPausesView(state: state) }
        }
    }
#endif
