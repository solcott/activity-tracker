import SwiftUI

/// The Clubs tab (clubs/club-page), drawn from the states `ClubsHomePresenter` publishes: the athlete's clubs as rows (avatar, name,
/// sports and place, member count, and their role as a small badge), or one line on what clubs are when they have none. What each row
/// says is Kotlin's (`ClubTexts`), shared with the Compose tab.
struct ClubsHomeView: View {
    let state: ClubsHomeState

    var body: some View {
        // The clubs are read from the state's typed `clubs`, never from the content's erased value.
        ContentStateView(state.content, errorKind: .LoadClubs, retry: { send(ClubsHomeEvent.Retry.shared) }) {
            list(state.clubs.elements(as: ClubViewBasic.self))
        }
        .pageTitle(Text(.clubsTitle))
    }

    private func list(_ clubs: [ClubViewBasic]) -> some View {
        List {
            RefreshStatusView(state: state.content, errorKind: .LoadClubs) { send(ClubsHomeEvent.Retry.shared) }
                .listStatusRow()
            if clubs.isEmpty {
                EmptyMessage(.clubsEmpty).listStatusRow()
            } else {
                Section {
                    ForEach(clubs, id: \.did.value) { club in ClubRow(club: club) { send(ClubsHomeEvent.Open(club: club.did.value)) } }
                } header: {
                    Text(.clubsYours)
                }
            }
        }
        .listStyle(.insetGrouped)
    }

    private func send(_ event: any ClubsHomeEvent) {
        state.eventSink(event)
    }
}

/// A club in a list: its avatar, name, sports and place, member count and the viewer's role badge, opening the club when tapped.
struct ClubRow: View {
    let club: ClubViewBasic
    let open: () -> Void

    var body: some View {
        let texts = ClubTexts.shared
        AppItemRow(
            Text(club.displayName),
            lines: [texts.summary(club: club).map { Text($0) }, Text(texts.members(club: club))].compactMap { $0 },
            opens: open
        ) {
            Avatar(url: club.avatar, name: club.displayName, size: 44)
        }
        .overlay(alignment: .trailing) {
            if let role = texts.role(club: club) {
                MarkBadge(text: role).padding(.trailing, 20)
            }
        }
    }
}

#if DEBUG
    #Preview("Clubs") {
        SamplePages(Samples.clubsHome) { state in NavigationStack { ClubsHomeView(state: state) } }
    }
#endif
