import PhotosUI
import SwiftUI

// The club page's Our trails (clubs/trail-stewards), as the shared view lays it out: the trails and segments a steward club looks after in
// a Closed group then an Open one, each row opening the trail's page and, for a member who may post, its status pill (Closed filled in
// ink, Open outlined) opening the status sheet on it, with Post to several trailing the first heading; then, for a race organizer's club,
// each granted race's course under the race's name and window, with Post for the course (segments/trail-updates). What it says is Kotlin's
// (`ClubStewardTexts`, `ClubTrailGroups`, `ClubRaceTrails`, `ClubTrailRow`).
extension ClubPage {
    func trailsList(compact: Bool) -> some View {
        List {
            topRows(compact: compact)
            ContentStateRows(state.trails, errorKind: .LoadClubTrails, retry: { send(ClubEvent.RetryTrails.shared) }) {
                RefreshStatusView(state: state.trails, errorKind: .LoadClubTrails) { send(ClubEvent.RetryTrails.shared) }
                    .listStatusRow()
                let groups = state.trailGroups
                if groups.isEmpty {
                    Text(ClubStewardTexts.shared.noTrails).foregroundStyle(.secondary).listStatusRow()
                }
                let closed = groups.closedRows
                if !closed.isEmpty {
                    trailGroup(groups.closedHeading, closed, first: true)
                }
                let open = groups.openRows
                if !open.isEmpty {
                    trailGroup(groups.openHeading, open, first: closed.isEmpty)
                }
                // A race organizer's granted races, each course under the race's name (segments/trail-updates).
                ForEach(groups.shownRaces, id: \.event) { race in
                    raceGroup(race, first: closed.isEmpty && open.isEmpty && race.event == groups.shownRaces.first?.event)
                }
            }
        }
        .openPage()
    }

    /// A group's heading, with Post to several trailing the first for posters, over its rows.
    private func trailGroup(_ heading: any AppText, _ rows: [ClubTrailRow], first: Bool) -> some View {
        OpenGroup(top: PageRhythm.top(first: first, titled: true)) {
            ForEach(rows, id: \.uri) { row in
                ClubTrailRowView(row: row, canPost: state.canPostTrails) {
                    send(ClubEvent.OpenTrail(row: row))
                } changeStatus: {
                    send(ClubEvent.ChangeTrailStatus(uri: row.uri, race: row.race))
                }
            }
        } heading: {
            SectionHeader(
                Text(heading),
                trailing: {
                    if first && state.canPostTrails && state.trailGroups.hasStewardTrails {
                        AppTextButton(ClubStewardTexts.shared.postToSeveral) { send(ClubEvent.PostToSeveral.shared) }
                    }
                })
        }
    }
}

extension ClubPage {
    /// A race's course: its name over its window as the heading, with Post for the course trailing it for posters, over its segments'
    /// rows in race order.
    fileprivate func raceGroup(_ race: ClubRaceTrails, first: Bool) -> some View {
        OpenGroup(top: PageRhythm.top(first: first, titled: true)) {
            ForEach(race.shownRows, id: \.uri) { row in
                ClubTrailRowView(row: row, canPost: state.canPostTrails) {
                    send(ClubEvent.OpenTrail(row: row))
                } changeStatus: {
                    send(ClubEvent.ChangeTrailStatus(uri: row.uri, race: row.race))
                }
            }
        } heading: {
            // The window spans the header's width under the name and Post for the course, so it doesn't wrap beside the button.
            VStack(alignment: .leading, spacing: 2) {
                SectionHeader(
                    Text(verbatim: race.name),
                    trailing: {
                        if state.canPostTrails {
                            AppTextButton(race.post) { send(ClubEvent.PostForRace(event: race.event)) }
                        }
                    })
                Text(race.line).font(.footnote).foregroundStyle(Color(uiColor: .secondaryLabel)).textCase(nil)
            }
        }
    }
}

/// One trail: its name over its line, opening its page, and its status pill, which opens the status sheet for a member who may post. One
/// element to VoiceOver, its sentence, with Change status as an action in the pill's place.
struct ClubTrailRowView: View {
    let row: ClubTrailRow
    let canPost: Bool
    let open: () -> Void
    let changeStatus: () -> Void

