import SwiftUI

/// The new club goal form, and Change (goals/club-goals), drawn from the states `NewClubGoalPresenter` publishes as the shared
/// `NewClubGoalUi` lays it out: the club, the goal's name, sport, measure, target and span, then who will see it. Add goal (or Save)
/// sits in `SaveBar` at the bottom; leaving with something entered asks first (`unsavedEditor`). A goal whose span has passed says it
/// can't be changed and offers no Save. What it offers and says is Kotlin's (`NewClubGoalState`'s getters, `ClubGoalTexts`).
struct NewClubGoalView: View {
    let state: NewClubGoalState

    @State private var name: TextFieldModel
    @State private var target: TextFieldModel

    init(state: NewClubGoalState) {
        self.state = state
        _name = State(initialValue: TextFieldModel(state.name))
        _target = State(initialValue: TextFieldModel(state.target, rules: TextFieldRules(digitsOnly: true, maxLength: 7)))
    }

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadGoal, retry: { send(NewClubGoalEvent.Retry.shared) }) {
            form
                .safeAreaInset(edge: .bottom, spacing: 0) {
                    if !state.isEnded {
                        SaveBar(
                            title: Text(state.changesTitle), line: Text(state.changesLine), saveLabel: state.saveLabel,
                            enabled: state.canSave, busy: state.saving
                        ) { send(NewClubGoalEvent.Save.shared) }
                    }
                }
        }
        .unsavedEditor(title: Text(state.title), form: state)
    }

    private var form: some View {
        Form {
            FormErrorSection(state.error)
            if state.needsClubSignIn {
                ClubSignInRows(signingIn: state.signingIn) { send(NewClubGoalEvent.SignInAsClub.shared) }
            }
            if state.isEnded {
                Section { Text(state.endedLine).foregroundStyle(.secondary) }
            }
            Section {
                if let club = state.clubName {
                    LabeledContent {
                        Text(club)
                    } label: {
                        Text(.clubGoalClubLabel)
                    }
                }
                AppTextField(label: .clubGoalNameLabel, model: name, state: state.name, layout: .row)
            } footer: {
                if let whoSees = state.whoSees { Text(whoSees) }
            }
            .disabled(!editable)
            Section {
                FlowRow {
                    sportChip(nil)
                    ForEach(state.clubSports.elements(as: String.self), id: \.self) { sportChip($0) }
                }
                .padding(.vertical, 4)
            } header: {
                SectionHeader(Text(.clubGoalSportLabel))
            }
            .disabled(!editable)
            Section {
                // Four measures don't fit an iPhone's segmented picker, so the choice is a menu row.
                AppPickerRow(
                    name: String(localized: .goalMeasureLabel),
                    selection: Binding(get: { state.measure }, set: { send(NewClubGoalEvent.MeasureChosen(measure: $0)) }),
                    options: state.measures.elements(as: String.self),
                    optionLabel: { AppStrings.string(state.measureName(measure: $0)) }
                ) {
                    Text(.goalMeasureLabel)
                }
                AppTextField(
                    label: state.targetLabel, model: target, state: state.target, layout: .row,
                    options: TextFieldOptions(keyboard: .numberPad))
                dayRow(.goalStartLabel, shown: state.startShown, day: state.start) { send(NewClubGoalEvent.StartChanged(date: $0)) }
                dayRow(.goalEndLabel, shown: state.endShown, day: state.end) { send(NewClubGoalEvent.EndChanged(date: $0)) }
            } header: {
                SectionHeader(Text(.goalMeasureLabel))
            }
            .disabled(!editable)
        }
    }

    private var editable: Bool { !state.saving && !state.isEnded }

    /// One sport as a chip; nil is every club sport.
    private func sportChip(_ sport: String?) -> some View {
        let chosen = state.isSportChosen(sport: sport)
        return Button {
            send(NewClubGoalEvent.SportChosen(sport: sport))
        } label: {
            Text(state.sportName(sport: sport))
                .font(.subheadline)
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .foregroundStyle(chosen ? Color(.onAccent) : Color(.label))
                .background(chosen ? Color.accentColor : Color(.tertiarySystemFill), in: Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(chosen ? .isSelected : [])
    }

    private func dayRow(
        _ label: LocalizedStringResource, shown: (any AppText)?, day: KotlinLocalDate?, pick: @escaping (KotlinLocalDate?) -> Void
    ) -> some View {
        OptionalDayRow(
            label: label, shown: shown, day: day, chooseLabel: .goalChooseDate, clearLabel: .goalClearDate, pick: { pick($0) },
            clear: { pick(nil) }, future: true)
    }

    private func send(_ event: any NewClubGoalEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("New club goal") {
        SamplePages(Samples.newClubGoal.merging(Samples.newClubGoalVariants) { a, _ in a }) { state in
            NavigationStack { NewClubGoalView(state: state) }
        }
    }
#endif
