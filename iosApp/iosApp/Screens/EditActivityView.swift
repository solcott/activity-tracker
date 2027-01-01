import SwiftUI

/// Editing the athlete's activity (DESIGN.md "Edit activity"; feed/activity-visibility), a grouped form over the states
/// `EditActivityPresenter` publishes, in three headed sections by what each changes: About it (the sport, a manual entry's date and figures, title and description, a
/// climb's crag and its ticks (the Routes strip and its tick sheet), a workout's sets, photos, gear and a dive's site, each a strip folded to one line), Who sees it (the activity's audience, then each detail category with its
/// mark, each opening to its choices) and The recording (Trim, Combine and People, unavailable under "Save your changes first" while
/// anything is unsaved, and Leave out of leaderboards). Save sits in `SaveBar`, naming what changed: at the bottom, or once a side pane fits
/// (`SidePane`) at the top of a 400-point pane beside the form, over the activity as its audience will see it. Cancel leads the bar,
/// since leaving asks first when something changed (the stack's own back would leave without asking). Saving asks first when it would
/// narrow a Public activity or widen its core charts, as the shared form does. What follows a rule is Kotlin's (`EditActivityTexts`).
struct EditActivityView: View {
    let state: EditActivityState
    /// The strip open when the form first shows ("crag" for the Crag strip, "venue" for Venue, "routes" for Routes, "sets" for Sets, "lengths" for Lengths, "when" and
    /// "figures" for a manual entry's), for previews and snapshots; nil, as the app opens it.
    var openStrip: String?

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadActivity, retry: { send(EditActivityEvent.Retry.shared) }) {
            if let details = state.details, let sport = state.sport {
                FormWithSaveBar(mentions: details.mentions) {
                    EditActivityForm(state: state, details: details, sport: sport, open: openStrip)
                } bar: { inPane in
                    // The reminder of photos with no description sits directly above Save (feed/photo-descriptions).
                    if inPane {
                        PhotoReminderNote(descriptions: details.descriptions)
                    } else if details.descriptions.remind {
                        PhotoReminderNote(descriptions: details.descriptions).padding([.horizontal, .bottom], 16)
                    }
                    SaveBar(changes: state, inPane: inPane) { send(EditActivityEvent.Save.shared) }
                    if inPane, let preview = state.preview {
                        EditPreviewCard(preview: preview)
                    }
                }
            }
        }
        .unsavedEditor(title: Text(.editActivityTitle), form: state)
        .alert(
            Text(.activityVisibilityNarrowingTitle),
            isPresented: .shown(state.confirmNarrowing) { send(EditActivityEvent.CancelNarrowing.shared) }
        ) {
            Button(.activityVisibilityNarrowingConfirm) { send(EditActivityEvent.ConfirmNarrowing.shared) }
            if state.offersPostDelete {
                Button(.activityVisibilityNarrowingDeletePost, role: .destructive) {
                    send(EditActivityEvent.ConfirmNarrowingDeletingPost.shared)
                }
            }
            Button(.actionCancel, role: .cancel) {}
        } message: {
            Text(EditActivityTexts.shared.narrowingBody(state: state))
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

    init(state: EditActivityState, details: ActivityDetailsFields, sport: ActivityTypeField, open: String? = nil) {
        self.state = state
        self.details = details
        self.sport = sport
        _open = State(initialValue: open)
    }
    @Environment(\.stats) private var stats

    private static let sportStrip = "sport"
    private static let whenStrip = "when"
    private static let figuresStrip = "figures"
    private static let titleStrip = "title"
    private static let photosStrip = "photos"
    private static let diveSiteStrip = "diveSite"
    private static let diveStrip = "dive"
    private static let cragStrip = "crag"
    private static let venueStrip = "venue"
    private static let poolStrip = "pool"
    private static let lengthsStrip = "lengths"
    private static let routesStrip = "routes"
    private static let setsStrip = "sets"
    private static let activityStrip = "activity"

    var body: some View {
        let enabled = !state.saving
        let type = sport.selected
        Form {
            FormFailureSection(state.error, notice: state.signInAgainNotice) { state.eventSink(EditActivityEvent.SignInAgain.shared) }
            Section {
                ActivityFormSportStrip(
                    sport: ActivityFormSport(summary: LabelText.shared.activityType(type: type), type: type) {
                        ActivityTypeRow(field: sport, enabled: enabled)
                    },
                    isOpen: .strip(Self.sportStrip, of: $open), enabled: enabled)
                // A manual entry's date and figures, after its sport (record/manual-entry), or what of a recording's can be
                // corrected (feed/time-correction, feed/figure-corrections).
                if let entry = state.entry {
                    if entry.offersWhen {
                        EntryWhenStrip(fields: entry, isOpen: .strip(Self.whenStrip, of: $open), enabled: enabled)
                    }
                    if entry.offersFigures {
                        EntryFiguresStrip(fields: entry, isOpen: .strip(Self.figuresStrip, of: $open), enabled: enabled)
                    }
                }
                ActivityFormTitleStrip(
                    title: state.title, titleHint: LabelText.shared.activityType(type: type), details: details,
                    isOpen: Binding(
                        get: { open == Self.titleStrip || state.keepsTitleOpen },
                        set: { open = $0 ? Self.titleStrip : nil }),
                    enabled: enabled)
                // A climb's crag, after its title (sites/crags).
                if let crag = state.crag {
                    ActivityFormCragStrip(field: crag, isOpen: .strip(Self.cragStrip, of: $open), enabled: enabled)
                }
                // An indoor session's venue, after its title (sites/venues).
                if let venue = state.venue {
                    ActivityFormVenueStrip(field: venue, isOpen: .strip(Self.venueStrip, of: $open), enabled: enabled)
                }
                // A typed swim's pool and lengths (record/manual-entry).
                if let pool = state.entry?.pool {
                    ActivityFormPoolStrip(field: pool, isOpen: .strip(Self.poolStrip, of: $open), enabled: enabled)
                }
                // A recorded swim's lengths (feed/length-editor).
                if let lengths = state.lengths {
                    ActivityFormLengthsStrip(field: lengths, isOpen: .strip(Self.lengthsStrip, of: $open), enabled: enabled)
                }
                // An outdoor climb's ticks, under Crag (climbing/route-ticks).
                if let ticks = state.ticks {
                    ActivityFormTicksStrip(field: ticks, isOpen: .strip(Self.routesStrip, of: $open), enabled: enabled)
                }
                // A workout's sets, after its title and place (feed/set-editor).
                if let sets = state.sets {
                    ActivityFormSetsStrip(field: sets, isOpen: .strip(Self.setsStrip, of: $open), enabled: enabled)
                }
                ActivityFormPhotosStrip(fields: details, isOpen: .strip(Self.photosStrip, of: $open), enabled: enabled)
                if let gear = state.gear {
                    ActivityFormGearStrip(gear: gear, enabled: enabled)
                }
                if let site = details.diveSite {
                    ActivityFormDiveSiteStrip(site: site, isOpen: .strip(Self.diveSiteStrip, of: $open), enabled: enabled)
                }
                // A dive's figures and tanks (feed/dive-editor).
                if let dive = state.dive {
                    ActivityFormDiveStrip(field: dive, isOpen: .strip(Self.diveStrip, of: $open), enabled: enabled)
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
            ChoiceStripRow(
                title: Text(texts.activityAudienceTitle), summary: nil,
                options: texts.activityOptions(fields: fields), selected: fields.activity, enabled: canChoose,
                isOpen: .strip(Self.activityStrip, of: $open), note: fields.unseenMentions
            ) {
                AudienceMark(visibility: fields.activity)
            } choose: {
                fields.eventSink(VisibilityEvent.ActivityChanged(visibility: $0))
            }
            .announcesUnseenMentions(fields, shown: open == Self.activityStrip)
            ForEach(categories, id: \.category) { category in
                ChoiceStripRow(
                    title: Text(VisibilityTexts.shared.categoryName(fields: fields, category: category.category)), summary: nil,
                    options: texts.categoryOptions(fields: fields), selected: category.visibility, enabled: canChoose,
                    isOpen: .strip("category:" + category.category, of: $open),
                    help: VisibilityTexts.shared.categoryHelp(category: category.category)
                ) {
                    AudienceMark(visibility: category.visibility)
                } choose: {
                    fields.eventSink(VisibilityEvent.CategoryChanged(category: category.category, visibility: $0))
                }
            }
            // Offered to an athlete in a club, or while the activity is kept off (clubs/club-feed); saved with the rest.
            ClubsShownToggle(fields: fields, enabled: enabled)
        } header: {
            SectionHeader(Text(texts.audienceTitle))
        } footer: {
            VStack(alignment: .leading, spacing: 4) {
                KeptPublicNote(fields: fields)
                Text(VisibilityTexts.shared.activityNote(fields: fields))
                // A change saved earlier returns at once; until it's sent, say so.
                if state.visibilityWaiting {
                    Text(texts.visibilityWaiting)
                }
            }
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
                SettingSwitchRow(
                    title: Text(.editLeaderboardExclusion), isOn: excluded, enabled: enabled, note: Text(.editLeaderboardExclusionHelp)
                ) { send(EditActivityEvent.LeaderboardExclusionChanged(excluded: $0)) }
            }
        } header: {
            SectionHeader(Text(texts.recordingTitle))
        } footer: {
            if recording?.locked == true {
                Text(texts.saveFirst)
            }
        }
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
                    FigureRow(preview.stats(units: stats.units), spacing: 16)
                }
                .padding(16)
            }
            .background(Color(.tertiarySystemFill))
            .tileShape()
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