    var body: some View {
        // The pill is the row's trailing control, outside its own button, so it takes its own taps.
        AppItemRow(
            Text(verbatim: row.name), lines: [Text(row.line)], opens: open,
            leading: { EmptyView() },
            trailing: {
                if canPost {
                    Button(action: changeStatus) { pill.frame(minHeight: 44).contentShape(Rectangle()) }.buttonStyle(.plain)
                } else {
                    pill
                }
            }
        )
        .disclosed()
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(row.spoken))
        .accessibilityAddTraits(.isButton)
        .accessibilityAction(.default, open)
        .accessibilityActions {
            if canPost {
                Button(action: changeStatus) { Text(row.changeStatus) }
            }
        }
    }

    /// Closed in red on a red tint, Open on the secondary container with a check (Kotlin's `statusMark`).
    private var pill: some View {
        StatusBadge(mark: row.statusMark)
    }
}

extension View {
    /// Shows the club's status sheet over the page, SwiftUI's own, sending Close on a swipe down.
    func trailStatusSheet(_ sheet: TrailStatusSheet?) -> some View {
        self.sheet(isPresented: .shown(sheet != nil) { sheet?.eventSink(TrailStatusEvent.Close.shared) }) {
            if let sheet {
                TrailStatusSheetView(sheet: sheet)
            }
        }
    }
}

/// The status sheet (segments/trail-updates): Cancel, the trail's name and Post in its bar; Open or Closed, Reopens with Closed, Schedule
/// with Starts and Ends where it's offered, the notice, the tags as the report sheet groups them, up to four photos and the muted posted-as line. Post to several opens it on its
/// trail picker, with Done in the bar.
struct TrailStatusSheetView: View {
    let sheet: TrailStatusSheet
    @State private var notice: TextFieldModel
    @State private var picked: [PhotosPickerItem] = []
    @State private var preparing = false
    @Environment(\.clock) private var clock
    @Environment(\.calendar) private var calendar

    init(sheet: TrailStatusSheet) {
        self.sheet = sheet
        _notice = State(initialValue: TextFieldModel(sheet.notice))
    }

    var body: some View {
        NavigationStack {
            Group {
                if sheet.picking { picker } else { form }
            }
            .navigationBarTitleDisplayMode(.inline)
        }
        .photosPicked($picked, preparing: $preparing) { send(TrailStatusEvent.AddPicked(photos: $0)) }
        .reportPhotoDescriptionSheet(sheet.descriptions, photos: sheet.shownPhotos)
    }

