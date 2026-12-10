import SwiftUI

/// An activity's All data page (feed/activity-page-layout), pushed over the activity page on a phone: every figure in its groups, the
/// avg/max table, each table in full and a combined activity's sources, under its section bar, opening at the section it was
/// opened from. What it holds and every word are Kotlin's (`ActivityData`, `ActivityDataTexts`), as the shared page's are.
struct ActivityDataView: View {
    let state: ActivityDataState

    var body: some View {
        ContentStateView(state.content, as: ActivityData.self, errorKind: .LoadActivity, retry: retry) { data in
            ActivityDataList(data: data, openGear: { state.eventSink(ActivityDataEvent.OpenGear(uri: $0)) }) {
                RefreshStatusView(state: state.content, errorKind: .LoadActivity, retry: retry).listStatusRow()
            }
        }
        .pageTitle(Text(ActivityDataTexts.shared.title), subtitle: (state.content.data as? ActivityData)?.name.map { Text($0) })
    }

    private func retry() {
        state.eventSink(ActivityDataEvent.Retry.shared)
    }
}

/// All data as one inset grouped list under its section bar (`SectionBar`), which stays at the top from the first: the stats list, the avg/max table, each table in
/// full and the sources, scrolled to `data.start` when it opens. The All data page and a wide activity page's side pane both draw it;
/// the pane puts its own `header` (its title and close) over the bar.
struct ActivityDataList<Before: View, Header: View>: View {
    let data: ActivityData
    let openGear: (String) -> Void
    @ViewBuilder let before: () -> Before
    @ViewBuilder let header: () -> Header

    @Environment(\.stats) private var stats
    /// The sections with a row on screen, by key, so the bar names the first of them.
    @State private var visible: Set<String> = []
    /// The section last chosen from the bar, named until the reader scrolls themselves: a section near the end can't scroll to the top.
    @State private var chosen: Int?
    /// Whether rows have scrolled under the bar, which then shows its hairline.
    @State private var scrolled = false
    /// Whether it has scrolled to `data.start` yet.
    @State private var started = false

    init(
        data: ActivityData, openGear: @escaping (String) -> Void, @ViewBuilder before: @escaping () -> Before,
        @ViewBuilder header: @escaping () -> Header = { EmptyView() }
    ) {
        self.data = data
        self.openGear = openGear
        self.before = before
        self.header = header
    }

    var body: some View {
        let options = data.sections.elements(as: DataSectionOption.self)
        let selected = chosen ?? options.firstIndex { visible.contains(Self.key($0.section)) }
        ScrollViewReader { proxy in
            List {
                before()
                // Each section's key as its identity, which a list scrolls to (an id on a row inside a section it doesn't).
                ForEach(options, id: \.key) { option in
                    section(option)
                }
            }
            .listStyle(.insetGrouped)
            .onScrollPhaseChange { _, phase in
                if phase == .interacting { chosen = nil }
            }
            .onScrollGeometryChange(for: Bool.self) { geometry in
                geometry.contentOffset.y + geometry.contentInsets.top > 0
            } action: { _, now in
                scrolled = now
            }
            .safeAreaInset(edge: .top, spacing: 0) {
                VStack(spacing: 0) {
                    header()
                    SectionBar(labels: options.map(\.label), selected: selected, scrolledUnder: scrolled) { index in
                        chosen = index
                        withAnimation { proxy.scrollTo(Self.key(options[index].section), anchor: .top) }
                    }
                }
                .background(.bar)
            }
            // Opened at a section: scrolled there once the list has laid its rows out, tried again until the section's row is on
            // screen, since a list scrolls only to a row it has placed.
            .task(id: data.start) {
                guard let start = data.start else { return }
                for _ in 0..<Self.startTries where !started {
                    proxy.scrollTo(Self.key(start), anchor: .top)
                    try? await Task.sleep(for: .milliseconds(50))
                }
            }
            .onChange(of: visible) { _, seen in
                if let start = data.start, seen.contains(Self.key(start)) { started = true }
            }
        }
    }

    /// How many times it tries to scroll to `data.start`, a twentieth of a second apart: five seconds for a slow first layout.
    private static var startTries: Int { 100 }

    static func key(_ section: DataSection) -> String { "data/\(section.description)" }

    private func anchor(_ section: DataSection) -> PageAnchor {
        let key = Self.key(section)
        return PageAnchor(key: key) { seen in
            if seen { visible.insert(key) } else { visible.remove(key) }
        }
    }

