import MapKit
import SwiftUI

/// A club event's page (clubs/club-events, design "Event page"), drawn from the states `ClubEventPresenter` publishes, as the shared page
/// lays it out: the route's map, or the meeting point's, over the club's cover; the title block (the club, the name, the date line with the
/// viewer's own time, the meeting place opening directions, the kind and badges); the pace groups with the member's own marked; the
/// description; the route under a meeting-point header; Who's coming by group for members, or Who went after the event; and Add to
/// calendar, which hands the shared `.ics` to the share sheet. Members answer from the bar in a bottom `safeAreaInset`, which asks for a
/// group first on an event with groups; a cancelled event shows its line there instead. The bar's menu holds Edit, Cancel event and Delete
/// for organisers, each asking first. Named `ClubEventPageView`, since `ClubEventView` is the lexicon's event and `ClubEventPage` Kotlin's
/// loaded page. Every word and condition is Kotlin's (`ClubEventTexts`, `ClubEventState`'s getters).
struct ClubEventPageView: View {
    let state: ClubEventState
    @Environment(\.clock) private var clock
    @Environment(\.stats) private var shownStats
    @Environment(\.openURL) private var openURL
    @State private var sharing = false
    @State private var lastActivityShown = false

    var body: some View {
        Group {
            if state.notFound {
                EmptyMessage(state.unavailable, fillsPage: true, lines: .leading)
            } else {
                ContentStateView(state.content, as: ClubEventPage.self, errorKind: .LoadClubEvent, retry: retry) { page in
                    list(page)
                }
            }
        }
        // The event's name heads its title block, so the bar names nothing over it.
        .pageTitle(Text(verbatim: "")) {
            if state.offersEdit {
                menu
            }
        }
        .safeAreaInset(edge: .bottom, spacing: 0) { bar }
        .sheet(isPresented: .shown(state.choosingGroupFor != nil) { send(ClubEventEvent.GroupChosen(group: nil)) }) {
            groupSheet
        }
        .alert(
            state.confirm.map { Text(state.confirmTitle(confirm: $0)) } ?? Text(verbatim: ""),
            isPresented: .shown(state.confirm != nil) { send(ClubEventEvent.Confirmed(yes: false)) },
            presenting: state.confirm
        ) { confirm in
            Button(role: .destructive) {
                send(ClubEventEvent.Confirmed(yes: true))
            } label: {
                Text(confirm == .Cancel ? .clubEventCancel : .clubEventDelete)
            }
            Button(role: .cancel) {
                send(ClubEventEvent.Confirmed(yes: false))
            } label: {
                Text(.clubEventKeep)
            }
        } message: { confirm in
            Text(state.confirmBody(confirm: confirm))
        }
    }

    private func list(_ page: ClubEventPage) -> some View {
        let event = page.event
        return List {
            RefreshStatusView(state: state.content, errorKind: .LoadClubEvent, retry: retry).listStatusRow()
            Section { header(page) }.listRowInsets(EdgeInsets())
            Section { titleBlock(page) }
            if state.needsClubSignIn {
                ClubSignInRows(signingIn: state.acting) { send(ClubEventEvent.SignInAsClub.shared) }
            }
            if let error = state.error {
                ErrorMessage(error, layout: .row).listStatusRow()
            }
            if !state.paceGroups.isEmpty {
                Section {
                    ForEach(state.paceGroups, id: \.id) { group in paceGroupRow(group) }
                } header: {
                    SectionHeader(.clubEventPaceGroups)
                }
            }
            if let about = state.about {
                Section { Text(verbatim: about) }
            }
            if let route = state.routeMap, state.meetingCircle != nil {
                Section {
                    RouteMapView(map: route, height: 200).listRowInsets(EdgeInsets())
                } header: {
                    SectionHeader(Text(ClubEventTexts.shared.routeTitle(event: event)))
                }
            }
            attendees
            whoWent
            Section {
                Button {
                    share()
                } label: {
                    Label {
                        Text(state.addToCalendar)
                    } icon: {
                        Image(.calendar)
                    }
                }
                .disabled(sharing)
            }
        }
        .listStyle(.insetGrouped)
        .cardSpacing()
        .pullToRefresh(refreshing: refreshing(state.content, .LoadClubEvent)) { retry() }
    }

