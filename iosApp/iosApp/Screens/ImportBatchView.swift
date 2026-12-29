import SwiftUI

/// One batch import's activities (feed/import-cards), drawn from the states `ImportBatchPresenter` publishes, a page at a time: each
/// activity as an item on the open page (`openPage`), split from the next by the grey band, the first of each month headed by it, newest started first, with a failed like at
/// the top, under the batch's month grid, whose tapped range narrows the list. Its title, its months and every card's text are Kotlin's (`ImportBatchTexts`, `ActivityCardContent`), shared with the
/// Compose page. Pushed over the shared feed from an import card; the author line opens nothing, since the whole page is theirs.
struct ImportBatchView: View {
    let state: ImportBatchState
    @Environment(\.clock) private var clock

    var body: some View {
        PagedList(
            state.activities, of: ActivityView.self, errorKind: .LoadImportBatch, id: { $0.uri.value },
            sections: sections, open: true, retry: { send(ImportBatchEvent.Retry.shared) },
            loadMore: { send(ImportBatchEvent.LoadMore.shared) }
        ) {
            // Why the last like failed, over the activities, which stay.
            ListErrorRow(state.error)
            // The same month grid as while importing, read-only: two taps narrow the list, the chip or Show all clears it.
            if let month = ImportBatchTexts.shared.gridMonth(state: state) {
                MonthGridView(
                    title: MonthGrid.shared.title(month: month),
                    cells: ImportBatchTexts.shared.cells(state: state).elements(as: GridCell.self),
                    tapped: { send(ImportBatchEvent.DayTapped(day: $0)) },
                    previous: ImportBatchTexts.shared.step(state: state, forward: false).map { step in
                        { send(ImportBatchEvent.MonthShown(month: step)) }
                    },
                    next: ImportBatchTexts.shared.step(state: state, forward: true).map { step in
                        { send(ImportBatchEvent.MonthShown(month: step)) }
                    },
                    showsDiamond: false
                )
                .openRow(top: 16)
            }
            if let range = state.pick.range {
                RangeChipRow(range: range, shown: ImportBatchTexts.shared.shownCount(state: state)) {
                    send(ImportBatchEvent.RangeCleared.shared)
                }
                .openRow(top: 12)
            }
        } row: { activity in
            card(activity)
        } empty: {
            EmptyMessage(.importBatchEmpty)
        }
        .pageTitle(Text(ImportBatchTexts.shared.title(state: state)))
    }

    /// An item each, the month's heading over its first.
    private func sections(_ activities: [ActivityView]) -> [PagedSection<ActivityView>] {
        let shown = ImportBatchTexts.shared.inRange(activities: activities, range: state.pick.range)
        return ImportBatchTexts.shared.months(activities: shown, zone: clock.kotlinZone).flatMap { month in
            month.activities.elements(as: ActivityView.self).enumerated().map { index, activity in
                var section = PagedSection(
                    id: activity.uri.value, title: index == 0 ? clock.text(month.heading) : nil, top: PageRhythm.sectionGap,
                    items: [activity])
                section.isItem = true
                return section
            }
        }
    }

    private func card(_ activity: ActivityView) -> some View {
        ActivityCardView(
            activity: activity,
            viewerDid: state.viewerDid,
            revealed: state.revealed,
            authorClickable: false,
            // An import batch's cards offer no Like (ui/card-pages).
            showsActions: false
        ) { send(ImportBatchEvent.Activity(event: $0)) }
    }

    private func send(_ event: any ImportBatchEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Import batch") {
        SamplePages(Samples.importBatch) { state in NavigationStack { ImportBatchView(state: state) } }
            .environment(\.clock, Samples.clock)
    }

    #Preview("Three months, a range and a failed like") {
        SamplePages(Samples.importBatchVariants) { state in NavigationStack { ImportBatchView(state: state) } }
            .environment(\.clock, Samples.clock)
    }
#endif