    @ViewBuilder private func section(_ option: DataSectionOption) -> some View {
        let texts = ActivityDataTexts.shared
        switch option.section {
        case .Stats:
            // The section bar names the stats list, and each group names itself.
            StatsSections(groups: data.stats.elements(as: StatsGroup.self), anchor: anchor(.Stats), titled: false, openGear: openGear)
        case .AvgMax:
            AvgMaxSection(rows: data.avgMax.elements(as: AvgMaxRow.self), anchor: anchor(.AvgMax), titleInside: true)
        case .Sources:
            // Each section's name is its card's title: the section bar names the one in view, so a header over it would say it again.
            Section {
                CardTitleRow(Text(option.label)).anchored(anchor(.Sources))
                ForEach(Array(data.sources.elements(as: ChartSource.self).enumerated()), id: \.offset) { _, source in
                    AppListRow(Text(texts.sourceLabel(source: source)), summary: texts.sourceValue(source: source).map { Text($0) })
                }
            }
        default:
            // A table, in full: the laps, legs, lengths or sets.
            if let charts = data.charts,
                let detail = DetailSection.allCases.first(where: { DataSection.Companion.shared.of(section: $0) == option.section }),
                let table = StructureTableTexts.shared.of(section: detail, charts: charts, units: stats.units)
            {
                Section {
                    CardTitleRow(Text(option.label)).anchored(anchor(option.section))
                    LapTableView(table: table)
                }
            }
        }
    }
}

extension DataSectionOption {
    /// Its key in the All data list, which the section bar and an opening at it scroll to.
    var key: String { ActivityDataList<EmptyView, EmptyView>.key(section) }
}

/// A row a page's section bar scrolls to: its key as the row's id, and whether it is on screen, for the section the bar names.
struct PageAnchor {
    let key: String
    let seen: (Bool) -> Void
}

extension View {
    /// Marks the row `anchor` names, so the section bar can scroll to it and follow it; nothing for none. Apply it before a row's list modifiers
    /// (`listRowInsets`, `listRowBackground`): the list doesn't read those through the id.
    @ViewBuilder func anchored(_ anchor: PageAnchor?) -> some View {
        if let anchor {
            // A list that drops a row far off screen may not say it scrolled away, so leaving counts too.
            id(anchor.key)
                .onScrollVisibilityChange(threshold: 0.01) { anchor.seen($0) }
                .onDisappear { anchor.seen(false) }
        } else {
            self
        }
    }
}

/// A page's section bar (DESIGN.md "Section bar"), pinned under the bar: where the section in view is ("Section 2 of 9") over its name,
/// and Sections, opening a menu of every section with the one in view checked; choosing one runs `select` with its index. A hairline
/// parts it from content scrolled under it. It replaces a row of chips, which scrolled off the edge and read as filters. Its words are
/// Kotlin's (`LogbookTexts.place`, `LogbookTexts.sections`), as the shared bar's are.
struct SectionBar: View {
    let labels: [any AppText]
    let selected: Int?
    var scrolledUnder = true
    let select: (Int) -> Void

    var body: some View {
        if !labels.isEmpty {
            let shown = min(max(selected ?? 0, 0), labels.count - 1)
            VStack(spacing: 0) {
                HStack(spacing: 8) {
                    VStack(alignment: .leading, spacing: 1) {
                        Text(LogbookTexts.shared.place(index: Int32(shown), count: Int32(labels.count)))
                            .font(.caption).foregroundStyle(.secondary)
                        Text(labels[shown]).font(.headline).lineLimit(1)
                    }
                    .accessibilityElement(children: .combine)
                    Spacer(minLength: 0)
                    Menu {
                        // An inline picker, so the section in view carries the system's checkmark.
                        Picker(selection: Binding(get: { shown }, set: { select($0) })) {
                            ForEach(labels.indices, id: \.self) { index in
                                Text(labels[index]).tag(index)
                            }
                        } label: {
                            Text(LogbookTexts.shared.sections)
                        }
                        .pickerStyle(.inline)
                    } label: {
                        HStack(spacing: 4) {
                            Text(LogbookTexts.shared.sections)
                            Image(.chevronDown).imageScale(.small)
                        }
                        .font(.subheadline.weight(.semibold))
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 8)
                if scrolledUnder {
                    Divider()
                }
            }
            .background(.bar)
        }
    }
}

#if DEBUG
    #Preview("All data") {
        SamplePages(Samples.activityData) { state in NavigationStack { ActivityDataView(state: state) } }
            .environment(\.clock, Samples.clock)
    }

    #Preview("All data, at the laps") {
        NavigationStack { ActivityDataView(state: Samples.activityDataAtLaps) }.environment(\.clock, Samples.clock)
    }
#endif
