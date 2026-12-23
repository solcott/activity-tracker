import IosShell
import SwiftUI

/// New event and Edit event (clubs/club-events, design "New event"), a grouped form over the states `ClubEventEditPresenter` publishes, as
/// the shared form lays it out: what (title, kind, sport, description), when (date, start, duration, weekly for a new event), where (a place
/// search, its pin on the map, the meeting point's name and its zone, muted until asked to change, the route and the cap), the pace groups
/// and, for a race organizer's club, the Race card with its Course closures sheet, with the Save bar naming what it posts. A date of a series asks which dates Save
/// changes; an organiser whose session predates events signs in as the club first. What it says is Kotlin's (`ClubEventEditState`).
struct ClubEventEditView: View {
    let state: ClubEventEditState

    var body: some View {
        Group {
            ContentStateView(state.content, errorKind: .LoadClubEvent, retry: { state.eventSink(ClubEventEditEvent.Retry.shared) }) {
                ClubEventEditForm(state: state)
            }
        }
        .pageTitle(Text(state.pageTitle))
        .saveBar(publishes: state) { state.eventSink(ClubEventEditEvent.Save.shared) }
        .alert(Text(.clubEventScopeTitle), isPresented: .shown(state.askingScope) { scope(nil) }) {
            scopeButtons
        }
    }

    /// This event, then This and following, as Kotlin orders them; Cancel closes the question without saving.
    @ViewBuilder private var scopeButtons: some View {
        let labels: [any AppText] = state.scopeLabels.elements(as: (any AppText).self)
        ForEach(labels.indices, id: \.self) { (index: Int) in
            Button {
                scope(index == 1)
            } label: {
                Text(labels[index])
            }
        }
        Button(.actionCancel, role: .cancel) {}
    }

    private func scope(_ following: Bool?) {
        state.eventSink(ClubEventEditEvent.ScopeChosen(following: following))
    }
}

/// The loaded form, made once the edited event's fields exist, so its text fields follow them from the start.
private struct ClubEventEditForm: View {
    let state: ClubEventEditState
    @State private var title: TextFieldModel
    @State private var about: TextFieldModel
    @State private var meetingName: TextFieldModel
    @State private var placeQuery: TextFieldModel
    @State private var courseQuery: TextFieldModel
    /// The Race card's open strip, Course or Window; a course search under way opens Course where it is, as the shared card does.
    @State private var raceStrip: String?
    /// Whether the zone's picker shows: the zone reads as a muted line until the organiser asks to change it.
    @State private var changingZone = false
    @Environment(\.stats) private var stats
    @Environment(\.clock) private var clock
    @Environment(\.calendar) private var calendar

    init(state: ClubEventEditState) {
        self.state = state
        _title = State(initialValue: TextFieldModel(state.title))
        _about = State(initialValue: TextFieldModel(state.about))
        _meetingName = State(initialValue: TextFieldModel(state.meetingName))
        _placeQuery = State(initialValue: TextFieldModel(state.placeSearch.query))
        _courseQuery = State(initialValue: TextFieldModel(state.courseSearch))
        let typed = !state.courseSearch.value.trimmingCharacters(in: .whitespaces).isEmpty
        let searching = typed || !state.courseResults.elements(as: RaceCourseField.self).isEmpty
        _raceStrip = State(initialValue: searching ? Self.course : nil)
    }

    var body: some View {
        Form {
            if state.needsClubSignIn {
                ClubSignInRows(signingIn: state.saving) { send(ClubEventEditEvent.SignInAsClub.shared) }
            }
            FormErrorSection(state.error)
            what
            when
            whereSection
            paceGroups
            if state.offersRace {
                raceCard
            }
        }
        .sheet(isPresented: .shown(state.raceOn && state.grantSheetOpen) { send(ClubEventEditEvent.CloseCourseGrant.shared) }) {
            CourseGrantSheetView(state: state)
        }
    }

    private static let course = "course"
    private static let window = "window"

