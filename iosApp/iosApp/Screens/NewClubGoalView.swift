import SwiftUI

/// The new club goal form, and Change (goals/club-goals), drawn from the states `NewClubGoalPresenter` publishes as the shared
/// `NewClubGoalUi` lays it out: the club, the goal's name, sport, measure, target and span with what the club did in the two spans as
/// long before it, then who will see it. Add goal (or Save)
/// sits in `SaveBar` at the bottom; leaving with something entered asks first (`unsavedEditor`). A goal whose span has passed says it
/// can't be changed and offers no Save. What it offers and says is Kotlin's (`NewClubGoalState`'s getters, `ClubGoalTexts`).
struct NewClubGoalView: View {
    let state: NewClubGoalState

    @State private var name: TextFieldModel
    @State private var target: TextFieldModel

    init(state: NewClubGoalState) {
        self.state = state
        _name = State(initialValue: TextFieldModel(state.name))
        // Tenths too, which Change shows for a target set in the other units (6,213.7 mi), so not digits only.
        _target = State(initialValue: TextFieldModel(state.target, rules: TextFieldRules(maxLength: 7)))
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
                    options: TextFieldOptions(keyboard: .decimalPad))
                OptionalDayRow(goal: .goalStartLabel, shown: state.startShown, day: state.start) {
                    send(NewClubGoalEvent.StartChanged(date: $0))
                }
                OptionalDayRow(goal: .goalEndLabel, shown: state.endShown, day: state.end) {
                    send(NewClubGoalEvent.EndChanged(date: $0))
                }
                // What the club did in spans as long as this one, to judge the target by, as the shared form shows it under the dates.
                if let recent = state.recentLine {
                    Text(recent).foregroundStyle(.secondary)
                }
            } footer: {
                // Who will see it closes the form, as the shared form puts it under the card. No header: the first row names the measure.
                if let whoSees = state.whoSees { Text(whoSees) }
            }
            .disabled(!editable)
        }
    }

    private var editable: Bool { !state.saving && !state.isEnded }

    /// One sport as a chip; nil is every club sport.
    private func sportChip(_ sport: String?) -> some View {
        let chosen = state.isSportChosen(sport: sport)
        return AppChip(filled: chosen) {
            send(NewClubGoalEvent.SportChosen(sport: sport))
        } label: {
            Text(state.sportName(sport: sport))
        }
        .accessibilityAddTraits(chosen ? .isSelected : [])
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
