import SwiftUI

/// Settings → Clubs (clubs/club-feed, clubs/club-stats), drawn from the states `ClubsSettingsPresenter` publishes: the default new
/// activities start from and whether club stats list the athlete at all, each with its line and More, then a strip per club the athlete
/// is in, naming both choices and opening to its Feed and Stats switches, and what turning one off does. The words, and when each switch
/// can be changed, are Kotlin's (`ClubsSettingsTexts`, `ClubsSettingsState`), shared with the Compose page.
struct ClubsSettingsView: View {
    let state: ClubsSettingsState
    /// The club whose strip is open, by DID.
    @State private var open: String?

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
            SaveWaitingSection(waiting: state.saveWaiting)
            Section {
                SettingSwitchRow(
                    title: Text(texts.defaultTitle), isOn: state.defaultSwitchOn, enabled: state.canChangeDefault,
                    explanation: texts.defaultExplanation, note: texts.status(state: state)
                ) { send(ClubsSettingsEvent.ShowByDefaultChanged(show: $0)) }
                SettingSwitchRow(
                    title: Text(texts.statsTitle), isOn: state.listedInStats != false, enabled: state.canChangeStatsDefault,
                    explanation: texts.statsExplanation, note: nil
                ) { send(ClubsSettingsEvent.ListedInStatsChanged(listed: $0)) }
            }
            if clubs.isEmpty {
                EmptyMessage(texts.noClubs).listStatusRow()
            } else {
                Section {
                    ForEach(clubs, id: \.did) { club in
                        strip(club)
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

    /// One club: its name over both choices, opening to its Feed switch and its Stats switch, dimmed with why while stats list no one,
    /// and, for a club that shows its members, Show me to non-members.
    private func strip(_ club: ClubFeedChoiceRow) -> some View {
        let texts = ClubsSettingsTexts.shared
        return DisclosureGroup(isExpanded: .strip(club.did, of: $open)) {
            Toggle(
                isOn: Binding(get: { club.shown }, set: { send(ClubsSettingsEvent.ClubShownChanged(club: club.did, show: $0)) })
            ) {
                Text(texts.feedSwitch)
            }
            // The accent, as the defaults' switches above (SettingSwitchRow).
            .tint(.accentColor)
            .disabled(!state.canChangeClubs)
            Toggle(
                isOn: Binding(
                    get: { state.listedIn(row: club) }, set: { send(ClubsSettingsEvent.ClubListedChanged(club: club.did, listed: $0)) })
            ) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(texts.statsSwitch)
                    if state.listedInStats == false {
                        Text(texts.statsOffEverywhere).font(.footnote).foregroundStyle(.secondary)
                    }
                }
            }
            .tint(.accentColor)
            .disabled(!state.canChangeClubStats)
            // Only for a club that shows its members.
            if state.offersNonMembers(row: club) {
                Toggle(
                    isOn: Binding(
                        get: { club.toNonMembers }, set: { send(ClubsSettingsEvent.ClubNonMembersChanged(club: club.did, shown: $0)) })
                ) {
                    Text(texts.nonMembersSwitch)
                }
                .tint(.accentColor)
                .disabled(!state.canChangeClubs)
            }
            CalendarFeedRows(feeds: state.calendarFeeds, club: club.did)
        } label: {
            // The club's avatar leads its strip, as it leads the club's row on Clubs (redesign-club-management D7).
            HStack(spacing: 12) {
                if let basic = club.club {
                    ClubAvatar(club: basic)
                }
                StripLabel(Text(verbatim: club.name), summary: Text(texts.clubSummary(state: state, row: club)))
            }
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