    /// Post to several's first step: every trail the club looks after, ticked to post to.
    private var picker: some View {
        List {
            ForEach(sheet.shownPicks, id: \.uri) { pick in
                AppCheckRow(checked: pick.picked) {
                    send(TrailStatusEvent.TogglePick(uri: pick.uri))
                } label: {
                    Text(verbatim: pick.name)
                }
            }
        }
        .navigationTitle(Text(ClubStewardTexts.shared.postToSeveral))
        .appToolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button(.actionCancel) { send(TrailStatusEvent.Close.shared) }
            }
            ToolbarItem(placement: .confirmationAction) {
                Button(.actionDone) { send(TrailStatusEvent.DonePicking.shared) }.disabled(!sheet.canFinishPicking)
            }
        }
    }

    private var form: some View {
        Form {
            if sheet.needsClubSignIn {
                ClubSignInRows(signingIn: sheet.posting) { send(TrailStatusEvent.SignInAsClub.shared) }
            }
            Section {
                // -1 (neither) matches no tag, so the status left as it is shows nothing chosen.
                Picker(
                    selection: Binding(
                        get: { Int(sheet.statusIndex) }, set: { send(TrailStatusEvent.SetClosed(closed: sheet.closesAt(index: Int32($0)))) }
                    )
                ) {
                    Text(sheet.openLabel).tag(0)
                    Text(sheet.closedLabel).tag(1)
                } label: {
                    EmptyView()
                }
                .segmentedChoice(chosen: sheet.statusIndex >= 0)
                .listRowBackground(Color.clear)
                .listRowInsets(EdgeInsets())
            }
            if sheet.showsReopens {
                Section {
                    reopens
                }
            }
            if sheet.offersSchedule {
                schedule
            }
            Section {
                AppTextField(
                    label: sheet.noticeLabel, model: notice, state: sheet.notice, layout: .multiline,
                    supportingText: AppStrings.string(sheet.noticeHint), isError: !sheet.noticeFits)
            }
            tagSection(.trailReportSurface, tags: sheet.shownSurface)
            tagSection(.trailReportOnTrail, tags: sheet.shownOnTrail)
            photos
            Section {
            } footer: {
                Text(sheet.postedAs)
            }
            FormErrorSection(sheet.error)
        }
        .disabled(sheet.posting)
        .navigationTitle(Text(sheet.title))
        .appToolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button(.actionCancel) { send(TrailStatusEvent.Close.shared) }
            }
            ToolbarItem(placement: .confirmationAction) {
                AppBarAction(sheet.post, busy: sheet.posting, smallSpinner: true, enabled: sheet.canPost) {
                    send(TrailStatusEvent.Post.shared)
                }
            }
        }
    }

    /// Reopens: the day picked, from today on, with No date to clear it; or a calendar button opening the days from today.
    private var reopens: some View {
        OptionalDayRow(
            label: .stewardReopens, shown: sheet.reopensOn != nil ? sheet.reopensText : nil, day: sheet.reopensOn,
            chooseLabel: .stewardReopens, clearLabel: .stewardNoDate,
            pick: { send(TrailStatusEvent.SetReopens(date: $0)) },
            clear: { send(TrailStatusEvent.SetReopens(date: nil)) }, future: true)
    }

    /// Schedule (segments/trail-updates): a switch, off by default, and while it's on Starts and Ends, each a day and a time on the
    /// device's clock, with why they keep Post back and, on a race's course, that they're kept within its window.
    private var schedule: some View {
        Section {
            SettingSwitchRow(title: Text(sheet.scheduleLabel), isOn: sheet.scheduled, note: Text(sheet.scheduleLine)) {
                send(TrailStatusEvent.SetScheduled(scheduled: $0))
            }
            if sheet.showsSchedule {
                schedulePoint(end: false)
                schedulePoint(end: true)
            }
        } footer: {
            if sheet.showsSchedule {
                VStack(alignment: .leading, spacing: 4) {
                    if let held = sheet.scheduleHeld {
                        Text(held).foregroundStyle(.error)
                    }
                    if let note = sheet.scheduleNote {
                        Text(note)
                    }
                }
            }
        }
    }

    /// Starts, or Ends when `end`, as one row: its label once, its day (from today on) and time trailing in one picker. The picked value
    /// is split with the device's calendar into the day and the minute of the day Kotlin takes, each sent only when it changed.
    private func schedulePoint(end: Bool) -> some View {
        let day = end ? sheet.endsOn : sheet.startsOn
        let minute = Int(end ? sheet.endsMinute : sheet.startsMinute)
        let selection = Binding<Date>(
            get: {
                let start = day.map { CalendarDay($0).date(in: calendar) } ?? calendar.startOfDay(for: clock.date)
                return calendar.date(byAdding: .minute, value: minute, to: start) ?? start
            },
            set: { picked in
                let pickedDay = CalendarDay(picked, in: calendar)
                if day.map(CalendarDay.init) != pickedDay {
                    send(TrailStatusEvent.ScheduleDateChanged(end: end, date: pickedDay.localDate))
                }
                let parts = calendar.dateComponents([.hour, .minute], from: picked)
                let pickedMinute = (parts.hour ?? 0) * 60 + (parts.minute ?? 0)
                if pickedMinute != minute {
                    send(TrailStatusEvent.ScheduleTimeChanged(end: end, minuteOfDay: Int32(pickedMinute)))
                }
            })
        return DatePicker(
            selection: selection, in: .days(fromDayOf: clock.date, in: calendar), displayedComponents: [.date, .hourAndMinute]
        ) {
            Text(end ? sheet.endsLabel : sheet.startsLabel)
        }
    }

    /// One group of tags as chips (`ConditionTagChips`), filled while chosen.
    private func tagSection(_ title: LocalizedStringResource, tags: [TagToggle]) -> some View {
        ConditionTagSection(title: title, tags: tags) { send(TrailStatusEvent.Toggle(value: $0)) }
    }

    /// The photos picked so far, each with Remove; then, while the update can hold more, the library's picker.
    private var photos: some View {
        ReportPhotosSection(
            photos: sheet.shownPhotos, room: Int(sheet.room), canAdd: sheet.canAddPhotos, picked: $picked, preparing: preparing,
            addLabel: .trailAddPhotos, remove: { send(TrailStatusEvent.RemovePhoto(key: $0)) }, descriptions: sheet.descriptions
        ) {
            EmptyView()
        }
    }

    private func send(_ event: any TrailStatusEvent) {
        sheet.eventSink(event)
    }
}

#if DEBUG
    #Preview("Our trails") {
        SamplePages(Samples.clubTrails.merging(Samples.clubTrailsVariants) { a, _ in a }) { ClubPage(state: $0) }
    }

    #Preview("Status sheet") {
        SamplePages(Samples.clubTrailsVariants.compactMapValues(\.statusSheet)) { TrailStatusSheetView(sheet: $0) }
    }
#endif
