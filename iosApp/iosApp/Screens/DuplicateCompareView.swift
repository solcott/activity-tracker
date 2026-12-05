import IosShell
import SwiftUI

/// Compare (feed/duplicate-compare): a duplicate beside what it repeats, or a recording beside the activity it's added to, drawn from the
/// import's `compare`. A `List` with the reason, then a section per card whose header carries its answer (Same ground?, Which is longer?,
/// What does each add?), the Combine line while Combine is chosen, and the choice bar in a bottom inset (none when adding a recording).
/// Pushed over the import from its state, so the stack's back pops it, which sends `CloseCompare`; in a wide batch it stands in the side
/// pane in the grid's place, with Close. Every word is Kotlin's (`DuplicateCompareTexts`), shared with the Compose page.
struct DuplicateCompareView: View {
    let compare: DuplicateCompare
    let send: (any ImportActivityEvent) -> Void

    var body: some View {
        DuplicateCompareList(compare: compare, send: send)
            .safeAreaInset(edge: .bottom) { CompareChoiceBar(compare: compare, send: send) }
            .pageTitle(Text(DuplicateCompareTexts.shared.title))
    }
}

/// Compare in the batch's side pane (D9): a header with Close in place of back, the cards, the choice bar under them.
struct DuplicateComparePane: View {
    let compare: DuplicateCompare
    let send: (any ImportActivityEvent) -> Void

    var body: some View {
        let texts = DuplicateCompareTexts.shared
        VStack(spacing: 0) {
            HStack {
                Text(texts.title).font(.headline).accessibilityAddTraits(.isHeader)
                Spacer()
                AppIconButton(.close, label: texts.close) { send(ImportActivityEvent.CloseCompare.shared) }
            }
            .padding(.leading, 16)
            .padding(.trailing, 4)
            DuplicateCompareList(compare: compare, send: send)
            CompareChoiceBar(compare: compare, send: send)
        }
    }
}

/// The reason and the three cards.
private struct DuplicateCompareList: View {
    let compare: DuplicateCompare
    let send: (any ImportActivityEvent) -> Void

