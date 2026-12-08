import PhotosUI
import SwiftUI

// The club page's Our trails (clubs/trail-stewards), as the shared view lays it out: the trails and segments a steward club looks after in
// a Closed section then an Open one, each row opening the trail's page and, for a member who may post, its status pill (Closed filled in
// ink, Open outlined) opening the status sheet on it, with Post to several trailing the first heading. What it says is Kotlin's
// (`ClubStewardTexts`, `ClubTrailGroups`, `ClubTrailRow`).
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
            }
        }
        .listStyle(.insetGrouped)
    }

    /// A group's heading, with Post to several trailing the first for posters, over its rows.
    private func trailGroup(_ heading: any AppText, _ rows: [ClubTrailRow], first: Bool) -> some View {
        Section {
            ForEach(rows, id: \.uri) { row in
                ClubTrailRowView(row: row, canPost: state.canPostTrails) {
                    send(ClubEvent.OpenTrail(row: row))
                } changeStatus: {
                    send(ClubEvent.ChangeTrailStatus(uri: row.uri))
                }
            }
        } header: {
            SectionHeader(
                Text(heading),
                trailing: {
                    if first && state.canPostTrails {
                        Button {
                            send(ClubEvent.PostToSeveral.shared)
                        } label: {
                            Text(ClubStewardTexts.shared.postToSeveral)
                        }
                        .font(.footnote)
                    }
                })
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
                    Button(action: changeStatus) { pill }.buttonStyle(.plain)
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

    /// Closed filled in ink, Open outlined.
    private var pill: some View {
        Text(row.status)
            .font(.caption.weight(.medium))
            .lineLimit(1)
            .fixedSize()
            .foregroundStyle(row.closed ? Color(.systemBackground) : Color.primary)
            .padding(.horizontal, 10)
            .padding(.vertical, 3)
            .background {
                if row.closed {
                    Capsule().fill(Color.primary)
                } else {
                    Capsule().strokeBorder(Color(.separator))
                }
            }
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

/// The status sheet (segments/trail-updates): Cancel, the trail's name and Post in its bar; Open or Closed, Reopens with Closed, the
/// notice, the tags as the report sheet groups them, up to four photos and the muted posted-as line. Post to several opens it on its
/// trail picker, with Done in the bar.
struct TrailStatusSheetView: View {
    let sheet: TrailStatusSheet
    @State private var notice: TextFieldModel
    @State private var picked: [PhotosPickerItem] = []
    @State private var preparing = false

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
                .pickerStyle(.segmented)
                .listRowBackground(Color.clear)
                .listRowInsets(EdgeInsets())
            }
            if sheet.showsReopens {
                Section {
                    reopens
                }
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

    /// One group of tags as chips (`ConditionTagChips`), filled while chosen.
    private func tagSection(_ title: LocalizedStringResource, tags: [TagToggle]) -> some View {
        ConditionTagSection(title: title, tags: tags) { send(TrailStatusEvent.Toggle(value: $0)) }
    }

    /// The photos picked so far, each with Remove; then, while the update can hold more, the library's picker.
    private var photos: some View {
        ReportPhotosSection(
            photos: sheet.shownPhotos, room: Int(sheet.room), canAdd: sheet.canAddPhotos, picked: $picked, preparing: preparing,
            addLabel: .trailAddPhotos, remove: { send(TrailStatusEvent.RemovePhoto(key: $0)) }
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
