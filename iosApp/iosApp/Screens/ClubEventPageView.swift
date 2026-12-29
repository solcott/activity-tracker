import ActivityTrackerCoreModel
import ExportedKotlinPackages
import SwiftUI

/// A club event's page (clubs/club-events, design "Event page"), drawn from the states `ClubEventPresenter` publishes, as the shared page
/// lays it out: the route's map, or the meeting point's, over the club's cover (a race's course, in order with its start and finish, in
/// their place); the title block (the club, the name, a race's state band, the date line with the viewer's own time, the meeting place
/// opening directions, the kind, a race's Race mark and the badges); the pace groups with the member's own marked; the description; a
/// race's Course and Results (`RaceParts.swift`, clubs/race-events); the route under a meeting-point header; Who's coming by group
/// for members, or Who went after the event; and Add to calendar, which hands the shared `.ics` to the share sheet. Members answer from
/// the bar in a bottom `safeAreaInset`, which asks for a group first on an event with groups, and on a race choose there whether they're
/// shown on its results; a cancelled event shows its line there instead. The bar's menu holds Edit, Cancel event and Delete for
/// organisers, each asking first. Named `ClubEventPageView`, since `ClubEventView` is the lexicon's event and `ClubEventPage` Kotlin's
/// loaded page. Every word and condition is Kotlin's (`ClubEventTexts`, `RaceTexts`, `ClubEventState`'s getters).
struct ClubEventPageView: View {
    let state: ClubEventState
    @Environment(\.clock) private var clock
    @Environment(\.stats) private var shownStats
    @Environment(\.openURL) private var openURL
    @State private var sharing = false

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
            header(page).modifier(PagePicture())
            OpenGroup(top: 12) { titleBlock(page).openInsets(vertical: 0).openQuiet() }
            if state.needsClubSignIn {
                ClubSignInRows(signingIn: state.acting) { send(ClubEventEvent.SignInAsClub.shared) }
            }
            ListErrorRow(state.error)
            // A race's Course first after the title block, so the course shows in the first view (clubs/race-events).
            RaceCourseSection(state: state)
            if !state.paceGroups.isEmpty {
                OpenGroup {
                    ForEach(state.paceGroups, id: \.id) { group in paceGroupRow(group) }
                } heading: {
                    SectionHeader(.clubEventPaceGroups)
                }
            }
            if let about = state.about {
                OpenGroup { Text(verbatim: about).openInsets(vertical: 0).selectable() }
            }
            // Unless the race was cancelled, its Results (clubs/race-events).
            RaceResultsSection(state: state)
            if let route = state.routeMap, state.meetingCircle != nil {
                OpenGroup {
                    RouteMapView(map: route, height: 200).modifier(PagePicture())
                } heading: {
                    SectionHeader(Text(ClubEventTexts.shared.routeTitle(event: event)))
                }
            }
            attendees
            whoWent
            OpenGroup {
                Button {
                    share()
                } label: {
                    HStack(spacing: 12) {
                        Image(.calendar)
                        Text(state.addToCalendar)
                    }
                    .foregroundStyle(.tint)
                }
                .disabled(sharing)
            }
        }
        .openPage()
        .pullToRefresh(refreshing: refreshing(state.content, .LoadClubEvent)) { retry() }
    }

    /// The route's map, or with a meeting point and no route the meeting point's, with the club's cover; a sketch outside a session.
    @ViewBuilder
    private func header(_ page: ClubEventPage) -> some View {
        // A race's map draws its course in order, with its start and finish, in the meeting point's place.
        if let course = state.courseLine?.routeMap {
            RouteMapView(map: course, height: 200)
        } else if state.meetingCircle == nil, let route = state.routeMap {
            RouteMapView(map: route, height: 200)
        } else if let point = state.meetingPoint {
            MeetingPointMap(at: point, span: 600, height: 200, cover: page.cover)
        } else if let cover = page.cover {
            RemoteImage(cover) { Color(.secondarySystemFill) }.frame(height: 160).clipped()
        }
    }

    /// The club, the name, the date line and the viewer's own time, the place opening directions, then the kind and badges.
    private func titleBlock(_ page: ClubEventPage) -> some View {
        let event = page.event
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
            Text(verbatim: event.name).font(.title2.weight(.semibold)).selectable()
            if let band = state.raceBand {
                RaceBandView(band: band).padding(.vertical, 2)
            }
            if let line = state.dateLine {
                Text(verbatim: clock.string(line)).font(.body)
            }
            OwnTimeLine(event: event)
            if let place = event.meetingPoint?.name {
                Button {
                    if let url = state.directionsUrl.flatMap(URL.init(string:)) { openURL(url) }
                } label: {
                    HStack(spacing: 6) {
                        Image(.place)
                        Text(verbatim: place)
                    }
                }
                .buttonStyle(.plain)
                .foregroundStyle(.tint)
                .accessibilityHint(Text(.clubEventDirections))
            }
            if let line = event.place {
                if event.meetingPoint?.name != nil {
                    Text(verbatim: line).font(.subheadline).foregroundStyle(.secondary)
                } else {
                    HStack(spacing: 6) {
                        Image(.place).accessibilityHidden(true)
                        Text(verbatim: line)
                    }
                    .foregroundStyle(.secondary)
                }
            }
            if let kind = state.kindLine {
                HStack(spacing: 8) {
                    if let icon = state.sportIcon { DrawableIcon(name: icon) }
                    Text(kind).font(.subheadline).foregroundStyle(.secondary)
                }
            }
            if let mark = state.raceMark {
                MarkBadge(text: mark)
            }
            StatusBadges(marks: state.badges)
        }
    }

    /// A pace group, as the shared page's row: its name with its pace under it, its Going count trailing, the member's own on Dusk Slate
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
            // "Who's coming" heads the first group, each group's name a quieter line under it, so the groups read as parts of it.
            ForEach(sections.indices, id: \.self) { index in
                let section = sections[index]
                OpenGroup(top: index == 0 ? PageRhythm.sectionGap : PageRhythm.groupGap) {
                    ForEach(section.people.elements(as: ClubEventAttendee.self), id: \.actor.did.value) { person in
                        PersonRow(
                            person.actor, badge: state.attendeeBadge(attendee: person),
                            opens: { send(ClubEventEvent.OpenMember(did: person.actor.did.value)) })
                    }
                } heading: {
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

    /// After the event, for members: the activities linked to it that they may see, as in the feed, a page at a time.
    @ViewBuilder
    private var whoWent: some View {
        if state.showsWhoWent {
            OpenGroup {
            } heading: {
                SectionHeader(.clubEventWhoWent, help: .clubEventWhoWentNote)
            }
            PagedRows(
                state.activities, items: state.activityItems, errorKind: .LoadEventActivities, id: { $0.uri.value },
                retry: { send(ClubEventEvent.RetryActivities.shared) }, loadMore: { send(ClubEventEvent.LoadMoreActivities.shared) }
            ) { activity in
                ActivityCardView(activity: activity, viewerDid: state.viewerDid, revealed: state.revealed) {
                    send(ClubEventEvent.Activity(event: $0))
                }
            }
        }
    }

    /// The bar: a cancelled event's line, or for members while it's ahead the sign-in note, the waitlist line, Going, Maybe and Not going,
    /// and the pace group menu; for members of a race, "Show me on this race's results" under them.
    @ViewBuilder
    private var bar: some View {
        if let line = state.cancelledLine {
            Text(line)
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, alignment: .leading)
                .openBarEdges()
                .padding(.vertical, 16)
                .background(.bar)
        } else if state.showsBar || state.showsRaceSwitch {
            VStack(alignment: .leading, spacing: 8) {
                if state.showsBar { answerControls }
                if state.showsRaceSwitch { raceSwitch }
            }
            .openBarEdges()
            .padding(.vertical, 16)
            .background(.bar)
        }
    }

    /// "Show me on this race's results" under the bar's answer (segments/race-boards, design 3B), off by default for everyone; the sign-in
    /// note over it when the session's scope can't make the choice.
    @ViewBuilder
    private var raceSwitch: some View {
        if let notice = state.raceSignInNotice {
            SignInAgainNoticeRow(notice: notice, alignment: .leading) { send(ClubEventEvent.SignInAgain.shared) }
        }
        SettingSwitchRow(title: Text(RaceTexts.shared.showMe), isOn: state.raceShown, enabled: state.canSwitchRace, note: nil) {
            send(ClubEventEvent.ShowOnResults(shown: $0))
        }
    }

    /// The bar's answers: the sign-in note, the waitlist line, Going, Maybe and Not going, and the pace group menu.
    @ViewBuilder
    private var answerControls: some View {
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
            .disabled(!state.canAnswer)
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
    }

    private let answers = Array(RsvpAnswer.allCases)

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
                Text(.actionEdit)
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

#if DEBUG
    #Preview("Event") {
        SamplePages(Samples.clubEvent.merging(Samples.clubEventVariants) { a, _ in a }) { state in
            NavigationStack { ClubEventPageView(state: state) }
        }
        .environment(\.clock, Samples.clock)
    }

    #Preview("Race") {
        SamplePages(Samples.racePage) { state in
            NavigationStack { ClubEventPageView(state: state) }
        }
        .environment(\.clock, Samples.clock)
    }
#endif

/// A picture across the page: to its edges on a phone, else on the text's column with rounded corners.
private struct PagePicture: ViewModifier {
    func body(content: Content) -> some View {
        Corners(content: content).openRow(picture: true)
    }

    private struct Corners: View {
        let content: Content
        @Environment(\.openEdges) private var edges

        var body: some View {
            if edges?.bleeds == false { content.appCardShape() } else { content }
        }
    }
}

/// Going, Maybe and Not going as the system's segmented control at its large size (DESIGN.md "RSVP bar"), none chosen until the member
/// answers.
private struct AnswerButtons: View {
    let labels: [any AppText]
    let chosen: Int?
    let answer: (Int) -> Void

    var body: some View {
        // -1 matches no tag, so an event not answered yet shows nothing chosen.
        Picker(selection: Binding(get: { chosen ?? -1 }, set: { answer($0) })) {
            ForEach(labels.indices, id: \.self) { Text(labels[$0]).tag($0) }
        } label: {
            EmptyView()
        }
        .segmentedChoice(chosen: chosen != nil)
        .controlSize(.large)
    }
}