    /// The route's map, or with a meeting point and no route the meeting point's, with the club's cover; a sketch outside a session.
    @ViewBuilder
    private func header(_ page: ClubEventPage) -> some View {
        if state.meetingCircle == nil, let route = state.routeMap {
            RouteMapView(map: route, height: 200)
        } else if let point = page.event.meetingPoint {
            MeetingPointMap(lat: Double(point.lat) / 1e7, lng: Double(point.lng) / 1e7, cover: page.cover)
        } else if let cover = page.cover {
            RemoteImage(cover) { Color(.secondarySystemFill) }.frame(height: 160).clipped()
        }
    }

    /// The club, the name, the date line and the viewer's own time, the place opening directions, then the kind and badges.
    private func titleBlock(_ page: ClubEventPage) -> some View {
        let event = page.event
        let texts = ClubEventTexts.shared
        return VStack(alignment: .leading, spacing: 6) {
            Button {
                send(ClubEventEvent.OpenClub.shared)
            } label: {
                HStack(spacing: 6) {
                    Avatar(url: page.club.avatar, name: page.club.displayName, size: 20)
                    Text(verbatim: page.club.displayName).font(.subheadline).foregroundStyle(.secondary)
                }
            }
            .buttonStyle(.plain)
            Text(verbatim: event.name).font(.title2.weight(.semibold))
            if let line = state.dateLine {
                Text(verbatim: clock.string(line)).font(.body)
            }
            if let own = texts.ownTime(event: event, viewerZone: clock.kotlinZone) {
                Text(verbatim: noBreaks(clock.string(own))).font(.footnote).foregroundStyle(.secondary)
            }
            if let place = event.meetingPoint?.name {
                Button {
                    if let url = state.directionsUrl.flatMap(URL.init(string:)) { openURL(url) }
                } label: {
                    Label {
                        Text(verbatim: place)
                    } icon: {
                        Image(.place)
                    }
                }
                .buttonStyle(.plain)
                .foregroundStyle(.tint)
                .accessibilityHint(Text(.clubEventDirections))
            }
            if let kind = state.kindLine {
                HStack(spacing: 8) {
                    if let icon = state.sportIcon { DrawableIcon(name: icon) }
                    Text(kind).font(.subheadline).foregroundStyle(.secondary)
                }
            }
            let badges = state.badges
            if !badges.isEmpty {
                FlowRow(spacing: 6) {
                    ForEach(badges.indices, id: \.self) { MarkBadge(text: badges[$0]) }
                }
            }
        }
        .padding(.vertical, 4)
    }

    /// A pace group, as the shared card's row: its name with its pace under it, its Going count trailing, the member's own on Dusk Slate
    /// Container.
    private func paceGroupRow(_ group: PaceGroupView) -> some View {
        let own = state.isOwnGroup(group: group)
        return HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(verbatim: group.name).fontWeight(own ? .semibold : .regular)
                if let pace = state.pace(group: group, units: shownStats.units) {
                    Text(pace).font(.footnote).foregroundStyle(.secondary)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            StatBlock(
                value: Text(ClubEventTexts.shared.goingCount(group: group)), label: Text(ClubEventTexts.shared.going), alignment: .trailing,
                font: .headline)
        }
        .listRowBackground(own ? Color.secondaryContainer : nil)
        .accessibilityAddTraits(own ? .isSelected : [])
    }

