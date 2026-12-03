import SwiftUI

/// The athlete's training zones (ui/settings-layout), drawn from the states `TrainingZonesPresenter` publishes: who can see them, then
/// the default zones and each sport's own folded to strips under the Zones heading, with adding a sport as the last row, then the
/// threshold history. What it says and when each part shows is Kotlin's
/// (`TrainingZonesTexts`, `ZoneTexts`, `VisibilityTexts`, the state's getters), shared with the Compose page.
///
/// Alone it is titled in the stack's bar; beside Settings' list, in its own header. The default zones and a sport's zones it opens show
/// beside the list too, with a way back here.
struct TrainingZonesView: View {
    let state: TrainingZonesState

    /// The open strip: the visibility's, the defaults', a sport's token, or none.
    @State private var open: String?

    var body: some View {
        ContentStateView(state.content, as: TrainingZones.self, errorKind: .LoadProfile, retry: { send(TrainingZonesEvent.Retry.shared) }) {
            zones in
            List {
                status
                content(zones)
            }
        }
        .pageTitle(Text(.zonesTitle), back: { send(TrainingZonesEvent.Back.shared) })
    }

    /// A failed or running refresh, and why saving the visibility failed.
    @ViewBuilder private var status: some View {
        RefreshStatusView(state: state.content, errorKind: .LoadProfile) { send(TrainingZonesEvent.Retry.shared) }.listStatusRow()
        if let error = state.error {
            ErrorMessage(error, layout: .row).listStatusRow()
        }
    }

    @ViewBuilder private func content(_ zones: TrainingZones) -> some View {
        if zones.hasZones {
            Section {
                DisclosureGroup(isExpanded: expanded(Self.visibilityKey)) {
                    AppPickerRow(
                        String(localized: .visibilityLabel),
                        selection: Binding(get: { state.visibility }, set: { send(TrainingZonesEvent.VisibilityChanged(visibility: $0)) }),
                        options: state.visibilityOptions.elements(as: String.self),
                        optionLabel: { AppStrings.string(LabelText.shared.visibility(visibility: $0)) }
                    )
                    .disabled(state.savingVisibility)
                    VStack(alignment: .leading, spacing: 8) {
                        Text(.zonesVisibilityHelp)
                        if let note = VisibilityTexts.shared.followersNote(
                            selected: state.visibility, approvesFollowers: zones.approvesFollowers)
                        {
                            Text(note)
                        }
                    }
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                } label: {
                    StripLabel(Text(.zonesVisibilityHeading), summary: Text(.zonesVisibilityStripHelp)) {
                        AudienceMark(
                            audience: VisibilityTexts.shared.mark(visibility: state.visibility),
                            description: VisibilityTexts.shared.markDescription(visibility: state.visibility),
                            icon: VisibilityTexts.shared.markIcon(visibility: state.visibility))
                    }
                }
            }
        }
        Section {
            set(zones.defaults, key: Self.defaultsKey) { send(TrainingZonesEvent.EditDefaults.shared) }
            ForEach(zones.sports.elements(as: ZoneSummary.self), id: \.sport) { sport in
                if let name = sport.sport {
                    set(sport, key: name) { send(TrainingZonesEvent.EditSport(sport: name)) }
                }
            }
            let addable = zones.addableSports.elements(as: String.self)
            if !addable.isEmpty {
                Menu {
                    ForEach(addable, id: \.self) { sport in
                        Button(Labels.sport(sport)) { send(TrainingZonesEvent.EditSport(sport: sport)) }
                    }
                } label: {
                    // What adding a sport means is the row's own line, inside the card, as the shared page puts it: the plus beside
                    // the label, the help leading-aligned under it in the plain secondary colour, not the menu's tint.
                    HStack(alignment: .firstTextBaseline, spacing: 12) {
                        Image(AppIcon.add)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(.zonesAddSport)
                            Text(.zonesSportsHelp)
                                .font(.footnote)
                                .foregroundStyle(Color(.secondaryLabel))
                                .multilineTextAlignment(.leading)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
            }
        } header: {
            SectionHeader(.zonesSetsHeading, help: .zonesSetsHelp)
        }
        if zones.hasHistory {
            Section {
                AppListRow(Text(.zonesHistory), opens: { send(TrainingZonesEvent.History.shared) })
            }
        }
    }

    private static let visibilityKey = "visibility"
    private static let defaultsKey = "defaults"

    /// Whether the strip under `key` is open: one at a time, none when the page opens, as the shared page does.
    private func expanded(_ key: String) -> Binding<Bool> {
        Binding(get: { open == key }, set: { open = $0 ? key : nil })
    }

    /// One set of zones folded to a strip: its name over its thresholds in brief. Open, what it applies to, every threshold it uses (a
    /// sport's own, or marked as the default's), each kind of zone it offers with its bar and zones, then Edit.
    private func set(_ summary: ZoneSummary, key: String, edit: @escaping () -> Void) -> some View {
        DisclosureGroup(isExpanded: expanded(key)) {
            Text(TrainingZonesTexts.shared.help(summary: summary)).font(.footnote).foregroundStyle(.secondary)
            ForEach(Array(TrainingZonesTexts.shared.thresholds(summary: summary).enumerated()), id: \.offset) { _, line in
                LabeledContent {
                    Text(line.value)
                        .fontWeight(line.muted ? .regular : .medium)
                        .foregroundStyle(line.muted ? AnyShapeStyle(.secondary) : AnyShapeStyle(.primary))
                } label: {
                    Text(line.label)
                }
            }
            if summary.offers(kind: .Speed) {
                kind(.Speed, model: summary.speedModel, zones: summary.speedZones?.elements(as: Zone.self), paceUnit: summary.paceUnit)
            }
            kind(
                .HeartRate, model: summary.heartRateModel, zones: summary.heartRateZones?.elements(as: Zone.self),
                paceUnit: summary.paceUnit)
            if summary.offers(kind: .Power) {
                kind(.Power, model: summary.powerModel, zones: summary.powerZones?.elements(as: Zone.self), paceUnit: summary.paceUnit)
            }
            Button(.actionEdit, action: edit)
        } label: {
            StripLabel(
                Text(TrainingZonesTexts.shared.heading(summary: summary)),
                summary: Text(TrainingZonesTexts.shared.summary(summary: summary)))
        }
    }

    /// A kind of zone in an open set: its heading with the model it comes from, its bar, then its zones.
    @ViewBuilder private func kind(_ kind: ZoneKind, model: ZoneModel, zones: [Zone]?, paceUnit: PaceUnit) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(alignment: .firstTextBaseline, spacing: 12) {
                Text(ZoneTexts.shared.heading(kind: kind)).font(.headline).frame(maxWidth: .infinity, alignment: .leading)
                Text(ZoneTexts.shared.model(model: model)).font(.subheadline).foregroundStyle(.secondary).multilineTextAlignment(.trailing)
            }
            .accessibilityElement(children: .combine)
            if let zones, !zones.isEmpty {
                ZoneRows.ZoneBarView(zones: zones)
            }
        }
        ZoneRows.zones(zones, model: model, kind: kind, paceUnit: paceUnit)
    }

    private func send(_ event: any TrainingZonesEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Training zones") {
        SamplePages(Samples.trainingZones) { state in NavigationStack { TrainingZonesView(state: state) } }
    }

    #Preview("Training zones, beyond the shared samples") {
        SamplePages(Samples.trainingZonesVariants) { state in NavigationStack { TrainingZonesView(state: state) } }
    }
#endif