    /// The Race card (clubs/race-events, design 4A), for organisers of a race organizer's club on a workout with a sport: "This is a race",
    /// then, while it's on, Course (the segments in order, each moved or removed from its menu, and a search adding the event's sport's
    /// segments at the end) and Window (when racing opens and closes, on the event's clock), each a strip opening in place, then Course
    /// closures, opening its sheet.
    private var raceCard: some View {
        let texts = RaceTexts.shared
        return Section {
            SettingSwitchRow(title: Text(texts.thisIsARace), isOn: state.race, note: Text(texts.thisIsARaceLine)) {
                send(ClubEventEditEvent.RaceChanged(race: $0))
            }
            if state.raceOn {
                DisclosureGroup(isExpanded: .strip(Self.course, of: $raceStrip)) {
                    courseRows
                } label: {
                    StripLabel(Text(texts.course), summary: Text(state.courseSummary))
                }
                DisclosureGroup(isExpanded: .strip(Self.window, of: $raceStrip)) {
                    windowPoint(end: false)
                    windowPoint(end: true)
                    Text(clock.string(state.zoneLine)).font(.footnote).foregroundStyle(.secondary)
                } label: {
                    StripLabel(Text(texts.window), summary: Text(verbatim: clock.string(state.windowSummary)))
                }
                courseClosuresRow
            }
        }
        .stripMotion(raceStrip)
    }

    /// Course closures (segments/trail-updates): the grant's state as a badge, or verify first in its place; it opens the sheet.
    private var courseClosuresRow: some View {
        AppListRow(opens: { send(ClubEventEditEvent.OpenCourseGrant.shared) }) {
            StripLabel(Text(CourseGrantTexts.shared.title), summary: state.grantRowLine.map { Text($0) }) {
                if !state.grantNeedsVerifying {
                    StatusBadge(mark: state.grantBadge)
                }
            }
        }
    }

