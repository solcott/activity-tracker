import SwiftUI

/// A race's board (segments/race-boards, design 2A), drawn from the states `RaceBoardPresenter` publishes as the segment leaderboard is
/// (`SegmentLeaderboardView`), a page at a time: the type, Following and the age, weight and gender brackets as one row of menus pinned
/// under the bar; for a viewer with a finish who isn't shown, the notice "You're not on the results" naming their time with Show me (or
/// the sign-in-again note over it); each racer's rank, avatar and name, the day and the time, opening their activity; the muted footnote
/// after them; and the viewer's own place pinned at the bottom with their gap to first while it isn't among the rows loaded. Every word
/// and condition is Kotlin's (`RaceTexts`, `RaceBoardState`, `RaceBoardFilterFields`).
struct RaceBoardView: View {
    let state: RaceBoardState
    @Environment(\.stats) private var stats

    var body: some View {
        let filters = state.filters
        PagedList(
            state.entries, of: RaceEntry.self, errorKind: .LoadRaceBoard, id: { $0.athlete.did.value }, open: true,
            retry: { send(RaceBoardEvent.Retry.shared) }, loadMore: { send(RaceBoardEvent.LoadMore.shared) }
        ) {
            notice
        } row: { entry in
            if let leader = state.leader, leader.athlete.did.value == entry.athlete.did.value {
                WinnerBand(leader: leader) { send(RaceBoardEvent.OpenActivity(uri: entry.finish.activity)) }
            } else {
                RankRow(
                    rank: state.rank(entry: entry), accented: state.accents(entry: entry), athlete: entry.athlete,
                    detail: state.rowDay(entry: entry), value: AppStrings.string(state.time(entry: entry)),
                    gap: state.rowGap(entry: entry), own: state.isOwn(entry: entry),
                    opens: { send(RaceBoardEvent.OpenActivity(uri: entry.finish.activity)) })
            }
        } after: {
            Text(RaceTexts.shared.footnote).font(.footnote).foregroundStyle(.secondary).openRow(top: 16, bottom: 16)
        } empty: {
            EmptyMessage(RaceTexts.shared.boardEmpty)
        }
        .boardChips(open: true) { RaceBoardMenus(fields: filters, units: stats.units) }
        .pinnedPlace(state.ownPlace != nil, open: true) {
            if let own = state.ownPlace, let finish = own.finish {
                OwnFinishRow(rank: own.rank ?? 0, finish: finish, day: state.ownDay, gap: state.gap) {
                    send(RaceBoardEvent.OpenActivity(uri: finish.activity))
                }
            }
        }
        .pageTitle(Text(state.title))
    }

    /// "You're not on the results", their time and that only racers who choose to be shown are listed, with Show me; the sign-in note over it
    /// while the session can't make the choice.
    @ViewBuilder private var notice: some View {
        // A one-day race's day, once, over the rows that leave it out.
        if let day = state.sharedDay {
            Text(day).font(.subheadline).foregroundStyle(.secondary).listStatusRow()
        }
        if state.showsMoved {
            OpenGroup(top: 8) {
                NoticeCard(title: RaceTexts.shared.moved, line: RaceTexts.shared.movedLine).openQuiet()
            }
        }
        if let line = state.noticeLine {
            OpenGroup(top: 8) {
                if let signIn = state.signInNotice {
                    SignInAgainNoticeRow(notice: signIn, alignment: .leading) { send(RaceBoardEvent.SignInAgain.shared) }.openQuiet()
                }
                NoticeCard(title: RaceTexts.shared.notShown, line: line) {
                    AppButton(RaceTexts.shared.showMeAction) { send(RaceBoardEvent.ShowMe.shared) }
                        .disabled(!state.canShowMe)
                }
                .openQuiet()
                if let error = state.error { ErrorMessage(error, layout: .row).openQuiet() }
            }
        }
    }

    private func send(_ event: any RaceBoardEvent) {
        state.eventSink(event)
    }
}

/// A race board's choices as menus in the caller's row (`RaceBoardFilterFields`), the segment board's without a date range: the type
/// while there are several to choose, the scope, then the age group, weight class (in `units`) and gender, each sent to the fields' sink.
struct RaceBoardMenus: View {
    let fields: RaceBoardFilterFields
    let units: UnitSystem

    var body: some View {
        if let type = fields.typeChoice {
            BoardMenu(type) { if let board = $0 { fields.eventSink(BoardFilterEvent.BoardChanged(board: board)) } }
        }
        BoardMenu(fields.scopeChoice) { if let scope = $0 { fields.eventSink(BoardFilterEvent.ScopeChanged(scope: scope)) } }
        BoardMenu(fields.ageGroupChoice) { fields.eventSink(BoardFilterEvent.AgeGroupChanged(ageGroup: $0)) }
        BoardMenu(fields.weightClassChoice(units: units)) { fields.eventSink(BoardFilterEvent.WeightClassChanged(weightClass: $0)) }
        BoardMenu(fields.genderChoice) { fields.eventSink(BoardFilterEvent.GenderChanged(gender: $0)) }
    }
}

#if DEBUG
    #Preview("Race board") {
        SamplePages(Samples.raceBoard.merging(Samples.raceBoardVariants) { a, _ in a }) { state in
            NavigationStack { RaceBoardView(state: state) }
        }
    }
#endif
