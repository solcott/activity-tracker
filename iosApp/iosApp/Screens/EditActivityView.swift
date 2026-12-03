import SwiftUI

/// Editing the athlete's activity (DESIGN.md "Edit activity"; feed/activity-visibility), a grouped form over the states
/// `EditActivityPresenter` publishes, in three headed sections by what each changes: About it (the sport, title and description, photos,
/// gear and a dive's site, each a strip folded to one line), Who sees it (the activity's audience, then each detail category with its
/// mark, each opening to its choices) and The recording (Trim, Combine and People, unavailable under "Save your changes first" while
/// anything is unsaved, and Leave out of leaderboards). Save sits in `SaveBar`, naming what changed: at the bottom, or from 840 points at
/// a regular width at the top of a 400-point pane beside the form, over the activity as its audience will see it. Cancel leads the bar,
/// since leaving asks first when something changed (the stack's own back would leave without asking). Saving asks first when it would
/// narrow a Public activity or widen its core charts, as the shared form does. What follows a rule is Kotlin's (`EditActivityTexts`).
struct EditActivityView: View {
    let state: EditActivityState

    @Environment(\.horizontalSizeClass) private var sizeClass

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadActivity, retry: { send(EditActivityEvent.Retry.shared) }) {
            if let details = state.details, let sport = state.sport {
                GeometryReader { geometry in
                    if sizeClass == .regular && geometry.size.width >= 840 {
                        HStack(alignment: .top, spacing: 0) {
                            EditActivityForm(state: state, details: details, sport: sport)
                            ScrollView {
                                VStack(alignment: .leading, spacing: 12) {
                                    saveBar(inPane: true)
                                    if let preview = state.preview {
                                        EditPreviewCard(preview: preview)
                                    }
                                }
                                .padding(16)
                            }
                            .frame(width: 400)
                            .background(Color(.systemGroupedBackground))
                        }
                    } else {
                        EditActivityForm(state: state, details: details, sport: sport)
                            .safeAreaInset(edge: .bottom, spacing: 0) { saveBar(inPane: false) }
                    }
                }
            }
        }
        .pageTitle(Text(.editActivityTitle), canGoBack: false)
        .appToolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button(.actionCancel) { send(EditActivityEvent.Back.shared) }
            }
        }
        .alert(
            Text(.editDiscardTitle),
            isPresented: .shown(state.confirmDiscard) { send(EditActivityEvent.KeepEditing.shared) }
        ) {
            Button(.editDiscard, role: .destructive) { send(EditActivityEvent.Discard.shared) }
            Button(.actionCancel, role: .cancel) {}
        } message: {
            Text(.editDiscardMessage)
        }
        .alert(
            Text(.activityVisibilityNarrowingTitle),
            isPresented: .shown(state.confirmNarrowing) { send(EditActivityEvent.CancelNarrowing.shared) }
        ) {
            Button(.activityVisibilityNarrowingConfirm) { send(EditActivityEvent.ConfirmNarrowing.shared) }
            Button(.actionCancel, role: .cancel) {}
        } message: {
            Text(.activityVisibilityNarrowingBody)
        }
        .alert(
            Text(.coreChartsWideningTitle),
            isPresented: .shown(state.confirmCoreCharts != nil) { send(EditActivityEvent.CancelCoreCharts.shared) },
            presenting: state.confirmCoreCharts
        ) { _ in
            Button(.coreChartsWideningConfirm) { send(EditActivityEvent.ConfirmCoreCharts.shared) }
            Button(.actionCancel, role: .cancel) {}
        } message: { visibility in
            Text(EditActivityTexts.shared.coreChartsBody(visibility: visibility))
        }
    }

    private func saveBar(inPane: Bool) -> some View {
        SaveBar(
            title: Text(state.changesTitle), line: Text(state.changesLine), saveLabel: LabelText.shared.save(saving: state.saving),
            enabled: state.canSave, inPane: inPane
        ) {
            send(EditActivityEvent.Save.shared)
        }
    }

    private func send(_ event: any EditActivityEvent) {
        state.eventSink(event)
    }
}