    /// The course in race order, each with Move up, Move down and Remove in its menu and as VoiceOver's actions, then the search adding
    /// segments at its end, with what it found.
    @ViewBuilder private var courseRows: some View {
        let texts = RaceTexts.shared
        let course = state.course.elements(as: RaceCourseField.self)
        ForEach(Array(course.enumerated()), id: \.element.uri) { (index: Int, segment: RaceCourseField) in
            AppItemRow(Text(verbatim: segment.name), lines: [Text(segment.length(units: stats.units))]) {
                RacePosition(index: index)
            } trailing: {
                Menu {
                    courseActions(segment, at: index)
                } label: {
                    Image(.more).accessibilityLabel(Text(verbatim: segment.name))
                }
            }
            .accessibilityActions { courseActions(segment, at: index) }
        }
        if state.canAddCourse {
            AppTextField(
                label: texts.courseSearch, model: courseQuery, state: state.courseSearch, layout: .row,
                options: TextFieldOptions(autocorrection: false, submitLabel: .search))
            if state.courseSearching {
                AppProgress(small: true).frame(maxWidth: .infinity)
            }
            if let note = state.courseSearchNote {
                Text(note).font(.footnote).foregroundStyle(.secondary)
            }
            ForEach(state.courseResults.elements(as: RaceCourseField.self), id: \.uri) { found in
                Button {
                    send(ClubEventEditEvent.AddCourseSegment(uri: found.uri))
                } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(verbatim: found.name).foregroundStyle(.primary)
                            Text(found.length(units: stats.units)).font(.footnote).foregroundStyle(.secondary)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        Image(.add).foregroundStyle(.tint)
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Text(texts.add(name: found.name)))
            }
        }
    }

    /// A course segment's Move up and Move down where it can move, and Remove, each said with its name.
    @ViewBuilder private func courseActions(_ segment: RaceCourseField, at index: Int) -> some View {
        let texts = RaceTexts.shared
        if state.canMoveUp(index: Int32(index)) {
            Button {
                send(ClubEventEditEvent.MoveCourseSegment(index: Int32(index), up: true))
            } label: {
                Text(texts.moveUp(name: segment.name))
            }
        }
        if state.canMoveDown(index: Int32(index)) {
            Button {
                send(ClubEventEditEvent.MoveCourseSegment(index: Int32(index), up: false))
            } label: {
                Text(texts.moveDown(name: segment.name))
            }
        }
        Button(role: .destructive) {
            send(ClubEventEditEvent.RemoveCourseSegment(index: Int32(index)))
        } label: {
            Text(texts.remove(name: segment.name))
        }
    }

    /// When racing opens, or closes when `end`: its day and its time on the event's clock.
    @ViewBuilder private func windowPoint(end: Bool) -> some View {
        let texts = RaceTexts.shared
        DatePicker(
            selection: .day(end ? state.windowEndDate : state.windowStartDate, in: calendar) {
                send(ClubEventEditEvent.WindowDateChanged(end: end, date: $0))
            },
            displayedComponents: .date
        ) {
            Text(end ? texts.windowEnds : texts.windowStarts)
        }
        AppPickerRow(
            AppStrings.string(end ? texts.windowEnds : texts.windowStarts),
            selection: Binding(
                get: { end ? state.windowEndMinute : state.windowStartMinute },
                set: { send(ClubEventEditEvent.WindowTimeChanged(end: end, minuteOfDay: $0)) }),
            options: state.startOptions.map { Int32($0) }
        ) { clock.string(state.startLabel(minuteOfDay: $0)) }
    }

    private var what: some View {
        Section {
            AppTextField(label: .clubEventFieldTitle, model: title, state: state.title, layout: .row)
            if state.showsKind {
                AppPickerRow(
                    String(localized: .clubEventFieldKind),
                    selection: Binding(get: { state.kind }, set: { send(ClubEventEditEvent.KindChanged(kind: $0)) }),
                    options: state.kindOptions.elements(as: String.self)
                ) { AppStrings.string(ClubEventTexts.shared.kind(kind: $0)) }
            }
            AppPickerRow(
                String(localized: .clubEventFieldSport),
                selection: Binding(get: { state.sportGroup }, set: { send(ClubEventEditEvent.SportChanged(sport: $0)) }),
                options: state.sportOptions.elements(as: String.self).map { Optional($0) }
            ) { sport in
                // No sport yet shows nothing chosen, as the shared form does; a workout asks for one before Save.
                sport.map { AppStrings.string(SegmentTexts.shared.sportGroup(sport: $0)) } ?? ""
            }
            AppTextField(label: .clubEventFieldDescription, model: about, state: state.about, layout: .multiline)
        }
    }

    private var when: some View {
        Section {
            DatePicker(
                selection: .day(state.date, in: calendar) { send(ClubEventEditEvent.DateChanged(date: $0)) },
                displayedComponents: .date
            ) {
                Text(.clubEventFieldDate)
            }
            AppPickerRow(
                String(localized: .clubEventFieldStart),
                selection: Binding(get: { state.startMinute }, set: { send(ClubEventEditEvent.StartChanged(minuteOfDay: $0)) }),
                options: state.startOptions.map { Int32($0) }
            ) { clock.string(state.startLabel(minuteOfDay: $0)) }
            AppPickerRow(
                String(localized: .clubEventFieldDuration),
                selection: Binding(get: { state.durationMinutes }, set: { send(ClubEventEditEvent.DurationChanged(minutes: $0)) }),
                options: state.durationOptions.map { Int32($0) }
            ) { AppStrings.string(state.durationLabel(minutes: $0)) }
            if state.offersWeekly {
                SettingSwitchRow(title: Text(.clubEventFieldWeekly), isOn: state.weekly, note: Text(.clubEventFieldWeeklyLine)) {
                    send(ClubEventEditEvent.WeeklyChanged(weekly: $0))
                }
            }
        } header: {
            SectionHeader(.clubEventFieldWhen)
        }
    }

    private var whereSection: some View {
        let places = state.placeSearch.places.elements(as: PlaceView.self)
        let routes = state.routes.elements(as: EventRouteChoice.self)
        return Section {
            AppTextField(
                label: .clubEventFieldPlaceSearch, model: placeQuery, state: state.placeSearch.query, layout: .row,
                options: TextFieldOptions(autocorrection: false, submitLabel: .search))
            ForEach(Array(places.enumerated()), id: \.offset) { index, place in
                Button {
                    state.placeSearch.eventSink(PlaceSearchEvent.Choose(index: Int32(index)))
                } label: {
                    Text(verbatim: place.name).frame(maxWidth: .infinity, alignment: .leading)
                }
                .buttonStyle(.plain)
            }
            if let pin = state.pin {
                MeetingPointMap(at: pin, span: 500, height: 160).listRowInsets(EdgeInsets())
            }
            AppTextField(label: .clubEventFieldMeetingName, model: meetingName, state: state.meetingName, layout: .row)
            if changingZone {
                AppPickerRow(
                    String(localized: .clubEventFieldZone),
                    selection: Binding(get: { state.timeZone }, set: { send(ClubEventEditEvent.ZoneChanged(zone: $0)) }),
                    options: state.zones.elements(as: String.self)
                ) { $0 }
            } else {
                HStack {
                    Text(clock.string(state.zoneLine)).font(.footnote).foregroundStyle(.secondary)
                    Spacer()
                    Button(.clubEventZoneChange) { changingZone = true }.font(.footnote)
                }
            }
            AppPickerRow(
                String(localized: .clubEventFieldRoute),
                selection: Binding(get: { state.route?.uri }, set: { send(ClubEventEditEvent.RouteChosen(uri: $0)) }),
                options: [nil] + routes.map { Optional($0.uri) }
            ) { uri in
                routes.first { $0.uri == uri }?.name ?? AppStrings.string(state.routeNone)
            }
            AppPickerRow(
                String(localized: .clubEventFieldCap),
                selection: Binding(
                    get: { state.cap },
                    set: { send(ClubEventEditEvent.CapChanged(cap: $0)) }),
                options: capChoices
            ) { (cap: Int32?) -> String in
                AppStrings.string(state.capChoice(cap: cap))
            }
        } header: {
            SectionHeader(.clubEventFieldMeetingPoint)
        } footer: {
            // The zone shows in its own row above, muted, so the footer carries only the search's credit.
            if let attribution = state.placeSearch.shownAttribution {
                Text(verbatim: attribution)
            }
        }
    }

    /// No cap, then the caps Kotlin offers.
    private var capChoices: [Int32?] {
        [nil] + state.capOptions.map { Int32($0) }
    }

    /// The pace groups, each a section of its own (its name, its pace and Remove) under one heading, then Add while fewer than the most.
    @ViewBuilder private var paceGroups: some View {
        let groups = state.paceGroups.elements(as: PaceGroupField.self)
        let paces: [Int32?] = [nil] + state.paceOptions(units: stats.units).map { Int32($0) }
        ForEach(Array(groups.enumerated()), id: \.element.id) { (index: Int, group: PaceGroupField) in
            Section {
                PaceGroupRow(group: group) {
                    AppPickerRow(
                        String(localized: .clubEventFieldPace),
                        selection: Binding(
                            get: { group.pace },
                            set: { pace in send(ClubEventEditEvent.PaceChanged(index: Int32(index), pace: pace)) }),
                        options: paces
                    ) { (pace: Int32?) -> String in
                        AppStrings.string(state.paceLabel(mmPerSecond: pace, units: stats.units))
                    }
                } remove: {
                    send(ClubEventEditEvent.RemovePaceGroup(index: Int32(index)))
                }
            } header: {
                if index == 0 { SectionHeader(.clubEventFieldPaceGroups) }
            }
        }
        Section {
            if state.canAddPaceGroup {
                AppTextButton(.clubEventFieldPaceGroupAdd) { send(ClubEventEditEvent.AddPaceGroup.shared) }
            }
        } header: {
            if groups.isEmpty { SectionHeader(.clubEventFieldPaceGroups) }
        }
    }

    private func send(_ event: any ClubEventEditEvent) {
        state.eventSink(event)
    }
}

