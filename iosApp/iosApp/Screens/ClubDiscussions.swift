import PhotosUI
import SwiftUI

// The club page's Discussions (clubs/club-discussions), as the shared view lays it out (redesign-club-page D5): New thread for members,
// then "Threads (6)" over thread rows split by hairlines, a page at a time, pinned first with the Pin icon and announcements
// with their neutral badge; for a club without discussions, what a
// member is told and an owner's or admin's Turn on discussions. New thread opens `ClubThreadSheet`. What it says is Kotlin's
// (`ClubDiscussionTexts`, `ClubState.discussionsNote`).
extension ClubPage {
    @ViewBuilder
    func discussionsList(compact: Bool) -> some View {
        if let note = state.discussionsNote {
            List {
                topRows(compact: compact)
                discussionsOff(note)
            }
            .openPage()
        } else {
            PagedList(
                // The identity row and the picker stay over a first load or failure, so the other views are always one tap away.
                state.threads, of: ClubThreadView.self, errorKind: .LoadClubThreads, id: { $0.uri.value }, keepsTop: true,
                sections: { threads in
                    [
                        PagedSection(
                            id: "threads", title: Text(ClubPageTexts.shared.threadsHeading(count: Int32(threads.count))), items: threads)
                    ]
                }, open: true,
                retry: { send(ClubEvent.RetryThreads.shared) }, loadMore: { send(ClubEvent.LoadMoreThreads.shared) }
            ) {
                topRows(compact: compact)
                if state.canPost {
                    AppButton(ClubDiscussionTexts.shared.newThread) { send(ClubEvent.NewThread.shared) }.listStatusRow()
                }
            } row: { thread in
                ClubThreadRow(
                    thread: thread, isNew: state.isNew(thread: thread), shown: state.threadShown(thread: thread),
                    clubName: state.view?.basic.displayName ?? ""
                ) {
                    send(ClubEvent.OpenThread(uri: thread.uri.value))
                }
            } empty: {
                EmptyMessage(ClubDiscussionTexts.shared.empty)
            }
        }
    }

    /// A member's line for a club without discussions, or an owner's or admin's with Turn on discussions (signing in as the club first
    /// when their session here predates discussions).
    @ViewBuilder
    private func discussionsOff(_ note: any AppText) -> some View {
        Text(note).foregroundStyle(.secondary).listStatusRow()
        if state.canTurnOn {
            if state.turnOnNeedsClubSignIn {
                ClubSignInRows(signingIn: state.signingInAsClub) { send(ClubEvent.SignInAsClub.shared) }
            } else {
                AppButton(ClubDiscussionTexts.shared.turnOn, wide: true) { send(ClubEvent.TurnOnDiscussions.shared) }
                    .disabled(state.turningOn)
                    .listStatusRow()
            }
        }
    }
}

