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
            .stripMotion(open)
        }
        .pageTitle(Text(.zonesTitle), back: { send(TrainingZonesEvent.Back.shared) })
    }

    /// A failed or running refresh, a change still waiting to upload, and why saving the visibility failed.
    @ViewBuilder private var status: some View {
        RefreshStatusView(state: state.content, errorKind: .LoadProfile) { send(TrainingZonesEvent.Retry.shared) }.listStatusRow()
        SaveWaitingSection(waiting: state.saveWaiting)
        ListErrorRow(state.error)
    }

    @ViewBuilder private func content(_ zones: TrainingZones) -> some View {
        if zones.hasZones {
            Section {
                DisclosureGroup(isExpanded: .strip(Self.visibilityKey, of: $open)) {
                    AppPickerRow(
                        .visibilityLabel,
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
                        AudienceMark(visibility: state.visibility)
                    }
                }
            }
        }
        Section {
            let sports = zones.sports.elements(as: ZoneSummary.self)
            let addable = zones.addableSports.elements(as: String.self)
            set(zones.defaults, key: Self.defaultsKey, last: sports.isEmpty && addable.isEmpty) {
                send(TrainingZonesEvent.EditDefaults.shared)
            }
            ForEach(sports, id: \.sport) { sport in
                if let name = sport.sport {
                    set(sport, key: name, last: addable.isEmpty && sport.sport == sports.last?.sport) {
                        send(TrainingZonesEvent.EditSport(sport: name))
                    }
                }
            }
            if !addable.isEmpty {
                Menu {
                    ForEach(addable, id: \.self) { sport in
                        Button(Labels.sport(sport)) { send(TrainingZonesEvent.EditSport(sport: sport)) }
                    }
                } label: {
                    // What adding a sport means is the row's own line, inside the card, as the shared page puts it.
                    AddRowLabel(title: Text(.zonesAddSport), help: Text(.zonesSportsHelp))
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

    /// One set of zones folded to a strip: its name over its thresholds in brief, over its zones as colour blocks, or what it needs to have
    /// them. Open, what it applies to, every threshold it uses (a
    /// sport's own, or marked as the default's), each kind of zone it offers with its bar and zones, then Edit.
    private func set(_ summary: ZoneSummary, key: String, last: Bool, edit: @escaping () -> Void) -> some View {
        DisclosureGroup(isExpanded: .strip(key, of: $open)) {
            Text(TrainingZonesTexts.shared.help(summary: summary)).font(.footnote).foregroundStyle(.secondary)
            ForEach(Array(TrainingZonesTexts.shared.thresholds(summary: summary).enumerated()), id: \.offset) { _, line in
                StatTableRow(Text(line.label), value: Text(line.value), muted: line.muted)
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
        // A band has no hairline under it, so space keeps the next name with its own band; the card's last row ends flush.
        .disclosureGroupStyle(StripBelowDisclosureStyle(flush: summary.bandKind != nil, gap: last ? 0 : 12) { blocks(summary) })
    }

    /// What a closed set shows under its name: its zones of one kind as blocks, or, with none worked out, the threshold to enter.
    @ViewBuilder private func blocks(_ summary: ZoneSummary) -> some View {
        if let kind = summary.bandKind, let zones = summary.zones(kind: kind)?.elements(as: Zone.self) {
            ZoneBlocks(zones: zones, kind: kind, paceUnit: summary.paceUnit)
        } else if let missing = TrainingZonesTexts.shared.bandMissing(summary: summary) {
            Text(missing).font(.footnote).foregroundStyle(.secondary).padding(.horizontal, 16)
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