    @Environment(\.stats) private var stats
    @Environment(\.clock) private var clock
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let texts = DuplicateCompareTexts.shared
        List {
            Section {
                // A status, not a failure (The Status Is Ink Rule): a muted line after an icon, on the page's ground, not a card.
                Label {
                    Text(texts.reason(compare: compare))
                } icon: {
                    Image(.info)
                }
                .font(.footnote)
                .foregroundStyle(.secondary)
                .fixedSize(horizontal: false, vertical: true)
                .listRowBackground(Color.clear)
                .listRowInsets(EdgeInsets(top: 0, leading: 4, bottom: 0, trailing: 4))
            }
            card(texts.sameGround, answer: texts.sameGroundAnswer(compare: compare)) { sameGround }
            card(texts.whichLonger, answer: texts.longerAnswer(compare: compare, units: stats.units)) { figures }
            // With Combine chosen, what it keeps: one muted line under the last card.
            card(texts.whatAdds, answer: texts.addsAnswer(compare: compare), footer: texts.combineLine(compare: compare)) { streams }
        }
        .listStyle(.insetGrouped)
        .cardSpacing()
    }

    /// A card whose header carries its answer, trailing and muted, and while a side can't be read, why with Retry.
    private func card(
        _ title: any AppText, answer: (any AppText)?, footer: (any AppText)? = nil, @ViewBuilder content: () -> some View
    ) -> some View {
        Section {
            if let failed = DuplicateCompareTexts.shared.loadFailed(compare: compare) {
                HStack {
                    Text(failed).font(.subheadline)
                    Spacer()
                    AppTextButton(DuplicateCompareTexts.shared.retry) { send(ImportActivityEvent.RetryCompare.shared) }
                }
            } else {
                content()
            }
        } header: {
            SectionHeader(Text(title)) {
                if let answer {
                    Text(answer).font(.footnote).foregroundStyle(Color(uiColor: .secondaryLabel)).multilineTextAlignment(.trailing)
                }
            }
            .accessibilityElement(children: .combine)
        } footer: {
            if let footer {
                Text(footer).fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    /// Both routes on one map with its legend, or with no route on either side the two recordings' time lanes.
    @ViewBuilder private var sameGround: some View {
        let texts = DuplicateCompareTexts.shared
        if compare.noRoute {
            if let lanes = texts.lanes(compare: compare) {
                CombineLanesView(lanes: lanes)
                    .accessibilityElement()
                    .accessibilityLabel(
                        Text(
                            [compare.other, compare.file].compactMap { $0 }
                                .map { clock.string(texts.lanesLabel(compare: compare, side: $0)) }
                                .joined(separator: ". ")))
            }
            legend(lanes: true)
            if let overlap = texts.lanesOverlap(compare: compare) {
                Text(overlap).font(.footnote).foregroundStyle(.secondary)
            }
        } else if let map = texts.routeMap(compare: compare) {
            // Decorative: the header's answer says what it shows.
            RouteMapView(map: map, height: 200).listRowInsets(EdgeInsets()).accessibilityHidden(true)
            legend(lanes: false)
        } else if compare.loading {
            AppProgress().frame(maxWidth: .infinity)
        }
    }

    /// Each side's name under the map, or under the time lanes for the eye only (the lanes are read aloud with the same names).
    private func legend(lanes: Bool) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            ForEach(Array(DuplicateCompareTexts.shared.legend(compare: compare).enumerated()), id: \.offset) { _, entry in
                HStack(spacing: 8) {
                    if lanes { LaneSwatch(file: entry.dashed) } else { LineSwatch(dashed: entry.dashed) }
                    Text(entry.text).font(.footnote).foregroundStyle(.secondary)
                }
            }
        }
        .accessibilityHidden(lanes)
    }

    /// The figures as a grid: a label column, the other side's, then the file's with each difference under it. At accessibility sizes
    /// three columns can't fit, so each figure is its label over a line per recording.
    @ViewBuilder private var figures: some View {
        let texts = DuplicateCompareTexts.shared
        if typeSize.isAccessibilitySize {
            VStack(alignment: .leading, spacing: 12) {
                ForEach(Array(texts.figures(compare: compare, units: stats.units).enumerated()), id: \.offset) { _, row in
                    VStack(alignment: .leading, spacing: 4) {
                        Text(row.label).font(.footnote).foregroundStyle(.secondary)
                        sideLine(texts.otherHeading(compare: compare)) { value(row.other) }
                        sideLine(texts.fileHeading(compare: compare)) {
                            value(row.file)
                            if let difference = row.difference {
                                Text(difference).font(.footnote).foregroundStyle(.secondary)
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(Text(row.spoken))
                }
            }
        } else {
            figureGrid
        }
    }

    /// One recording's part of a figure at accessibility sizes: its name, then its value.
    private func sideLine(_ name: any AppText, @ViewBuilder content: () -> some View) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(name).font(.caption).foregroundStyle(.secondary)
            content()
        }
    }

    private var figureGrid: some View {
        let texts = DuplicateCompareTexts.shared
        return Grid(alignment: .leading, horizontalSpacing: 12, verticalSpacing: 8) {
            columnHeadings
            ForEach(Array(texts.figures(compare: compare, units: stats.units).enumerated()), id: \.offset) { _, row in
                GridRow(alignment: .firstTextBaseline) {
                    Text(row.label).font(.footnote).foregroundStyle(.secondary)
                    value(row.other).frame(maxWidth: .infinity, alignment: .leading)
                    VStack(alignment: .leading, spacing: 2) {
                        value(row.file)
                        if let difference = row.difference {
                            Text(difference).font(.footnote).foregroundStyle(.secondary)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                // Read as one: "Distance: Apple Watch 42.3 km, Edge 840 43.1 km, +0.8 km".
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text(row.spoken))
            }
        }
    }

    /// A row per channel either side has, a filled ink check where a recording has it, a hollow grey ring where not.
    @ViewBuilder private var streams: some View {
        if compare.loading {
            AppProgress().frame(maxWidth: .infinity)
        } else if typeSize.isAccessibilitySize {
            // A channel's label over a mark per recording, each beside its name.
            VStack(alignment: .leading, spacing: 12) {
                ForEach(Array(DuplicateCompareTexts.shared.streams(compare: compare).enumerated()), id: \.offset) { _, row in
                    VStack(alignment: .leading, spacing: 4) {
                        Text(row.label).font(.footnote).foregroundStyle(.secondary)
                        HStack(spacing: 8) {
                            ChannelMark(has: row.other)
                            Text(DuplicateCompareTexts.shared.otherHeading(compare: compare)).font(.caption)
                        }
                        HStack(spacing: 8) {
                            ChannelMark(has: row.file)
                            Text(DuplicateCompareTexts.shared.fileHeading(compare: compare)).font(.caption)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(Text(row.spoken))
                }
            }
        } else {
            Grid(alignment: .leading, horizontalSpacing: 12, verticalSpacing: 8) {
                columnHeadings
                ForEach(Array(DuplicateCompareTexts.shared.streams(compare: compare).enumerated()), id: \.offset) { _, row in
                    GridRow {
                        Text(row.label).font(.footnote).foregroundStyle(.secondary)
                        ChannelMark(has: row.other).frame(maxWidth: .infinity, alignment: .leading)
                        ChannelMark(has: row.file).frame(maxWidth: .infinity, alignment: .leading)
                    }
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(Text(row.spoken))
                }
            }
        }
    }

    private var columnHeadings: some View {
        let texts = DuplicateCompareTexts.shared
        return GridRow {
            Color.clear.gridCellUnsizedAxes([.horizontal, .vertical])
            Text(texts.otherHeading(compare: compare)).font(.caption).foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, alignment: .leading)
            Text(texts.fileHeading(compare: compare)).font(.caption).foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .accessibilityHidden(true)
    }

    private func value(_ text: (any AppText)?) -> some View {
        Group {
            if let text { Text(text) } else { Text(.valueMissing) }
        }
        .font(.subheadline.weight(.semibold))
    }
}

/// The choice bar (D7): "Sep 8 · what should the import do?" over the duplicate's choices as a segmented picker, the current one
/// selected. Choosing sends the duplicate's choice, which closes Compare. None when adding a recording.
private struct CompareChoiceBar: View {
    let compare: DuplicateCompare
    let send: (any ImportActivityEvent) -> Void

    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let texts = DuplicateCompareTexts.shared
        if let line = texts.barLine(compare: compare), let duplicate = compare.duplicate {
            VStack(alignment: .leading, spacing: 8) {
                Text(line).font(.footnote).foregroundStyle(.secondary).fixedSize(horizontal: false, vertical: true)
                let selection = Binding(
                    get: { duplicate.action },
                    set: { send(ImportActivityEvent.DuplicateActionChanged(index: compare.index, action: $0)) })
                let picker = Picker(selection: selection) {
                    ForEach(texts.choices(compare: compare), id: \.action) { choice in
                        Text(ImportActivityTexts.shared.action(action: choice.action)).tag(choice.action)
                    }
                } label: {
                    Text(line)
                }
                // At accessibility sizes three segments can't fit, so the choice is a menu, as on the batch's duplicate cards.
                if typeSize.isAccessibilitySize {
                    Menu {
                        picker
                    } label: {
                        Text(ImportActivityTexts.shared.action(action: duplicate.action))
                    }
                } else {
                    picker.pickerStyle(.segmented)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color(.secondarySystemBackground))
            .overlay(alignment: .top) { Divider() }
        }
    }
}

/// The legend's swatch: the file's dashed ink line, or the athlete's line in the accent colour on its white casing.
private struct LineSwatch: View {
    let dashed: Bool

    var body: some View {
        Canvas { context, size in
            var line = Path()
            line.move(to: CGPoint(x: 0, y: size.height / 2))
            line.addLine(to: CGPoint(x: size.width, y: size.height / 2))
            if dashed {
                context.stroke(line, with: .color(.primary), style: RouteMarkerStyle.secondLine)
            } else {
                context.stroke(line, with: .color(Color(.separator)), style: StrokeStyle(lineWidth: 8, lineCap: .round))
                context.stroke(line, with: .color(.white), style: RouteMarkerStyle.casing)
                context.stroke(line, with: .color(.accentColor), style: RouteMarkerStyle.casedLine)
            }
        }
        .frame(width: 24, height: 8)
        .accessibilityHidden(true)
    }
}

/// A lane's swatch, as `CombineLanesView` draws it: the file's in muted ink, the other's in the accent.
private struct LaneSwatch: View {
    let file: Bool

    var body: some View {
        Capsule().fill(file ? Color.secondary : Color.accentColor).frame(width: 24, height: 5).frame(height: 8)
    }
}

/// A filled ink check, or a hollow grey ring: never the accent colour, which would read as selected.
private struct ChannelMark: View {
    let has: Bool

    var body: some View {
        Group {
            if has {
                Image(.check)
                    .font(.system(size: 10, weight: .bold))
                    .foregroundStyle(Color(.systemBackground))
                    .frame(width: 18, height: 18)
                    .background(Circle().fill(Color.primary))
            } else {
                Circle().strokeBorder(Color(.systemGray3), lineWidth: 1.5).frame(width: 18, height: 18)
            }
        }
        .accessibilityHidden(true)
    }
}

/// "Compare", trailing a duplicate's reason (D8): opens Compare.
struct CompareLink: View {
    let action: () -> Void

    var body: some View {
        AppTextButton(DuplicateCompareTexts.shared.compare, action: action).font(.footnote)
    }
}

/// "Compare with Morning Ride" (D8): a row under Add a recording's From card, and in a batch row's sheet, that opens Compare.
struct CompareStrip: View {
    let target: ExistingActivityPreview
    let action: () -> Void

    var body: some View {
        AppListRow(Text(DuplicateCompareTexts.shared.compareWith(other: target)), opens: action)
    }
}

#if DEBUG
    #Preview("Compare") {
        SamplePages(Samples.duplicateCompare) { state in
            NavigationStack {
                if let compare = state.compare {
                    DuplicateCompareView(compare: compare) { _ in }
                }
            }
        }
        .environment(\.clock, Samples.clock)
    }
#endif