    /// Who's coming for members while the event is ahead: by pace group, Maybe under Going, the waitlist last, the first 8 then All N.
    @ViewBuilder
    private var attendees: some View {
        let sections = state.attendeeSections
        if !sections.isEmpty && !state.past {
            // "Who's coming" heads the first group's section, each group's name a quieter line under it, so the groups read as parts of it.
            ForEach(sections.indices, id: \.self) { index in
                let section = sections[index]
                Section {
                    ForEach(section.people.elements(as: ClubEventAttendee.self), id: \.actor.did.value) { person in
                        PersonRow(
                            person.actor, badge: state.attendeeBadge(attendee: person),
                            opens: { send(ClubEventEvent.OpenMember(did: person.actor.did.value)) })
                    }
                } header: {
                    VStack(alignment: .leading, spacing: 4) {
                        if index == 0 { SectionHeader(.clubEventWhosComing) }
                        if let title = section.title {
                            Text(title).font(.footnote.weight(.semibold)).foregroundStyle(.secondary).textCase(nil)
                        }
                    }
                }
            }
            if let all = state.allAttendees, !state.showingAll {
                AppTextButton(all) { send(ClubEventEvent.ShowAll.shared) }.listStatusRow()
            }
        }
    }

    /// After the event, for members: the activities linked to it that they may see, as native cards a page at a time.
    @ViewBuilder
    private var whoWent: some View {
        if state.showsWhoWent {
            Section {
            } header: {
                SectionHeader(.clubEventWhoWent, help: .clubEventWhoWentNote)
            }
            let activities = state.activityItems
            let shown = PagedShown.Companion.shared.of(state: state.activities, errorKind: .LoadEventActivities)
            if let above = shown.above {
                PagedStatusRow(status: above, layout: .row) { send(ClubEventEvent.RetryActivities.shared) }
            }
            ForEach(activities, id: \.uri.value) { activity in
                Section {
                    ActivityCardView(activity: activity, viewerDid: state.viewerDid, revealed: state.revealed) {
                        send(ClubEventEvent.Activity(event: $0))
                    }
                }
                .onAppear { if activity.uri.value == activities.last?.uri.value { lastActivityShown = true } }
                .onDisappear { if activity.uri.value == activities.last?.uri.value { lastActivityShown = false } }
            }
            if let below = shown.below {
                PagedStatusRow(status: below, layout: .row) { send(ClubEventEvent.RetryActivities.shared) }
            }
            Color.clear.frame(height: 0).listStatusRow()
                .onChange(of: lastActivityShown && state.activities.canLoadMore, initial: true) { _, wants in
                    if wants { send(ClubEventEvent.LoadMoreActivities.shared) }
                }
        }
    }

    /// The bar: a cancelled event's line, or for members while it's ahead the sign-in note, the waitlist line, Going, Maybe and Not going,
    /// and the pace group menu.
    @ViewBuilder
    private var bar: some View {
        if let line = state.cancelledLine {
            Text(line)
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(16)
                .background(.bar)
        } else if state.showsBar {
            VStack(alignment: .leading, spacing: 8) {
                if let notice = state.signInNotice {
                    SignInAgainNoticeRow(notice: notice, alignment: .leading) { send(ClubEventEvent.SignInAgain.shared) }
                }
                if let line = state.barLine {
                    Text(line).font(.footnote).foregroundStyle(.secondary)
                }
                AnswerButtons(
                    labels: answers.map { state.answerLabel(answer: $0) }, chosen: state.shownAnswer.flatMap { answers.firstIndex(of: $0) }
                ) { send(ClubEventEvent.Answer(answer: answers[$0])) }
                .disabled(state.answering || state.signInNotice != nil)
                if let chip = state.groupChip {
                    let ids = state.paceGroups.map(\.id)
                    let names = Dictionary(uniqueKeysWithValues: state.paceGroups.map { ($0.id, $0.name) })
                    // Never filled: the answer is the bar's one strong mark, the group a quiet choice beside it.
                    AppMenuChip(
                        AppStrings.string(chip), shown: AppStrings.string(chip), filled: false,
                        selection: Binding(get: { state.paceGroup ?? "" }, set: { send(ClubEventEvent.GroupChosen(group: $0)) }),
                        options: ids, optionLabel: { names[$0] ?? "" })
                }
            }
            .padding(16)
            .background(.bar)
        }
    }

    private let answers = [RsvpAnswer.GOING, RsvpAnswer.MAYBE, RsvpAnswer.NOT_GOING]

