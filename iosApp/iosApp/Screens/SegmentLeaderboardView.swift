import SwiftUI

/// A segment's leaderboard (segments/segment-leaderboards), drawn from the states `SegmentLeaderboardPresenter` publishes, a page at a
/// time: the date range, the scope, the type and the age, weight and gender as one row of menus pinned under the bar, each entry with
/// its rank, athlete, day (with the Race mark after a race effort's) and time (on a ranked track its best lap over its session's laps, the board titled Best laps), opening the activity, the viewer's own marked, and the viewer's own place pinned at the bottom with
/// their gap to first when it isn't among those loaded. What each choice
/// offers and says, which ranks are accented and how an entry reads are Kotlin's (`SegmentBoardTexts`, `SegmentLeaderboardState`), shared
/// with the Compose page. It is pushed over the segment page; a new choice starts the board again under the row.
struct SegmentLeaderboardView: View {
    let state: SegmentLeaderboardState
    @Environment(\.stats) private var stats

    var body: some View {
        let filters = state.filters
        PagedList(
            state.entries, of: LeaderboardEntry.self, errorKind: .LoadLeaderboard, id: { $0.athlete.did.value }, open: true,
            retry: { send(SegmentLeaderboardEvent.Retry.shared) }, loadMore: { send(SegmentLeaderboardEvent.LoadMore.shared) }
        ) {
            EmptyView()
        } row: { entry in
            if let leader = state.leader, leader.athlete.did.value == entry.athlete.did.value {
                WinnerBand(leader: leader) { send(SegmentLeaderboardEvent.OpenActivity(uri: entry.effort.activity)) }
            } else {
                row(entry, gap: state.rowGap(entry: entry))
            }
        } empty: {
            EmptyMessage(.leaderboardEmpty)
        }
        .boardChips(resetting: SegmentBoardMenus.raceEffortsLead(filters), open: true) {
            SegmentBoardMenus(fields: filters, units: stats.units)
        }
        .pinnedPlace(state.viewerEntry != nil, open: true) {
            if let own = state.viewerEntry { row(own, note: state.gap) }
        }
        .pageTitle(Text(state.title))
    }

    private func row(_ entry: LeaderboardEntry, note: (any AppText)? = nil, gap: RowGap? = nil) -> some View {
        RankRow(
            rank: RankBoardTexts.shared.rank(rank: entry.rank), accented: state.accents(entry: entry), athlete: entry.athlete,
            detail: state.day(entry: entry), value: AppStrings.string(SegmentBoardTexts.shared.time(entry: entry)), gap: gap,
            badge: SegmentBoardTexts.shared.raceMark(entry: entry), own: state.isOwn(entry: entry),
            note: note,
            opens: { send(SegmentLeaderboardEvent.OpenActivity(uri: entry.effort.activity)) })
    }

    private func send(_ event: any SegmentLeaderboardEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Leaderboard") {
        SamplePages(Samples.segmentLeaderboard) { state in NavigationStack { SegmentLeaderboardView(state: state) } }
    }

    #Preview("Filtered, beyond loading") {
        SamplePages(Samples.segmentLeaderboardVariants) { state in NavigationStack { SegmentLeaderboardView(state: state) } }
    }

    #Preview("Filtered, in pounds") {
        if let segmentLeaderboardVariants = Samples.segmentLeaderboardVariants["filtered"] {
            NavigationStack { SegmentLeaderboardView(state: segmentLeaderboardVariants) }
                .environment(\.stats, Stats(units: .Imperial))
        }
    }
#endif
