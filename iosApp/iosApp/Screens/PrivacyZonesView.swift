import SwiftUI

/// The athlete's privacy zones (ui/settings-layout), drawn from the states `PrivacyZonesPresenter` publishes: a map of the zones as
/// stored, each a dashed circle at its stored, offset centre (`ZonesMap`); each zone as a strip by its name with its radius, opening to
/// the radii and Remove; Hide start and end as a strip; and on a phone, a zone added where the athlete is. What it says and when it can
/// change is Kotlin's (`ZoneTexts`, `PrivacyZonesTexts`, `SettingsTexts`, the state's getters), shared with the Compose page. Each change
/// saves at once.
struct PrivacyZonesView: View {
    let state: PrivacyZonesState

    @State private var label: TextFieldModel
    /// The open strip: a zone's index, "hideEnds", or none.
    @State private var open: String?
    @Environment(\.stats) private var stats

    init(state: PrivacyZonesState) {
        self.state = state
        _label = State(initialValue: TextFieldModel(state.label))
    }

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadPrivacyZones, retry: { send(PrivacyZonesEvent.Retry.shared) }) {
            form
        }
        .pageTitle(Text(.settingsPrivacyZones), back: { send(PrivacyZonesEvent.Back.shared) })
    }

    private var form: some View {
        Form {
            if state.needsSignIn || state.error != nil {
                Section {
                    if state.needsSignIn { ErrorMessage(UiError(kind: .SignInAgain, reason: nil), layout: .row) }
                    if let error = state.error { ErrorMessage(error, layout: .row) }
                }
            }
            if let zones = state.zones?.elements(as: PrivacyZone.self) {
                // What zones do is the map's footer, never a card over the page.
                if let map = state.map {
                    Section {
                        ZonesMapView(map: map).listRowInsets(EdgeInsets())
                    } footer: {
                        Explanation(PrivacyZonesTexts.shared.helpExplanation)
                    }
                } else {
                    Section {
                    } footer: {
                        Explanation(PrivacyZonesTexts.shared.helpExplanation)
                    }
                }
                Section {
                    if zones.isEmpty {
                        Text(.privacyZonesEmpty).foregroundStyle(.secondary)
                    }
                    ForEach(Array(zones.enumerated()), id: \.offset) { index, zone in
                        strip(zone, at: index)
                    }
                } header: {
                    if !zones.isEmpty { SectionHeader(Text(.privacyZonesHeadingZones)) }
                }
                Section {
                    ChoiceStripRow(
                        title: Text(.privacyZonesHideEnds), summary: Text(verbatim: distance(state.hideEndsMeters)),
                        options: options(state.hideEndsChoices), selected: String(state.hideEndsMeters), enabled: state.enabled,
                        isOpen: .strip("hideEnds", of: $open)
                    ) { if let meters = Int32($0) { send(PrivacyZonesEvent.HideEndsChanged(meters: meters)) } }
                    Text(.privacyZonesHideEndsHelp).font(.footnote).foregroundStyle(.secondary)
                }
                here
            }
        }
    }

    /// A zone by its name with its radius, opening to the radii and Remove.
    private func strip(_ zone: PrivacyZone, at index: Int) -> some View {
        let name = ZoneTexts.shared.privacyZoneName(zone: zone, index: Int32(index))
        return DisclosureGroup(isExpanded: .strip(String(index), of: $open)) {
            ChoiceList(
                Text(.privacyZonesRadius), options: options(state.choices), selected: String(zone.radiusMeters),
                enabled: state.enabled
            ) { if let meters = Int32($0) { send(PrivacyZonesEvent.RadiusChanged(index: Int32(index), meters: meters)) } }
            Button(role: .destructive) {
                send(PrivacyZonesEvent.Remove(index: Int32(index)))
            } label: {
                Text(.privacyZonesRemove)
            }
            .disabled(!state.enabled)
        } label: {
            StripLabel(Text(name), summary: Text(verbatim: distance(zone.radiusMeters)))
        }
        .stripMotion(open)
    }

    /// The radius or hidden distance choices as Kotlin words them, in the athlete's units.
    private func options(_ meters: any KotlinCollection) -> [ChoiceOption] {
        SettingsTexts.shared.distanceOptions(choices: meters.elements(as: Int32.self), units: stats.units)
    }

    /// On a phone: a label, and adding a zone where the athlete is. Without the location yet, it sends the permission's answer as the
    /// shared iOS page does: the location tracker asks the system when it starts.
    @ViewBuilder private var here: some View {
        Section {
            if state.canUseLocation { addHere }
        } header: {
            SectionHeader(Text(.privacyZonesHeadingAdd))
        } footer: {
            VStack(alignment: .leading, spacing: 8) {
                Text(.privacyZonesFromActivity)
                Explanation(PrivacyZonesTexts.shared.othersExplanation)
            }
        }
    }

    @ViewBuilder private var addHere: some View {
        AppTextField(
            label: .privacyZonesLabel, model: label, state: state.label, layout: .row,
            options: TextFieldOptions(capitalization: .words)
        )
        .disabled(!state.canAddHere)
        Button {
            send(
                state.hasLocationPermission
                    ? PrivacyZonesEvent.AddAtCurrentLocation.shared : PrivacyZonesEvent.PermissionResult(granted: true))
        } label: {
            HStack(spacing: 8) {
                Text(PrivacyZonesTexts.shared.addHere(locating: state.locating))
                if state.locating { AppProgress(small: true) }
            }
        }
        .disabled(!state.canAddHere)
    }

    private func distance(_ meters: Int32) -> String {
        AppStrings.string(PrivacyZonesTexts.shared.distance(meters: meters, units: stats.units))
    }

    private func send(_ event: any PrivacyZonesEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Privacy zones") {
        SamplePages(Samples.privacyZones) { state in NavigationStack { PrivacyZonesView(state: state) } }
    }

    #Preview("Privacy zones, beyond the shared samples") {
        SamplePages(Samples.privacyZonesVariants) { state in NavigationStack { PrivacyZonesView(state: state) } }
    }
#endif