    /// Which pace group, asked before Going or Maybe on an event with groups.
    private var groupSheet: some View {
        NavigationStack {
            List(state.paceGroups, id: \.id) { group in
                Button {
                    send(ClubEventEvent.GroupChosen(group: group.id))
                } label: {
                    HStack {
                        Text(verbatim: group.name)
                        Spacer()
                        if let pace = state.pace(group: group, units: shownStats.units) {
                            Text(pace).foregroundStyle(.secondary)
                        }
                    }
                }
            }
            .navigationTitle(Text(.clubEventChooseGroup))
            .navigationBarTitleDisplayMode(.inline)
        }
        .presentationDetents([.medium])
    }

    /// Edit, Cancel event and Delete for organisers.
    private var menu: some View {
        Menu {
            Button {
                send(ClubEventEvent.Edit.shared)
            } label: {
                Text(.clubEventEdit)
            }
            if state.offersCancel {
                Button(role: .destructive) {
                    send(ClubEventEvent.Ask(confirm: .Cancel))
                } label: {
                    Text(.clubEventCancel)
                }
            }
            Button(role: .destructive) {
                send(ClubEventEvent.Ask(confirm: .Delete))
            } label: {
                Text(.clubEventDelete)
            }
        } label: {
            Image(.more).accessibilityLabel(Text(.clubEventMenu))
        }
        .disabled(state.acting)
    }

    /// Writes the event's `.ics` and offers it to the share sheet, which adds it to a calendar.
    private func share() {
        guard let file = state.calendarFile(now: clock.now) else { return }
        sharing = true
        Task {
            _ = await ActivityExportHandOff.share(file)
            sharing = false
        }
    }

    private func retry() {
        send(ClubEventEvent.Retry.shared)
    }

    private func send(_ event: any ClubEventEvent) {
        state.eventSink(event)
    }
}

/// The meeting point on MapKit's map, framed close around its marker, with the club's cover behind it outside a session, where maps load
/// no tiles: a tinted panel with the place's pin.
private struct MeetingPointMap: View {
    let lat: Double
    let lng: Double
    let cover: String?
    @Environment(\.liveMaps) private var liveMaps

    var body: some View {
        Group {
            if liveMaps {
                let center = CLLocationCoordinate2D(latitude: lat, longitude: lng)
                Map(initialPosition: .region(MKCoordinateRegion(center: center, latitudinalMeters: 600, longitudinalMeters: 600))) {
                    Marker(String(localized: .clubEventMeetHere), coordinate: center)
                }
                .allowsHitTesting(false)
            } else {
                ZStack {
                    if let cover {
                        RemoteImage(cover) { Color(.secondarySystemFill) }
                    }
                    Color.accentColor.opacity(0.12)
                    Image(.place).font(.title).foregroundStyle(.tint)
                }
            }
        }
        .frame(height: 200)
        .clipped()
        .accessibilityHidden(true)
    }
}

#if DEBUG
    #Preview("Event") {
        SamplePages(Samples.clubEvent.merging(Samples.clubEventVariants) { a, _ in a }) { state in
            NavigationStack { ClubEventPageView(state: state) }
        }
        .environment(\.clock, Samples.clock)
    }
#endif

/// Going, Maybe and Not going as three 44-point buttons sharing the bar's width (DESIGN.md "RSVP bar"): the chosen one in the accent with a
/// check, the others on a quiet fill.
private struct AnswerButtons: View {
    let labels: [any AppText]
    let chosen: Int?
    let answer: (Int) -> Void

    var body: some View {
        HStack(spacing: 8) {
            ForEach(labels.indices, id: \.self) { (index: Int) in
                let on = index == chosen
                Button {
                    answer(index)
                } label: {
                    HStack(spacing: 4) {
                        if on { Image(.check).imageScale(.small).accessibilityHidden(true) }
                        Text(labels[index]).lineLimit(1).minimumScaleFactor(0.8)
                    }
                    .font(.subheadline.weight(.semibold))
                    .frame(maxWidth: .infinity, minHeight: 44)
                    .foregroundStyle(on ? Color(.onAccent) : Color.primary)
                    .background(RoundedRectangle(cornerRadius: 12).fill(on ? Color.accentColor : Color(.tertiarySystemFill)))
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(on ? .isSelected : [])
            }
        }
    }
}