/// The Course closures sheet (segments/trail-updates, design 4A), Done in its bar: verify first while the organization isn't verified,
/// else what a grant is with its state; the grant window with its 6-hour grace; who the course crosses; Contact and About while the race
/// asks; and Ask to close the course or Withdraw, saved with the event from the save bar. What it says is Kotlin's (`CourseGrantTexts`,
/// `ClubEventEditState`'s grant getters).
struct CourseGrantSheetView: View {
    let state: ClubEventEditState
    @State private var contact: TextFieldModel
    @State private var about: TextFieldModel
    @Environment(\.clock) private var clock

    init(state: ClubEventEditState) {
        self.state = state
        _contact = State(initialValue: TextFieldModel(state.grantContact))
        _about = State(initialValue: TextFieldModel(state.grantAbout))
    }

    var body: some View {
        let texts = CourseGrantTexts.shared
        NavigationStack {
            Form {
                Section {
                    if state.grantNeedsVerifying {
                        NoticeCard(title: texts.verifyFirst, line: texts.verifyFirstLine, framed: false)
                    } else {
                        HStack(spacing: 8) {
                            Text(texts.intro(state: state.grantState)).frame(maxWidth: .infinity, alignment: .leading)
                            StatusBadge(mark: state.grantBadge)
                        }
                    }
                }
                Section {
                    Text(verbatim: clock.string(state.grantWindowText))
                } header: {
                    SectionHeader(Text(texts.window))
                } footer: {
                    Text(texts.grace)
                }
                crossings
                if state.grantAsked {
                    Section {
                        AppTextField(
                            label: texts.contact, model: contact, state: state.grantContact, layout: .multiline,
                            supportingText: AppStrings.string(texts.contactHint))
                        AppTextField(
                            label: texts.about, model: about, state: state.grantAbout, layout: .multiline,
                            supportingText: AppStrings.string(texts.aboutHint))
                    }
                }
                Section {
                    Group {
                        if state.offersAskGrant {
                            AppButton(texts.ask, wide: true) { send(ClubEventEditEvent.CourseGrantAsked(asked: true)) }
                        } else if state.offersWithdrawGrant {
                            AppSecondaryButton(texts.withdraw, wide: true) { send(ClubEventEditEvent.CourseGrantAsked(asked: false)) }
                        }
                    }
                    .listRowBackground(Color.clear)
                    .listRowInsets(EdgeInsets())
                } footer: {
                    if state.grantPending {
                        Text(texts.onSave)
                    }
                }
            }
            .navigationTitle(Text(texts.title))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(.actionDone) { send(ClubEventEditEvent.CloseCourseGrant.shared) }
                }
            }
        }
    }

    /// Who the course crosses: each land manager and steward with the segments it covers and its verified domain, or that it crosses no
    /// one; while they load a spinner, and a failure with Retry.
    private var crossings: some View {
        let texts = CourseGrantTexts.shared
        return Section {
            if state.crossingsLoading {
                AppProgress(small: true).frame(maxWidth: .infinity)
            } else if let error = state.crossingsError {
                ErrorMessage(error, layout: .row) { send(ClubEventEditEvent.RetryCrossings.shared) }
            } else if state.crossesNoOne {
                Text(texts.crossesNone).foregroundStyle(.secondary)
            } else {
                ForEach(Array(state.shownCrossings.enumerated()), id: \.offset) { _, crossing in
                    AppItemRow(Text(verbatim: crossing.name), lines: [Text(crossing.line)]) {
                        EmptyView()
                    } trailing: {
                        if let domain = crossing.domain {
                            DomainBadge(domain: domain)
                        }
                    }
                }
            }
        } header: {
            SectionHeader(Text(texts.crosses))
        }
    }

    private func send(_ event: any ClubEventEditEvent) {
        state.eventSink(event)
    }
}

