import SwiftUI

/// Creating a dive site from the athlete's own dive, or a surf or swim spot from a board session or open-water swim (sites/site-creation,
/// sites/water-spots; DESIGN.md "Save bar"), a grouped form over the states
/// `CreateSitePresenter` publishes: the site's outline on the native map (`CreateSiteState.routeMap`, no start or end) in a card,
/// any sites it duplicates to open, the allowance reached and a failed check or publish above the strips, then Radius (open at first,
/// with its slider), Name and Who sees it as disclosure rows opened from `state.openStrip`, and Publish in the bottom `SaveBar` saying
/// what goes public, with progress while it runs (atop a 400-point pane beside the form once a side pane fits). A dive that can't make a
/// site says why instead. What it says is Kotlin's (`CreateSiteTexts`), shared with the Compose form.
struct CreateSiteView: View {
    let state: CreateSiteState

    var body: some View {
        ContentStateView(state.content, errorKind: state.loadErrorKind, retry: { send(CreateSiteEvent.Retry.shared) }) {
            if let unavailable = state.unavailableText {
                EmptyMessage(unavailable, fillsPage: true)
            } else if let map = state.routeMap {
                FormWithSaveBar {
                    CreateSiteForm(state: state, map: map)
                } bar: { inPane in
                    SaveBar(publishes: state, inPane: inPane) { send(CreateSiteEvent.Publish.shared) }
                }
            }
        }
        .pageTitle(Text(state.title))
    }

    private func send(_ event: any CreateSiteEvent) {
        state.eventSink(event)
    }
}

/// The form once the dive can make a site, made then so its name field follows the state from the start.
private struct CreateSiteForm: View {
    let state: CreateSiteState
    let map: RouteMap
    @State private var name: TextFieldModel
    @Environment(\.stats) private var stats

    init(state: CreateSiteState, map: RouteMap) {
        self.state = state
        self.map = map
        _name = State(initialValue: TextFieldModel(state.name))
    }

    var body: some View {
        let texts = CreateSiteTexts.shared
        let duplicates = state.duplicates.elements(as: SiteView.self)
        Form {
            Section {
                RouteMapView(map: map).listRowInsets(EdgeInsets())
            }
            CreatePlaceNotices(
                error: state.actionError, limit: state.limitReached ? .createDiveSiteLimit : nil,
                duplicatesHeader: .createDiveSiteDuplicates,
                duplicates: duplicates.map { site in
                    CreatePlaceDuplicate(id: site.uri.value, label: Text(verbatim: PlaceNameTexts.shared.currentName(site: site))) {
                        state.eventSink(CreateSiteEvent.OpenSite(uri: site.uri))
                    }
                })
            Section {
                DisclosureGroup(isExpanded: binding(.Radius)) {
                    Slider(
                        value: Binding(
                            get: { Double(state.radius) },
                            set: { state.eventSink(CreateSiteEvent.RadiusChanged(meters: Int32($0.rounded()))) }),
                        in: Double(state.minRadius)...Double(state.maxRadius)
                    ) {
                        Text(texts.radius(meters: state.radius, units: stats.units))
                    }
                    .disabled(state.publishing)
                    Text(state.radiusHelp).font(.footnote).foregroundStyle(.secondary)
                } label: {
                    StripLabel(Text(texts.radiusTitle), summary: nil) {
                        Text(texts.radiusValue(meters: state.radius, units: stats.units)).monospacedDigit()
                    }
                }
                CreatePlaceNameStrip(
                    isExpanded: binding(.Name), title: CreatePlaceTexts.shared.nameTitle, fieldLabel: .createDiveSiteName, model: name,
                    state: state.name, disabled: state.publishing)
                CreatePlaceVisibilityStrip(
                    isExpanded: binding(.Visibility), summary: texts.visibilitySummary,
                    note: state.publicNote)
            }
            .stripMotion(state.openStrip)
        }
    }

    private func binding(_ strip: CreateSiteStrip) -> Binding<Bool> {
        .strip(isOpen: { state.isOpen(strip: strip) }, toggle: { state.eventSink(CreateSiteEvent.ToggleStrip(strip: strip)) })
    }
}

#if DEBUG
    #Preview("New dive site") {
        SamplePages(Samples.createDiveSite) { state in NavigationStack { CreateSiteView(state: state) } }
    }

    #Preview("New dive site, beyond these") {
        SamplePages(Samples.createDiveSiteVariants) { state in NavigationStack { CreateSiteView(state: state) } }
    }
#endif