/// The loaded form, made once the activity's fields exist, so its text fields follow them from the start. One strip is open at a time
/// across the page; a title or description past its limit keeps its strip open, so what holds Save back stays in view.
private struct EditActivityForm: View {
    let state: EditActivityState
    let details: ActivityDetailsFields
    let sport: ActivityTypeField

    @State private var open: String?
    @Environment(\.stats) private var stats

    private static let sportStrip = "sport"
    private static let titleStrip = "title"
    private static let photosStrip = "photos"
    private static let diveSiteStrip = "diveSite"
    private static let activityStrip = "activity"

    var body: some View {
        let enabled = !state.saving
        let type = sport.selected
        Form {
            FormErrorSection(state.error)
            Section {
                ActivityFormSportStrip(
                    sport: ActivityFormSport(summary: LabelText.shared.activityType(type: type), type: type) {
                        ActivityTypeRow(field: sport, enabled: enabled)
                    },
                    isOpen: binding(Self.sportStrip), enabled: enabled)
                ActivityFormTitleStrip(
                    title: state.title, titleHint: LabelText.shared.activityType(type: type), details: details,
                    isOpen: Binding(
                        get: { open == Self.titleStrip || !state.textsFit }, set: { open = $0 ? Self.titleStrip : nil }),
                    enabled: enabled, withDiveSite: false)
                ActivityFormPhotosStrip(fields: details, isOpen: binding(Self.photosStrip), enabled: enabled)
                if let gear = state.gear {
                    ActivityFormGearStrip(gear: gear, enabled: enabled)
                }
                if let site = details.diveSite {
                    ActivityFormDiveSiteStrip(site: site, isOpen: binding(Self.diveSiteStrip), enabled: enabled)
                }
            } header: {
                SectionHeader(Text(EditActivityTexts.shared.aboutTitle))
            }
            if let visibility = state.visibility {
                audience(visibility, enabled: enabled)
            }
            if state.showsRecording {
                recording(enabled: enabled)
            }
            if state.saving {
                FormProgressSection()
            }
        }
        .stripMotion(open)
    }

    /// Who sees it: the activity's audience, then a strip per detail category with its audience mark, each opening to its choices.
    private func audience(_ fields: VisibilityFields, enabled: Bool) -> some View {
        let texts = EditActivityTexts.shared
        let canChoose = enabled && fields.canChoose
        let categories = fields.categories.elements(as: CategoryVisibility.self)
        return Section {
            DisclosureGroup(isExpanded: binding(Self.activityStrip)) {
                ChoiceList(
                    Text(texts.activityAudienceTitle), options: texts.activityOptions(fields: fields),
                    selected: fields.activity, enabled: canChoose
                ) {
                    fields.eventSink(VisibilityEvent.ActivityChanged(visibility: $0))
                }
            } label: {
                StripLabel(Text(texts.activityAudienceTitle), summary: Text(LabelText.shared.visibility(visibility: fields.activity)))
            }
            ForEach(categories, id: \.category) { category in
                let name = VisibilityTexts.shared.categoryName(fields: fields, category: category.category)
                DisclosureGroup(isExpanded: binding("category:" + category.category)) {
                    if let help = VisibilityTexts.shared.categoryHelp(category: category.category) {
                        Text(help).font(.footnote).foregroundStyle(.secondary)
                    }
                    ChoiceList(
                        Text(name), options: texts.categoryOptions(fields: fields),
                        selected: category.visibility, enabled: canChoose
                    ) {
                        fields.eventSink(VisibilityEvent.CategoryChanged(category: category.category, visibility: $0))
                    }
                } label: {
                    StripLabel(Text(name), summary: nil) {
                        AudienceMark(
                            audience: VisibilityTexts.shared.mark(visibility: category.visibility),
                            description: VisibilityTexts.shared.markDescription(visibility: category.visibility),
                            icon: VisibilityTexts.shared.markIcon(visibility: category.visibility))
                    }
                }
            }
            // Offered to an athlete in a club, or while the activity is kept off (clubs/club-feed); saved with the rest.
            if let shown = fields.clubsShown {
                Toggle(isOn: Binding(get: { shown }, set: { fields.eventSink(VisibilityEvent.ClubsShownChanged(shown: $0)) })) {
                    Text(ActivityFormTexts.shared.clubsShownTitle)
                    Text(ActivityFormTexts.shared.clubsShownHelp)
                }
                .disabled(!enabled)
            }
        } header: {
            SectionHeader(Text(texts.audienceTitle))
        } footer: {
            Text(VisibilityTexts.shared.activityNote(fields: fields))
        }
    }

