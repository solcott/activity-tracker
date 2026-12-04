import SwiftUI

/// Creating a segment from the athlete's own activity (segments/segment-creation; DESIGN.md "Save bar"), a grouped form over the states
/// `CreateSegmentPresenter` publishes: the route as their privacy zones leave it on the native map with the chosen stretch highlighted
/// (`CreateSegmentState.routeMap`) in a card with the stretch's Length and start under it, any segments it duplicates to open, the
/// allowance reached and a failed check or publish above the strips, then Stretch (open at first, with the two-thumb slider, and why it
/// can't be a segment in red), Name and Who sees it as disclosure rows opened from `state.openStrip`, and Publish in the bottom `SaveBar`
/// (atop a 400-point pane beside the form once a side pane fits). An activity that can't make a segment says why instead. What it says is
/// Kotlin's (`CreateSegmentTexts`, `CreatePlaceTexts`), shared with the Compose form, and its notices, Name and Who sees it and bar are
/// `CreatePlaceSections`, shared with Create dive site.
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
                    CreatePlacePublishBar(
                        title: CreateSegmentTexts.shared.barTitle,
                        line: CreateSegmentTexts.shared.barLine(state: state, units: stats.units), enabled: state.canPublish,
                        publishing: state.publishing, inPane: inPane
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
            CreatePlaceNotices(
                error: state.actionError, limit: state.limitReached ? .segmentCreateLimit : nil,
                duplicatesHeader: .segmentCreateDuplicates,
                duplicates: duplicates.map { segment in
                    CreatePlaceDuplicate(id: segment.uri.value, label: Text(texts.duplicate(segment: segment, units: stats.units))) {
                        state.eventSink(CreateSegmentEvent.OpenSegment(uri: segment.uri))
                    }
                })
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
                CreatePlaceNameStrip(
                    isExpanded: binding(.Name), title: texts.nameTitle(state: state), fieldLabel: .segmentCreateName, model: name,
                    state: state.name, disabled: state.publishing)
                CreatePlaceVisibilityStrip(
                    isExpanded: binding(.Visibility), summary: texts.visibilitySummary,
                    note: texts.publicNote(namesActivity: state.namesActivity))
            }
            .stripMotion(state.openStrip)
        }
    }

    private func binding(_ strip: CreateSegmentStrip) -> Binding<Bool> {
        .strip(isOpen: { state.isOpen(strip: strip) }, toggle: { state.eventSink(CreateSegmentEvent.ToggleStrip(strip: strip)) })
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
