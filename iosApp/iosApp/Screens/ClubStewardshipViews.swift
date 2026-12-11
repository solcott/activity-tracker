import SwiftUI

// Looking after trails as an organization (clubs/trail-stewards), as the shared UI lays it out: Manage club's Stewardship section (Your
// domain, Trails you look after, Who can post updates, and the muted note under them), the domain setup sheet Your domain opens, and the
// application form. What each says is Kotlin's (`ClubStewardTexts`, `StewardshipSection`, `DomainSetup`, `StewardshipApplicationState`).

/// Manage club's Stewardship section, for an organization club's owners and admins.
struct ClubStewardshipSection: View {
    let section: StewardshipSection
    let send: (any ClubSettingsEvent) -> Void
    @Environment(\.clock) private var clock

    var body: some View {
        let texts = ClubStewardTexts.shared
        Section {
            if let domain = section.domain {
                AppItemRow(
                    Text(texts.domainTitle), lines: [Text(section.domainLine)], leading: { EmptyView() },
                    trailing: { DomainBadge(domain: domain) })
            } else {
                AppListRow(
                    Text(texts.domainTitle), summary: Text(section.domainLine),
                    opens: {
                        send(ClubSettingsEvent.OpenDomainSetup.shared)
                    })
            }
            if section.staffOf != nil {
                AppListRow(
                    Text(section.organizationTitle), summary: Text(section.organizationLine),
                    opens: {
                        send(ClubSettingsEvent.OpenOrganization.shared)
                    })
            } else {
                AppItemRow(Text(section.organizationTitle), lines: [Text(section.organizationLine)])
            }
            AppItemRow(
                Text(texts.trailsTitle), lines: [Text(section.trailsLine(zone: clock.kotlinZone))],
                leading: { EmptyView() },
                trailing: {
                    if section.canApply {
                        AppSecondaryButton(.stewardApply, small: true) { send(ClubSettingsEvent.ApplyToSteward.shared) }
                    }
                }
            )
            .linesWarn(section.warns)
            AppItemRow(Text(texts.postersTitle), lines: [Text(texts.postersLine)])
        } header: {
            SectionHeader(Text(texts.sectionTitle))
        } footer: {
            Text(texts.sectionNote)
        }
    }
}

extension View {
    /// Shows the domain setup sheet over Manage club while it's open, SwiftUI's own, sending Close on a swipe down.
    func domainSetupSheet(_ setup: DomainSetup?, send: @escaping (any ClubSettingsEvent) -> Void) -> some View {
        sheet(isPresented: .shown(setup != nil) { send(ClubSettingsEvent.CloseDomainSetup.shared) }) {
            if let setup {
                DomainSetupSheetView(setup: setup, send: send)
            }
        }
    }
}

/// The domain setup sheet: Cancel and Use this domain (once a check finds it pointing at the club) in its bar, the title leading its
/// first section, since the long confirm leaves the bar no room for it; the domain, the TXT record to
/// add (selectable, to copy), Check and what it found.
struct DomainSetupSheetView: View {
    let setup: DomainSetup
    let send: (any ClubSettingsEvent) -> Void
    @State private var domain: TextFieldModel

    init(setup: DomainSetup, send: @escaping (any ClubSettingsEvent) -> Void) {
        self.setup = setup
        self.send = send
        _domain = State(initialValue: TextFieldModel(setup.domain))
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    VStack(alignment: .leading, spacing: 6) {
                        Text(ClubStewardTexts.shared.domainTitle).font(.title3.weight(.semibold))
                            .accessibilityAddTraits(.isHeader)
                        Text(setup.intro).font(.subheadline)
                    }
                }
                Section {
                    AppTextField(label: .stewardDomainField, model: domain, state: setup.domain, layout: .row)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .keyboardType(.URL)
                }
                Section {
                    LabeledContent {
                        Text(verbatim: setup.recordName).font(.body.monospaced()).textSelection(.enabled)
                    } label: {
                        Text(.stewardDomainRecordName)
                    }
                    LabeledContent {
                        Text(verbatim: setup.recordValue).font(.body.monospaced()).textSelection(.enabled)
                    } label: {
                        Text(.stewardDomainRecordValue)
                    }
                }
                Section {
                    HStack {
                        AppSecondaryButton(setup.check, small: true) { send(ClubSettingsEvent.CheckDomain.shared) }
                            .disabled(!setup.canCheck)
                        Spacer()
                        if setup.checking { AppProgress(small: true) }
                    }
                    if let result = setup.result {
                        Text(result).foregroundStyle(setup.ready == true ? AnyShapeStyle(.primary) : AnyShapeStyle(.error))
                    }
                }
                FormErrorSection(setup.error)
            }
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(.actionCancel) { send(ClubSettingsEvent.CloseDomainSetup.shared) }
                }
                ToolbarItem(placement: .confirmationAction) {
                    AppBarAction(setup.use, busy: setup.saving, smallSpinner: true, enabled: setup.canUse) {
                        send(ClubSettingsEvent.UseDomain.shared)
                    }
                }
            }
        }
    }
}

