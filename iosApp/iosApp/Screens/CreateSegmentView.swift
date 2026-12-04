import SwiftUI

/// Creating a segment from the athlete's own activity (segments/segment-creation; DESIGN.md "Save bar"), a grouped form over the states
/// `CreateSegmentPresenter` publishes: the route as their privacy zones leave it on the native map with the chosen stretch highlighted
/// (`CreateSegmentState.routeMap`) in a card with the stretch's Length and start under it, any segments it duplicates to open, the
/// allowance reached and a failed check or publish above the strips, then Stretch (open at first, with the two-thumb slider, and why it
/// can't be a segment in red), Name and Who sees it as disclosure rows opened from `state.openStrip`, and Publish in the bottom `SaveBar`
/// (atop a 400-point pane beside the form once a side pane fits). An activity that can't make a segment says why instead. What it says is
/// Kotlin's (`CreateSegmentTexts`), shared with the Compose form.
struct CreateSegmentView: View {
    let state: CreateSegmentState

    @Environment(\.stats) private var stats

    var body: some View {
        ContentStateView(state.content, errorKind: state.loadErrorKind, retry: { send(CreateSegmentEvent.Retry.shared) }) {
            if let unavailable = state.unavailable {
                Text(CreateSegmentTexts.shared.unavailable(reason: unavailable))
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                    .padding(24)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            } else if let map = state.routeMap {
                FormWithSaveBar {
                    CreateSegmentForm(state: state, map: map)
                } bar: { inPane in
                    let texts = CreateSegmentTexts.shared
                    SaveBar(
                        title: Text(texts.barTitle), line: Text(texts.barLine(state: state, units: stats.units)),
                        saveLabel: texts.publish(publishing: false), enabled: state.canPublish, inPane: inPane,
                        busy: state.publishing
                    ) {
                        send(CreateSegmentEvent.Publish.shared)
                    }
                }
            }
        }
        .pageTitle(Text(.segmentCreateTitle))
    }

    private func send(_ event: any CreateSegmentEvent) {
        state.eventSink(event)
    }
}

/// The form once the activity can make a segment, made then so its name field follows the state from the start.
private struct CreateSegmentForm: View {
    let state: CreateSegmentState
    let map: RouteMap
    @State private var name: TextFieldModel
    @Environment(\.stats) private var stats

    init(state: CreateSegmentState, map: RouteMap) {
        self.state = state
        self.map = map
        _name = State(initialValue: TextFieldModel(state.name))
    }

    var body: some View {
        let texts = CreateSegmentTexts.shared
        let duplicates = state.duplicates.elements(as: SegmentView.self)
        Form {
            Section {
                RouteMapView(map: map).listRowInsets(EdgeInsets())
                FigureRow(
                    figures: texts.figures(state: state, units: stats.units).map {
                        FigureRow.Figure(value: Text($0.value), label: Text($0.label))
                    }, columns: 2, font: .headline
                )
                .padding(.vertical, 4)
            }
            FormErrorSection(state.actionError)
            if state.limitReached {
                Section {
                    Text(.segmentCreateLimit).foregroundStyle(.secondary)
                }
            }
            if !duplicates.isEmpty {
                Section {
                    ForEach(duplicates, id: \.uri.value) { segment in
                        AppListRow(Text(texts.duplicate(segment: segment, units: stats.units)), icon: .location) {
                            state.eventSink(CreateSegmentEvent.OpenSegment(uri: segment.uri))
                        }
                    }
                } header: {
                    SectionHeader(Text(.segmentCreateDuplicates))
                }
            }
            Section {
                DisclosureGroup(isExpanded: binding(.Stretch)) {
                    RangeSlider(
                        lower: Double(state.start), upper: Double(state.end), bounds: 0...Double(max(state.lengthMeters, 1)),
                        lowerLabel: Text(texts.startThumb), upperLabel: Text(texts.endThumb),
                        value: { Text(texts.along(meters: $0, units: stats.units)) }
                    ) { start, end in
                        state.eventSink(CreateSegmentEvent.SelectionChanged(start: Float(start), end: Float(end)))
                    }
                    .disabled(state.publishing)
                } label: {
                    StripLabel(
                        Text(texts.stretchTitle),
                        summary: texts.stretchSummary(state: state, units: stats.units).map { Text($0).foregroundStyle(.error) }
                    ) {
                        Text(texts.stretchValue(state: state, units: stats.units)).monospacedDigit()
                    }
                }
                DisclosureGroup(isExpanded: binding(.Name)) {
                    AppTextField(label: .segmentCreateName, model: name, state: state.name, layout: .row)
                        .disabled(state.publishing)
                } label: {
                    StripLabel(Text(texts.nameTitle(state: state)), summary: Text(texts.nameSummary(name: name.text)))
                }
                DisclosureGroup(isExpanded: binding(.Visibility)) {
                    Text(texts.publicNote(namesActivity: state.namesActivity)).font(.subheadline).foregroundStyle(.secondary)
                } label: {
                    StripLabel(Text(texts.visibilityTitle), summary: Text(texts.visibilitySummary))
                }
            }
            .stripMotion(state.openStrip)
        }
    }

    private func binding(_ strip: CreateSegmentStrip) -> Binding<Bool> {
        Binding(
            get: { state.isOpen(strip: strip) },
            set: { open in if open != state.isOpen(strip: strip) { state.eventSink(CreateSegmentEvent.ToggleStrip(strip: strip)) } })
    }
}

#if DEBUG
    #Preview("New segment") {
        SamplePages(Samples.createSegment) { state in NavigationStack { CreateSegmentView(state: state) } }
    }

    #Preview("New segment, beyond these") {
        SamplePages(Samples.createSegmentVariants) { state in NavigationStack { CreateSegmentView(state: state) } }
    }
#endif
