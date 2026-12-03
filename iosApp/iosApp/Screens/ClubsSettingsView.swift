import SwiftUI

/// Settings → Clubs (clubs/club-feed), drawn from the states `ClubsSettingsPresenter` publishes: the default new activities start from,
/// with its line and More, then a switch per club the athlete is in and what turning one off does. The words, and when each switch can
/// be changed, are Kotlin's (`ClubsSettingsTexts`, `ClubsSettingsState`), shared with the Compose page.
struct ClubsSettingsView: View {
    let state: ClubsSettingsState

    var body: some View {
        // The clubs are read from `rows`, never from the content's erased value, which an empty list can't be read through.
        ContentStateView(state.clubs, errorKind: .LoadClubs, retry: { send(ClubsSettingsEvent.Retry.shared) }) {
            form(state.rows.elements(as: ClubFeedChoiceRow.self))
        }
        .pageTitle(Text(ClubsSettingsTexts.shared.title))
    }

    private func form(_ clubs: [ClubFeedChoiceRow]) -> some View {
        let texts = ClubsSettingsTexts.shared
        return Form {
            RefreshStatusView(state: state.clubs, errorKind: .LoadClubs) { send(ClubsSettingsEvent.Retry.shared) }
                .listStatusRow()
            Section {
                SettingSwitchRow(
                    title: Text(texts.defaultTitle), isOn: state.showByDefault != false, enabled: state.canChangeDefault,
                    explanation: texts.defaultExplanation, note: texts.status(state: state)
                ) { send(ClubsSettingsEvent.ShowByDefaultChanged(show: $0)) }
            }
            if clubs.isEmpty {
                EmptyMessage(texts.noClubs).listStatusRow()
            } else {
                Section {
                    ForEach(clubs, id: \.did) { club in
                        Toggle(
                            isOn: Binding(
                                get: { club.shown }, set: { send(ClubsSettingsEvent.ClubShownChanged(club: club.did, show: $0)) })
                        ) {
                            Text(verbatim: club.name)
                        }
                        // The accent, as the default's switch above (SettingSwitchRow).
                        .tint(.accentColor)
                        .disabled(!state.canChangeClubs)
                    }
                } header: {
                    SectionHeader(Text(texts.clubsHeading))
                } footer: {
                    Text(texts.clubsNote)
                }
            }
            FormErrorSection(state.error)
        }
    }

    private func send(_ event: any ClubsSettingsEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Clubs settings") {
        SamplePages(Samples.clubsSettings) { state in NavigationStack { ClubsSettingsView(state: state) } }
    }

    #Preview("Clubs settings, beyond loading") {
        SamplePages(Samples.clubsSettingsVariants) { state in NavigationStack { ClubsSettingsView(state: state) } }
    }
#endif