/// A pace group's name, its pace and Remove; it holds the model of its own name field, made once for the group.
private struct PaceGroupRow<Pace: View>: View {
    let group: PaceGroupField
    let pace: Pace
    let remove: () -> Void
    @State private var name: TextFieldModel

    init(group: PaceGroupField, @ViewBuilder pace: () -> Pace, remove: @escaping () -> Void) {
        self.group = group
        self.pace = pace()
        self.remove = remove
        _name = State(initialValue: TextFieldModel(group.name))
    }

    var body: some View {
        AppTextField(label: .clubEventFieldPaceGroupName, model: name, state: group.name, layout: .row)
        pace
        Button(role: .destructive, action: remove) {
            Text(.clubEventFieldPaceGroupRemove)
        }
    }
}

#if DEBUG
    #Preview("New event") {
        SamplePages(Samples.clubEventEdit) { state in
            NavigationStack { ClubEventEditView(state: state) }
        }
        .environment(\.clock, Samples.clock)
    }

    #Preview("Race") {
        SamplePages(Samples.raceEdit) { state in
            NavigationStack { ClubEventEditView(state: state) }
        }
        .environment(\.clock, Samples.clock)
    }

    #Preview("Course grant") {
        SamplePages(Samples.courseGrant) { state in
            NavigationStack { ClubEventEditView(state: state) }
        }
        .environment(\.clock, Samples.clock)
    }

    #Preview("Course grant sheet") {
        SamplePages(Samples.courseGrant.filter { $0.value.grantSheetOpen }) { CourseGrantSheetView(state: $0) }
            .environment(\.clock, Samples.clock)
    }
#endif