/// A thread's row in its list (redesign-club-page D5), as the shared `ClubThreadRow`: the title over two lines at most, in
/// semibold after a 6-point ink dot when it has moved since the viewer's last visit, the Pin icon before a pinned one, the Announcement
/// badge, then the author and the start of its text muted; the reply count and when it last moved trail as a small stat. The row reads as
/// one element (Kotlin's `ClubPageTexts.threadSpoken`). `selected` marks the open thread in the thread page's side pane. A thread the club
/// took down keeps its place as a dashed placeholder naming the club, with nothing of what it said; one it hid is collapsed, its Show
/// opening it (clubs/club-moderation).
struct ClubThreadRow: View {
    let thread: ClubThreadView
    let isNew: Bool
    var selected = false
    var shown: ClubThreadShown = .Whole
    var clubName = ""
    let open: () -> Void
    @Environment(\.clock) private var clock
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        switch shown {
        case .TakenDown:
            TakenDownPlaceholder(text: ClubModerationTexts.shared.takenDownBy(clubName: clubName))
        case .Hidden:
            HiddenCollapse(show: open)
        default:
            whole
        }
    }

    /// The author and the start of the thread's text, its mentions coloured (feed/mentions).
    @ViewBuilder private var line: some View {
        let line = AppStrings.string(ClubPageTexts.shared.threadLine(thread: thread))
        if let words = ClubPageTexts.shared.threadWords(thread: thread) {
            CutMentionedText(text: words.within(line: line), lines: 1, font: .footnote)
        } else {
            Text(verbatim: line).font(.footnote).lineLimit(1)
        }
    }

    private var whole: some View {
        let texts = ClubDiscussionTexts.shared
        return Button(action: open) {
            HStack(alignment: .top, spacing: 12) {
                VStack(alignment: .leading, spacing: 4) {
                    HStack(spacing: 6) {
                        if isNew {
                            UnreadDot()
                        }
                        if thread.pin != nil {
                            Image(.pin).imageScale(.small).foregroundStyle(.secondary)
                        }
                        Text(verbatim: thread.title)
                            .font(.body.weight(isNew ? .semibold : .regular))
                            .lineLimit(typeSize.isAccessibilitySize ? nil : 2)
                    }
                    if let badge = texts.badge(thread: thread) {
                        MarkBadge(text: badge)
                    }
                    line.foregroundStyle(.secondary)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                VStack(alignment: .trailing, spacing: 2) {
                    HStack(spacing: 4) {
                        Image(.comment).imageScale(.small).foregroundStyle(.secondary)
                        Text(ClubPageTexts.shared.replyCount(thread: thread))
                            .font(.subheadline.weight(.semibold))
                            .monospacedDigit()
                    }
                    Text(verbatim: clock.string(texts.lastActivityShort(thread: thread, now: clock.now, zone: clock.kotlinZone)))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                .fixedSize()
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .rowBand(selected ? Color.selectedRow : nil)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(
            Text(
                verbatim: clock.string(
                    ClubPageTexts.shared.threadSpoken(thread: thread, unread: isNew, now: clock.now, zone: clock.kotlinZone)))
        )
        .accessibilityAddTraits(selected ? [.isButton, .isSelected] : .isButton)
    }
}

extension View {
    /// Shows the New thread sheet while the club page's state holds a draft, SwiftUI's own, dropping the draft on a swipe down.
    func clubThreadSheet(_ draft: ClubThreadDraft?) -> some View {
        sheet(isPresented: .shown(draft != nil) { draft?.eventSink(ClubThreadDraftEvent.Cancel.shared) }) {
            if let draft {
                ClubThreadSheet(draft: draft)
            }
        }
    }
}

/// The New thread sheet (clubs/club-discussions "Writing a thread"), as the shared sheet: Cancel and Post in its bar, Post enabled once
/// the title isn't empty and nothing is over its limit, the list an @ opens in the text over its foot (feed/mentions); a refused post's reason (with Sign in again for a session from before
/// discussions) over the title and text fields, each counting near its limit and red past it; then the photos and what it shares as
/// strips that open in place, the share strip's one picker grouped by kind (recent activities, starred segments, recent dives' sites).
/// Photos come from the library's picker through the photo compression (`PhotoPick`).
struct ClubThreadSheet: View {
    let draft: ClubThreadDraft
    @State private var title: TextFieldModel
    @State private var text: TextFieldModel
    @State private var photosOpen = false
    @State private var embedOpen: Bool
    @State private var picked: [PhotosPickerItem] = []
    @State private var preparing = false
    @Environment(\.clock) private var clock

    private static let tile: CGFloat = 72

    init(draft: ClubThreadDraft) {
        self.draft = draft
        _title = State(initialValue: TextFieldModel(draft.title))
        _text = State(initialValue: TextFieldModel(draft.text))
        // Open from the start only for a draft that already shares something (a sheet restored with its choice), as the shared sheet.
        _embedOpen = State(initialValue: draft.embed != nil)
    }

    var body: some View {
        let texts = ClubDiscussionTexts.shared
        NavigationStack {
            Form {
                if let notice = draft.signInNotice {
                    Section {
                        SignInAgainNoticeRow(notice: notice, alignment: .leading) { send(ClubThreadDraftEvent.SignInAgain.shared) }
                    }
                }
                Section {
                    AppTextField(
                        label: .clubThreadTitle, model: title, state: draft.title, layout: .multiline,
                        supportingText: texts.titleCounter(draft: draft).map { AppStrings.string($0) }, isError: !draft.titleFits)
                    MentionField(
                        label: Text(.clubThreadText), model: text, state: draft.text, mentions: draft.mentions,
                        supportingText: texts.textCounter(draft: draft).map { AppStrings.string($0) }, isError: !draft.textFits)
                }
                Section {
                    DisclosureGroup(isExpanded: $photosOpen) {
                        photos
                        // feed/photo-descriptions: the thread posts from its bar, so the reminder sits under the photos.
                        PhotoReminderNote(descriptions: draft.descriptions)
                    } label: {
                        StripLabel(Text(.clubThreadPhotos), summary: Text(texts.photosSummary(draft: draft)))
                    }
                    DisclosureGroup(isExpanded: $embedOpen) {
                        ChoiceList(
                            Text(.clubThreadShare),
                            groups: texts.embedGroups(draft: draft, now: clock.now, zone: clock.kotlinZone).map {
                                ChoiceGroup(title: $0.title.map { Text($0) }, options: $0.optionItems)
                            },
                            selected: texts.chosenEmbed(draft: draft)
                        ) { send(texts.chooseEmbed(key: $0)) }
                    } label: {
                        StripLabel(Text(.clubThreadShare), summary: Text(texts.embedSummary(draft: draft)))
                    }
                }
            }
            .disabled(draft.posting)
            .formFoot(draft.mentions)
            .navigationTitle(Text(texts.newThread))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(.actionCancel) { send(ClubThreadDraftEvent.Cancel.shared) }
                }
                ToolbarItem(placement: .confirmationAction) {
                    AppBarAction(.clubThreadPost, busy: draft.posting, smallSpinner: true, enabled: draft.canPost) {
                        send(ClubThreadDraftEvent.Post.shared)
                    }
                }
            }
        }
        .photosPicked($picked, preparing: $preparing) { send(ClubThreadDraftEvent.PhotosPicked(photos: $0)) }
        .photoDescriptionSheet(draft.descriptions) { index in
            let chosen = draft.photos.elements(as: PickedPhoto.self)
            if index < chosen.count {
                PickedPhotoThumbnail(bytes: chosen[index].bytes, size: 240) { Color(.tertiarySystemFill) }.frame(width: 240, height: 240)
            }
        }
    }

    /// The photos picked so far, each with Remove, then a tile to pick more while the thread can hold them.
    private var photos: some View {
        let chosen = draft.photos.elements(as: PickedPhoto.self)
        return ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(chosen.indices, id: \.self) { index in
                    RemovablePhotoTile(
                        size: Self.tile, cornerStyle: .continuous, inset: 2,
                        label: Text(
                            PhotoLabels.shared.of(alt: chosen[index].alt, index: Int32(index), count: Int32(chosen.count), subject: nil)),
                        removeLabel: Text(PhotoLabels.shared.remove(index: Int32(index), count: Int32(chosen.count)))
                    ) {
                        send(ClubThreadDraftEvent.RemovePhoto(index: Int32(index)))
                    } picture: {
                        PickedPhotoThumbnail(bytes: chosen[index].bytes, size: Self.tile) { Color(.tertiarySystemFill) }
                    }
                    .photoAltChip(draft.descriptions, index: index)
                }
                if draft.canAddPhotos {
                    PhotosPicker(
                        selection: $picked, maxSelectionCount: max(Int(draft.photosLeft), 1), matching: .images,
                        preferredItemEncoding: .current
                    ) { [tile = AddPhotoTile(size: Self.tile, captioned: false, preparing: preparing)] in
                        tile
                    }
                    .buttonStyle(.plain)
                    .disabled(preparing)
                }
            }
            .padding(.vertical, 4)
        }
        .scrollClipDisabled()
    }

    private func send(_ event: any ClubThreadDraftEvent) {
        draft.eventSink(event)
    }
}

#if DEBUG
    #Preview("New thread") {
        SamplePages(Samples.clubDiscussionsVariants.filter { $0.key.hasPrefix("compose") }) { state in
            if let draft = state.compose { ClubThreadSheet(draft: draft) }
        }
        .environment(\.clock, Samples.clock)
    }
#endif
