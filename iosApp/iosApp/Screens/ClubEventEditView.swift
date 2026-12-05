import IosShell
import MapKit
import SwiftUI

/// New event and Edit event (clubs/club-events, design "New event"), a grouped form over the states `ClubEventEditPresenter` publishes, as
/// the shared form lays it out: what (title, kind, sport, description), when (date, start, duration, weekly for a new event), where (a place
/// search, its pin on the map, the meeting point's name and its zone, muted until asked to change, the route and the cap) and the pace groups, with the Save bar naming what
/// it posts. A date of a series asks which dates Save changes; an organiser whose session predates events signs in as the club first. What
/// it says is Kotlin's (`ClubEventEditState`).
struct ClubEventEditView: View {
    let state: ClubEventEditState

    var body: some View {
        Group {
            if state.loaded {
                ClubEventEditForm(state: state)
            } else {
                FirstLoadStatus(error: state.error) { state.eventSink(ClubEventEditEvent.Retry.shared) }
            }
        }
        .pageTitle(Text(state.pageTitle))
        .safeAreaInset(edge: .bottom) {
            SaveBar(
                title: Text(state.publishLine), line: Text(state.publishParts), saveLabel: state.saveLabel, enabled: state.canSave,
                busy: state.saving
            ) {
                state.eventSink(ClubEventEditEvent.Save.shared)
            }
        }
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
    /// Whether the zone's picker shows: the zone reads as a muted line until the organiser asks to change it.
    @State private var changingZone = false
    @Environment(\.stats) private var stats
    @Environment(\.clock) private var clock

    init(state: ClubEventEditState) {
        self.state = state
        _title = State(initialValue: TextFieldModel(state.title))
        _about = State(initialValue: TextFieldModel(state.about))
        _meetingName = State(initialValue: TextFieldModel(state.meetingName))
        _placeQuery = State(initialValue: TextFieldModel(state.placeQuery))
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
        }
    }

    private var what: some View {
        Section {
            AppTextField(label: .clubEventFieldTitle, model: title, state: state.title, layout: .row)
            AppPickerRow(
                String(localized: .clubEventFieldKind),
                selection: Binding(get: { state.kind }, set: { send(ClubEventEditEvent.KindChanged(kind: $0)) }),
                options: state.kindOptions.elements(as: String.self)
            ) { AppStrings.string(ClubEventTexts.shared.kind(kind: $0)) }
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
        let calendar = Calendar.current
        return Section {
            DatePicker(
                selection: Binding(
                    get: { CalendarDay(state.date).date(in: calendar) },
                    set: { send(ClubEventEditEvent.DateChanged(date: CalendarDay($0, in: calendar).localDate)) }),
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
                Toggle(isOn: Binding(get: { state.weekly }, set: { send(ClubEventEditEvent.WeeklyChanged(weekly: $0)) })) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(.clubEventFieldWeekly)
                        Text(.clubEventFieldWeeklyLine).font(.footnote).foregroundStyle(.secondary)
                    }
                }
                .tint(.accentColor)
            }
        } header: {
            SectionHeader(.clubEventFieldWhen)
        }
    }

    private var whereSection: some View {
        let places = state.places.elements(as: PlaceView.self)
        let routes = state.routes.elements(as: EventRouteChoice.self)
        return Section {
            AppTextField(
                label: .clubEventFieldPlaceSearch, model: placeQuery, state: state.placeQuery, layout: .row,
                options: TextFieldOptions(autocorrection: false, submitLabel: .search))
            ForEach(Array(places.enumerated()), id: \.offset) { index, place in
                Button {
                    send(ClubEventEditEvent.PlaceChosen(index: Int32(index)))
                } label: {
                    Text(verbatim: place.name).frame(maxWidth: .infinity, alignment: .leading)
                }
                .buttonStyle(.plain)
            }
            if let lat = state.pinLat, let lng = state.pinLng {
                PinMap(lat: Double(lat) / 1e7, lng: Double(lng) / 1e7).listRowInsets(EdgeInsets())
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
                if let cap { String(cap) } else { AppStrings.string(state.capNone) }
            }
        } header: {
            SectionHeader(.clubEventFieldMeetingPoint)
        } footer: {
            // The zone shows in its own row above, muted, so the footer carries only the search's credit.
            if let attribution = state.placeAttribution, !places.isEmpty {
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

/// The meeting point's pin on a still map; a tinted mark outside a session, so previews and snapshots load no tiles.
private struct PinMap: View {
    let lat: Double
    let lng: Double
    @Environment(\.liveMaps) private var liveMaps

    var body: some View {
        Group {
            if liveMaps {
                let center = CLLocationCoordinate2D(latitude: lat, longitude: lng)
                Map(initialPosition: .region(MKCoordinateRegion(center: center, latitudinalMeters: 500, longitudinalMeters: 500))) {
                    Marker(String(localized: .clubEventMeetHere), coordinate: center)
                }
                .allowsHitTesting(false)
                .id("\(lat),\(lng)")
            } else {
                ZStack {
                    Color.accentColor.opacity(0.12)
                    Image(.place).font(.title).foregroundStyle(.tint)
                }
            }
        }
        .frame(height: 160)
        .accessibilityHidden(true)
    }
}

#if DEBUG
    #Preview("New event") {
        SamplePages(Samples.clubEventEdit) { state in
            NavigationStack { ClubEventEditView(state: state) }
        }
        .environment(\.clock, Samples.clock)
    }
#endif