/// The stewardship application, over Manage club: Trails (the system's search over the name search, its results ticked when added, over
/// the trails added), Area (the map, with Use this area taking its view), then who the organization is, its relationship to the land
/// manager and a contact, with Submit in the publish bar at the bottom (`SaveBar(publishes:)`) and the note that the application is as readable as the club's page.
struct StewardshipApplicationView: View {
    let state: StewardshipApplicationState
    @State private var search: TextFieldModel
    @State private var about: TextFieldModel
    @State private var relationship: TextFieldModel
    @State private var contact: TextFieldModel
    @State private var jurisdiction: TextFieldModel
    @State private var areaMap = SegmentsMapMemory()

    init(state: StewardshipApplicationState) {
        self.state = state
        _search = State(initialValue: TextFieldModel(state.search))
        _about = State(initialValue: TextFieldModel(state.about))
        _relationship = State(initialValue: TextFieldModel(state.relationship))
        _contact = State(initialValue: TextFieldModel(state.contact))
        _jurisdiction = State(initialValue: TextFieldModel(state.jurisdiction))
    }

    var body: some View {
        Form {
            if state.needsClubSignIn {
                ClubSignInRows(signingIn: state.signingIn) { send(StewardshipApplicationEvent.SignInAsClub.shared) }
            }
            FormErrorSection(state.error)
            if state.landManager {
                // A land manager names its jurisdiction in place of trails; operators set its boundary (clubs/organization-accounts).
                Section {
                    AppTextField(label: state.jurisdictionLabel, model: jurisdiction, state: state.jurisdiction, layout: .row)
                } footer: {
                    Text(state.jurisdictionHelp)
                }
            } else {
                trailSections
            }
            Section {
                AppTextField(label: .stewardApplyAbout, model: about, state: state.about, layout: .multiline)
                AppTextField(label: .stewardApplyRelationship, model: relationship, state: state.relationship, layout: .multiline)
                AppTextField(label: .stewardApplyContact, model: contact, state: state.contact, layout: .row)
                    .textInputAutocapitalization(.never)
            } footer: {
                Text(state.visibleNote)
            }
        }
        .disabled(state.submitting)
        .saveBar(publishes: state) { send(StewardshipApplicationEvent.Submit.shared) }
        .pageTitle(Text(.stewardApplyTitle), subtitle: state.clubName.isEmpty ? nil : Text(verbatim: state.clubName))
    }

    /// Trails (the search, its results, the trails added) and Area, which a steward's application asks for.
    @ViewBuilder private var trailSections: some View {
        Section {
            AppTextField(label: .stewardApplySearch, model: search, state: state.search, layout: .row)
                .textInputAutocapitalization(.never)
            trailRows(state.shownResults)
        } header: {
            SectionHeader(.stewardApplyTrails)
        }
        let picked = state.shownPicked
        if !picked.isEmpty {
            Section {
                trailRows(picked)
            }
        }
        Section {
            SegmentsMapView(
                map: state.areaMap, camera: nil, memory: areaMap,
                onViewport: { send(StewardshipApplicationEvent.ViewportChanged(viewport: $0)) }, onSelect: { _ in }
            )
            .frame(height: 220)
            .listRowInsets(EdgeInsets())
            HStack {
                Text(state.areaLine).font(.subheadline).foregroundStyle(.secondary)
                Spacer()
                if state.area != nil {
                    Button {
                        send(StewardshipApplicationEvent.ClearArea.shared)
                    } label: {
                        Text(.stewardClearArea)
                    }
                    .buttonStyle(.borderless)
                }
                AppSecondaryButton(.stewardUseArea, small: true) { send(StewardshipApplicationEvent.UseArea.shared) }
                    .disabled(state.viewport == nil)
            }
        } header: {
            SectionHeader(.stewardApplyArea)
        }
    }

    /// Trails as rows, each ticked while added; a tap adds or removes it.
    private func trailRows(_ trails: [ApplicationTrail]) -> some View {
        ForEach(trails, id: \.uri) { trail in
            AppCheckRow(checked: trail.picked) {
                send(StewardshipApplicationEvent.TogglePick(trail: trail))
            } label: {
                VStack(alignment: .leading, spacing: 2) {
                    Text(verbatim: trail.name)
                    if let line = trail.line {
                        Text(line).font(.footnote).foregroundStyle(.secondary)
                    }
                }
            }
        }
    }

    private func send(_ event: any StewardshipApplicationEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Application") {
        SamplePages(Samples.stewardshipApplication) { StewardshipApplicationView(state: $0) }
    }
#endif
