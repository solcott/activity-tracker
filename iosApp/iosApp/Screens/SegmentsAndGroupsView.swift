import SwiftUI

/// Segment matching with its leaderboard choices, then activity grouping, each with what it shares and why (ui/settings-layout),
/// drawn from the states `SegmentsAndGroupsPresenter` publishes. When each choice is offered and can be changed, which grouping
/// choice shows as chosen, the choices themselves and the notes under them are Kotlin's, shared with the Compose page.
struct SegmentsAndGroupsView: View {
    let state: SegmentsAndGroupsState
    @State private var groupsOpen = false
    /// The Segments section's one More (ui/card-pages).
    @State private var segmentsMore = ExplanationGroup()

    var body: some View {
        let texts = SettingsTexts.shared
        let note = texts.segmentsStatus(state: state)
        Form {
            SaveWaitingSection(waiting: state.saveWaiting)
            Section {
                SettingSwitchRow(
                    title: Text(.settingsSegmentsMatching), isOn: state.segmentMatching == true, enabled: state.canChangeMatching,
                    explanation: texts.matchingExplanation, note: note
                ) { state.eventSink(SegmentsAndGroupsEvent.SegmentMatchingChanged(on: $0)) }
                if state.offersLeaderboards {
                    SettingSwitchRow(
                        title: Text(.settingsSegmentsLeaderboards), isOn: state.showOnLeaderboards == true,
                        enabled: state.canChangeLeaderboards, explanation: texts.leaderboardsExplanation, note: nil
                    ) { state.eventSink(SegmentsAndGroupsEvent.LeaderboardsChanged(shown: $0)) }
                }
                if state.offersBracketBoards {
                    SettingSwitchRow(
                        title: Text(.settingsSegmentsBrackets), isOn: state.bracketBoards == true, enabled: state.canChangeBracketBoards,
                        explanation: texts.bracketsExplanation, note: nil
                    ) { state.eventSink(SegmentsAndGroupsEvent.BracketBoardsChanged(on: $0)) }
                }
                ExplanationGroupMore(
                    group: segmentsMore,
                    shown: [
                        note == nil ? texts.matchingExplanation : nil,
                        state.offersLeaderboards ? texts.leaderboardsExplanation : nil,
                        state.offersBracketBoards ? texts.bracketsExplanation : nil,
                    ])
            } header: {
                SectionHeader(Text(.settingsSegmentsHeading))
            }
            .environment(\.explanationGroup, segmentsMore)
            Section {
                groups
                SettingNote(explanation: texts.groupsExplanation, note: texts.groupsStatus(state: state))
            }
            FormErrorSection(state.error)
        }
        .pageTitle(Text(.settingsSegmentsAndGroups))
    }

    /// Off, people the athlete follows or who follow them, or anyone: a strip opening to Kotlin's options, each with what it means.
    private var groups: some View {
        let options = SettingsTexts.shared.groupOptions(state: state)
        let shown = state.groupOptions.elements(as: GroupOption.self).first { $0.choice == state.shownGroupChoice }
        return ChoiceStripRow(
            title: Text(.settingsGroupsHeading), summary: shown.map { Text($0.label) } ?? Text(verbatim: ""), options: options,
            selected: state.shownGroupKey, enabled: state.canChangeGroups, isOpen: $groupsOpen
        ) { key in
            // Kotlin lists the choice options in the grouping options' order.
            let groupOptions = state.groupOptions.elements(as: GroupOption.self)
            if let index = options.firstIndex(where: { $0.key == key }), index < groupOptions.count {
                state.eventSink(SegmentsAndGroupsEvent.GroupActivitiesChanged(choice: groupOptions[index].choice))
            }
        }
    }
}

#if DEBUG
    #Preview("Segments & groups") {
        SamplePages(Samples.segmentsAndGroups) { state in NavigationStack { SegmentsAndGroupsView(state: state) } }
    }

    #Preview("Segments & groups beside the list", traits: .landscapeLeft) {
        if let settings = Samples.settings["loaded"], let segmentsAndGroups = Samples.segmentsAndGroups["loaded"] {
            NavigationStack {
                SettingsColumns(
                    list: {
                        SettingsView(state: settings)
                            .environment(\.settingsLayout, .beside(SettingsRows.segmentsAndGroups))
                    },
                    page: SegmentsAndGroupsView(state: segmentsAndGroups).environment(\.inPane, true))
            }
        }
    }
#endif