    /// The recording: Trim, Combine and People where offered, each with its state on one line, unavailable under "Save your changes
    /// first" while anything is unsaved, then the leaderboards switch.
    private func recording(enabled: Bool) -> some View {
        let texts = EditActivityTexts.shared
        let recording = state.recording
        let rowsEnabled = enabled && recording?.locked != true
        return Section {
            if let recording {
                if recording.offersTrim {
                    AppListRow(
                        Text(texts.trimTitle), summary: Text(recording.trimSummary(units: stats.units)),
                        opens: {
                            send(EditActivityEvent.OpenTrim.shared)
                        }
                    )
                    .disabled(!rowsEnabled)
                }
                if recording.offersCombine {
                    AppListRow(
                        Text(texts.combineTitle), summary: recording.combineSummary().map { Text($0) },
                        opens: {
                            send(EditActivityEvent.OpenCombine.shared)
                        }
                    )
                    .disabled(!rowsEnabled)
                }
                if recording.offersPeople {
                    AppListRow(
                        Text(texts.peopleTitle), summary: recording.peopleSummary().map { Text($0) },
                        opens: {
                            send(EditActivityEvent.OpenPeople.shared)
                        }
                    )
                    .disabled(!rowsEnabled)
                }
            }
            if let excluded = state.leaderboardExclusion {
                Toggle(
                    isOn: Binding(get: { excluded }, set: { send(EditActivityEvent.LeaderboardExclusionChanged(excluded: $0)) })
                ) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(.editLeaderboardExclusion)
                        Text(.editLeaderboardExclusionHelp).font(.footnote).foregroundStyle(.secondary)
                    }
                }
                .disabled(!enabled)
            }
        } header: {
            SectionHeader(Text(texts.recordingTitle))
        } footer: {
            if recording?.locked == true {
                Text(texts.saveFirst)
            }
        }
    }

    private func binding(_ strip: String) -> Binding<Bool> {
        Binding(get: { open == strip }, set: { open = $0 ? strip : nil })
    }

    private func send(_ event: any EditActivityEvent) {
        state.eventSink(event)
    }
}

/// The activity as its audience will see it, in a wide page's pane: its map while Map is as wide as the activity, when it started while
/// Start time is, its title and its first three figures (`EditPreview`).
private struct EditPreviewCard: View {
    let preview: EditPreview

    @Environment(\.clock) private var clock
    @Environment(\.stats) private var stats

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            SectionHeader(Text(preview.heading))
            VStack(alignment: .leading, spacing: 0) {
                if let map = preview.routeMap {
                    RouteMapView(map: map, height: 160)
                }
                VStack(alignment: .leading, spacing: 8) {
                    if let start = preview.start(now: clock.now, zone: clock.kotlinZone) {
                        clock.text(start).font(.footnote).foregroundStyle(.secondary)
                    }
                    Text(preview.title()).font(.headline)
                    HStack(alignment: .top, spacing: 16) {
                        let figures = preview.stats(units: stats.units)
                        ForEach(figures.indices, id: \.self) { index in
                            StatBlock(value: Text(figures[index].value), label: Text(figures[index].label), alignment: .leading)
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }
                    }
                }
                .padding(16)
            }
            .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
        }
    }
}

#if DEBUG
    #Preview("Edit activity") {
        SamplePages(Samples.editActivity) { state in NavigationStack { EditActivityView(state: state) } }
    }

    #Preview("Edit activity, beyond loading") {
        SamplePages(Samples.editActivityVariants) { state in NavigationStack { EditActivityView(state: state) } }
    }
#endif
