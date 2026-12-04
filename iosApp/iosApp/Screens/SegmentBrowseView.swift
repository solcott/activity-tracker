import SwiftUI

/// Trails & roads (segments/segment-browse), drawn from the states `SegmentBrowsePresenter` publishes: the search box, This area and
/// Everywhere while a name is searched over the map's area, the trails, roads and segments on the native map (`SegmentsMapView`), the
/// list's heading with the Sport and Surface or Snow menu chips, the selected row's pinned card, and the list: the area's rows nearest
/// first (a trail or road, or a segment group on none), or the name results page by page, or why there is nothing to list yet. On a
/// phone the map is over the list; on a wider window the list is in a pane beside the map, as the shared page lays them out. A run tapped
/// on the map is marked in the list and scrolled to. What it lists and says is Kotlin's (`SegmentBrowseTexts`, `MapBrowseState.listShows`), shared with the
/// Compose page. It has no bar of its own: the Search tab shows it in Trails & roads mode, under its mode choice.
struct SegmentBrowseView: View {
    let state: SegmentBrowseState
    /// Where the map was left, kept by the Search page so switching modes and back reopens it there.
    let memory: SegmentsMapMemory
    @State private var query: TextFieldModel
    @Environment(\.stats) private var stats

    init(state: SegmentBrowseState, memory: SegmentsMapMemory) {
        self.state = state
        self.memory = memory
        _query = State(initialValue: TextFieldModel(state.browse.query))
    }

    var body: some View {
        MapBrowseLayout {
            MapBrowseHeader(browse: state.browse, query: query, searchLabel: SegmentBrowseTexts.shared.searchLabel)
        } heading: {
            MapBrowseHeading(heading: state.heading) {
                chipMenu(
                    state.sportChips, filter: SegmentBrowseTexts.shared.sportFilter, label: state.sportChipLabel,
                    filled: state.sportChipNarrows)
                let second = state.secondChips
                if second.size > 0, let label = state.secondChipLabel,
                    let filter = SegmentBrowseTexts.shared.secondFilter(row: state.secondRow)
                {
                    chipMenu(second, filter: filter, label: label, filled: state.secondRowNarrows)
                }
            }
        } selection: {
            MapBrowseSelection(
                selection: state.selection(units: stats.units),
                clear: { state.browse.eventSink(state.browse.clearSelectionEvent) },
                open: { if let open = state.openSelectedEvent { send(open) } })
        } map: {
            MapBrowseMap(browse: state.browse, memory: memory)
        } list: {
            MapBrowseList(browse: state.browse, message: { SegmentBrowseTexts.shared.message(list: $0) }) {
                names
            } area: {
                area
            }
        }
        .answersLocationAsk(state.browse)
    }

    /// A row of Kotlin's `BrowseChip`s as one menu chip: the sport, or the row under it (the surface or the kind of snow), saying the
    /// filter's name at its first choice and the choice after (`label`, Kotlin's), filled while it narrows the list.
    private func chipMenu(_ list: any KotlinCollection, filter: any AppText, label: any AppText, filled: Bool) -> some View {
        let chips = list.elements(as: (any BrowseChip).self)
        return AppMenuChip(
            AppStrings.string(filter), shown: AppStrings.string(label), filled: filled,
            selection: .chosenIndex(in: chips, isChosen: { state.isChosen(chip: $0) }) { send($0.event) },
            options: Array(chips.indices),
            optionLabel: { AppStrings.string(chips[$0].label) })
    }

    private var area: some View {
        MapBrowseAreaList(
            area: state.area, errorKind: .LoadAreaSegments, items: state.areaRows, id: \.row.key.value,
            capped: state.areaCapped ? SegmentBrowseTexts.shared.capped : nil, none: SegmentBrowseTexts.shared.noneHere, retry: retry
        ) { run in
            row(
                run.row, line: SegmentBrowseTexts.shared.line(run: run, units: stats.units),
                away: SegmentBrowseTexts.shared.awayParts(metersAway: run.metersAway, units: stats.units))
        }
    }

    private var names: some View {
        MapBrowseNames(
            browse: state.browse, results: state.results, errorKind: .SearchSegments, id: { (result: any BrowseRow) in result.key.value },
            noResults: SegmentBrowseTexts.shared.noResults(state: state), retry: retry,
            loadMore: { send(SegmentBrowseEvent.LoadMore.shared) }
        ) { result in
            row(result, line: SegmentBrowseTexts.shared.details(row: result, units: stats.units), away: nil)
        }
    }

    /// A row as a place row: a trail or road (its Trail page opens), or a segment group on none (its segment opens), with its swatch,
    /// name, the line of what it is and how far `away` an area row is. A tap selects it, showing its line on the map and pinning its
    /// card, and a tap on the selected one opens it (Kotlin decides which); the selected one is marked.
    private func row(_ row: any BrowseRow, line: any AppText, away: ValueParts?) -> some View {
        let selected = state.isSelected(row: row)
        return PlaceRow(
            mark: .rating(row.rating), name: Text(SegmentBrowseTexts.shared.name(row: row)), line: Text(line), value: away,
            opens: { send(state.tapRowEvent(row: row)) }
        )
        .mapBrowseRow(selected: selected)
    }

    private func retry() {
        send(SegmentBrowseEvent.Retry.shared)
    }

    private func send(_ event: any SegmentBrowseEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Trails & roads") {
        SamplePages(Samples.segmentBrowse) { state in SegmentBrowseView(state: state, memory: SegmentsMapMemory()) }
    }

    #Preview("Trails & roads on an iPad", traits: .landscapeLeft) {
        if let segmentBrowse = Samples.segmentBrowse["selectedTrail"] {
            SegmentBrowseView(state: segmentBrowse, memory: SegmentsMapMemory())
        }
    }
#endif
