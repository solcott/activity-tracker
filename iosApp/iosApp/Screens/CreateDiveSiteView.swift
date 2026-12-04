import SwiftUI

/// Creating a dive site from the athlete's own dive (dive-sites/site-creation; DESIGN.md "Save bar"), a grouped form over the states
/// `CreateDiveSitePresenter` publishes: the site's outline on the native map (`CreateDiveSiteState.routeMap`, no start or end) in a card,
/// any sites it duplicates to open, the allowance reached and a failed check or publish above the strips, then Radius (open at first,
/// with its slider), Name and Who sees it as disclosure rows opened from `state.openStrip`, and Publish in the bottom `SaveBar` saying
/// what goes public, with progress while it runs (atop a 400-point pane beside the form once a side pane fits). A dive that can't make a
/// site says why instead. What it says is Kotlin's (`CreateDiveSiteTexts`), shared with the Compose form.
struct CreateDiveSiteView: View {
    let state: CreateDiveSiteState

    var body: some View {
        ContentStateView(state.content, errorKind: state.loadErrorKind, retry: { send(CreateDiveSiteEvent.Retry.shared) }) {
            if let unavailable = state.unavailable {
                Text(CreateDiveSiteTexts.shared.unavailable(reason: unavailable))
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                    .padding(24)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            } else if let map = state.routeMap {
                FormWithSaveBar {
                    CreateDiveSiteForm(state: state, map: map)
                } bar: { inPane in
                    let texts = CreateDiveSiteTexts.shared
                    SaveBar(
                        title: Text(texts.barTitle), line: Text(texts.barLine(state: state)),
                        saveLabel: texts.publish(publishing: false), enabled: state.canPublish, inPane: inPane,
                        busy: state.publishing
                    ) {
                        send(CreateDiveSiteEvent.Publish.shared)
                    }
                }
            }
        }
        .pageTitle(Text(.createDiveSiteTitle))
    }

    private func send(_ event: any CreateDiveSiteEvent) {
        state.eventSink(event)
    }
}

/// The form once the dive can make a site, made then so its name field follows the state from the start.
private struct CreateDiveSiteForm: View {
    let state: CreateDiveSiteState
    let map: RouteMap
    @State private var name: TextFieldModel
    @Environment(\.stats) private var stats

    init(state: CreateDiveSiteState, map: RouteMap) {
        self.state = state
        self.map = map
        _name = State(initialValue: TextFieldModel(state.name))
    }

    var body: some View {
        let texts = CreateDiveSiteTexts.shared
        let limits = LexiconAppPackage.DiveSiteRecord.Companion.shared
        let duplicates = state.duplicates.elements(as: DiveSiteView.self)
        Form {
            Section {
                RouteMapView(map: map).listRowInsets(EdgeInsets())
            }
            FormErrorSection(state.actionError)
            if state.limitReached {
                Section {
                    Text(.createDiveSiteLimit).foregroundStyle(.secondary)
                }
            }
            if !duplicates.isEmpty {
                Section {
                    ForEach(duplicates, id: \.uri.value) { site in
                        AppListRow(Text(verbatim: site.currentName), icon: .location) {
                            state.eventSink(CreateDiveSiteEvent.OpenSite(uri: site.uri))
                        }
                    }
                } header: {
                    SectionHeader(Text(.createDiveSiteDuplicates))
                }
            }
            Section {
                DisclosureGroup(isExpanded: binding(.Radius)) {
                    Slider(
                        value: Binding(
                            get: { Double(state.radius) },
                            set: { state.eventSink(CreateDiveSiteEvent.RadiusChanged(meters: Int32($0.rounded()))) }),
                        in: Double(limits.MIN_RADIUS)...Double(limits.MAX_RADIUS)
                    ) {
                        Text(texts.radius(meters: state.radius, units: stats.units))
                    }
                    .disabled(state.publishing)
                    Text(texts.radiusHelp).font(.footnote).foregroundStyle(.secondary)
                } label: {
                    StripLabel(Text(texts.radiusTitle), summary: nil) {
                        Text(texts.radiusValue(meters: state.radius, units: stats.units)).monospacedDigit()
                    }
                }
                DisclosureGroup(isExpanded: binding(.Name)) {
                    AppTextField(label: .createDiveSiteName, model: name, state: state.name, layout: .row)
                        .disabled(state.publishing)
                } label: {
                    StripLabel(Text(texts.nameTitle), summary: Text(texts.nameSummary(name: name.text)))
                }
                DisclosureGroup(isExpanded: binding(.Visibility)) {
                    Text(texts.publicNote(namesDive: state.namesDive)).font(.subheadline).foregroundStyle(.secondary)
                } label: {
                    StripLabel(Text(texts.visibilityTitle), summary: Text(texts.visibilitySummary))
                }
            }
            .stripMotion(state.openStrip)
        }
    }

    private func binding(_ strip: CreateDiveSiteStrip) -> Binding<Bool> {
        Binding(
            get: { state.isOpen(strip: strip) },
            set: { open in if open != state.isOpen(strip: strip) { state.eventSink(CreateDiveSiteEvent.ToggleStrip(strip: strip)) } })
    }
}

#if DEBUG
    #Preview("New dive site") {
        SamplePages(Samples.createDiveSite) { state in NavigationStack { CreateDiveSiteView(state: state) } }
    }

    #Preview("New dive site, beyond these") {
        SamplePages(Samples.createDiveSiteVariants) { state in NavigationStack { CreateDiveSiteView(state: state) } }
    }
#endif
