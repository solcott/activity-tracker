import SwiftUI

/// Every report on a segment (segments/trail-reports), or on a crag or water spot (sites/crags), drawn from the states
/// `TrailReportsPresenter` and `SiteReportsPresenter` publish and pushed over the place's page: "Last 14 days · 5 reports", then
/// "Older · 3" with its reports muted, each a strip (a disclosure row: its author's picture, name and age over its tags and photo count)
/// opening in place, one at a time from `state.openReport`, the newest at first, to its tags, note and photos (a photo opens the viewer),
/// with a menu offering Report and Block (which asks first) on someone else's report or Delete on the viewer's own; the next page loads at
/// the end. Report opens the native report sheet (`reporting(_:)`). Every word is Kotlin's (`TrailReportRow`, `TrailReportTexts`).
struct TrailReportsView: View {
    let state: TrailReportsState
    /// The report whose author Block asks about.
    @State private var blocking: TrailReportRow?
    /// The reports on screen, by URI, which say when the list has got to the one it opens at.
    @State private var onScreen: Set<String> = []

    var body: some View {
        ScrollViewReader { proxy in
            PagedList(
                state.reports, of: TrailReportRow.self, errorKind: .LoadTrailReports, id: { $0.uri },
                sections: sections, retry: retry, loadMore: { send(TrailReportsEvent.LoadMore.shared) }
            ) {
                ListErrorRow(state.error)
            } row: { row in
                TrailReportRowView(
                    row: row, open: state.isOpen(row: row), offersReport: state.reporting.available,
                    shown: { if $0 { onScreen.insert(row.uri) } else { onScreen.remove(row.uri) } }, send: send
                ) { blocking = row }
            } empty: {
                EmptyMessage(.trailConditionsNone)
            }
            .task(id: landing) { await land(proxy) }
        }
        .pageTitle(Text(verbatim: state.name), subtitle: Text(.trailConditionsTitle))
        .cardSpacing()
        .stripMotion(state.openReport)
        .blockConfirmation(blocking, title: \.blockTitle, isPresented: .shown(blocking != nil) { blocking = nil }) { row in
            send(TrailReportsEvent.Block(uri: row.uri))
        }
        .reporting(state.reporting)
    }

    /// The rows under their headings: a section starts at each row Kotlin heads (`TrailReportsState.heading`).
    private func sections(_ rows: [TrailReportRow]) -> [PagedSection<TrailReportRow>] {
        var sections: [PagedSection<TrailReportRow>] = []
        for (index, row) in rows.enumerated() {
            if let heading = state.heading(index: Int32(index)) {
                sections.append(PagedSection(id: row.uri, header: AppStrings.string(heading), items: [row]))
            } else if let last = sections.popLast() {
                sections.append(PagedSection(id: last.id, header: last.header, items: last.items + [row]))
            } else {
                sections.append(PagedSection(id: row.uri, header: nil, items: [row]))
            }
        }
        return sections
    }

    /// The report a mention's Inbox row or a link opened the list at, once it's listed.
    private var landing: String? {
        state.landOn.flatMap { uri in state.reports.items.contains { ($0 as? TrailReportRow)?.uri == uri } ? uri : nil }
    }

    /// Opens the list at that report, open already. Left on the way, it lands when the page is back.
    private func land(_ proxy: ScrollViewProxy) async {
        guard let landing else { return }
        await proxy.land(on: landing, anchor: .top) { onScreen.contains(landing) }
        guard !Task.isCancelled else { return }
        send(TrailReportsEvent.Landed.shared)
    }

    private func retry() {
        send(TrailReportsEvent.Retry.shared)
    }

    private func send(_ event: any TrailReportsEvent) {
        state.eventSink(event)
    }
}

/// One report as a strip: its author's picture and "Maya Chen · 2 days ago" over its tags and photo count; open, its tags, note and photos
/// as one body, then the menu. An older one is muted.
private struct TrailReportRowView: View {
    let row: TrailReportRow
    let open: Bool
    /// Whether Report is offered: a labeler is set up (`Reporting.available`).
    let offersReport: Bool
    /// Told when its strip comes on screen and leaves it.
    let shown: (Bool) -> Void
    let send: (any TrailReportsEvent) -> Void
    let block: () -> Void

    var body: some View {
        DisclosureGroup(
            isExpanded: Binding(get: { open }, set: { now in if now != open { send(TrailReportsEvent.ToggleReport(uri: row.uri)) } })
        ) {
            // One body under the row, at the name's inset, with no hairlines inside: the tags, note and photos, then the menu.
            VStack(alignment: .leading, spacing: 12) {
                Group {
                    let tags = row.shownTags
                    if !tags.isEmpty {
                        ConditionTags(tags: tags)
                    }
                    if let note = row.note {
                        MentionedText(text: note, selectable: true) { send(TrailReportsEvent.OpenMention(target: $0)) }
                    }
                }
                .opacity(row.current ? 1 : 0.6)
                let photos = row.shownPhotos
                if !photos.isEmpty {
                    TrailPhotoStrip(photos: photos, size: 72) { send(TrailReportsEvent.OpenPhoto(uri: row.uri, position: Int32($0 + 1))) }
                        .opacity(row.current ? 1 : 0.6)
                }
                HStack {
                    Spacer()
                    menu
                }
            }
            // The disclosure row insets its content already; this lines it up with the name, past the avatar.
            .padding(.leading, 22)
        } label: {
            HStack(spacing: 10) {
                // A club's report goes under the club's rounded square, as a club is drawn everywhere.
                if let club = row.club, let clubDid = row.clubDid {
                    ClubAvatar(did: clubDid, name: club, avatar: row.avatar, size: 32)
                } else {
                    Avatar(
                        url: row.avatar, name: AppStrings.string(LabelText.shared.name(name: row.author)), size: 32,
                        blurred: row.avatarBlurred)
                }
                StripLabel(
                    Text(row.title)
                        .foregroundStyle(row.current ? .primary : .secondary),
                    summary: row.summary.map { Text($0) })
            }
            // The strip's own, not the group's: opened, its body is another row of the list, which comes and goes by itself.
            .onAppear { shown(true) }
            .onDisappear { shown(false) }
        }
    }

    private var menu: some View {
        Menu {
            RiderMenuItems(
                own: row.own, removal: .trailReportDelete, offersReport: offersReport,
                remove: { send(TrailReportsEvent.Delete(uri: row.uri)) }, report: { send(TrailReportsEvent.Report(uri: row.uri)) },
                block: block)
        } label: {
            AppIconLabel(.more).foregroundStyle(.secondary)
        }
        .buttonStyle(.borderless)
        // Inside the disclosure row the menu would take the accent; it stays ink muted, as everywhere else.
        .tint(.secondary)
        .accessibilityLabel(Text(MediaGalleryTexts.shared.more))
    }
}

/// Trail photos full screen on black (segments/trail-reports), drawn from the states `TrailPhotosPresenter` publishes: swiped a photo
/// at a time through the list they were opened from, Close, "1 of 16" and a menu with Report and Block (which asks first) on someone
/// else's photo or Remove from trail on the viewer's own; under the photo, on the gallery's dark scrim, the person row (picture, name,
/// age), the report's tags, its alt text, See report and See segment. A labelled photo is covered by its reason until the viewer shows it.
struct TrailPhotosView: View {
    let state: TrailPhotosState
    @State private var confirmingBlock = false
    /// The labelled photos the viewer has chosen to see, by index.
    @State private var revealed: Set<Int> = []
    /// The photo zoomed, by URL: zoom is the view's alone, as the shared gallery's is, and holds the pager still on that photo.
    @State private var zoomedURL: String?

    var body: some View {
        let pages = state.pages
        let index = min(Int(state.index), max(pages.count - 1, 0))
        GalleryFrame(
            state.content, errorKind: .LoadTrailReports, error: state.error, retry: retry, back: { send(TrailPhotosEvent.Back.shared) }
        ) {
            if !pages.isEmpty {
                if let zoomedURL, pages[index].url == zoomedURL {
                    ZoomablePhoto(url: zoomedURL) { self.zoomedURL = nil }
                        .ignoresSafeArea()
                        .accessibilityLabel(photoDescription(pages[index]))
                } else {
                    TabView(selection: Binding(get: { index }, set: { send(TrailPhotosEvent.Show(index: Int32($0))) })) {
                        ForEach(Array(pages.enumerated()), id: \.offset) { offset, page in
                            photo(page, index: offset).tag(offset)
                        }
                    }
                    .tabViewStyle(.page(indexDisplayMode: .never))
                    .ignoresSafeArea()
                }
            }
        } bar: {
            bar(pages.indices.contains(index) ? pages[index] : nil)
        } caption: {
            if pages.indices.contains(index) {
                caption(pages[index])
            }
        }
        .blockConfirmation(pages.indices.contains(index) ? pages[index] : nil, title: \.blockTitle, isPresented: $confirmingBlock) { _ in
            send(TrailPhotosEvent.Block.shared)
        }
        .statusBarHidden(zoomedURL != nil)
        .reporting(state.reporting)
    }

    /// Close, and the position and the photo's menu at the other end.
    private func bar(_ page: TrailPhotoPage?) -> some View {
        GalleryChrome(counter: state.position, showsMenu: page?.offersMenu == true, close: { send(TrailPhotosEvent.Back.shared) }) {
            if let page {
                RiderMenuItems(
                    own: page.own, removal: .trailPhotoRemove, offersReport: state.reporting.available,
                    remove: { send(TrailPhotosEvent.Remove.shared) }, report: { send(TrailPhotosEvent.Report.shared) },
                    block: { confirmingBlock = true })
            }
        }
    }

    /// Who took it and when, with which tags; its alt text; and See report and See segment. The land manager's photo (segments/path-media)
    /// shows its credit instead, with no report or segment.
    @ViewBuilder private func caption(_ page: TrailPhotoPage) -> some View {
        if page.official, let credit = page.credit {
            VStack(alignment: .leading, spacing: 4) {
                if let alt = page.alt, !alt.isEmpty {
                    Text(verbatim: alt).font(.headline)
                }
                CreditLines(credit, color: .white.opacity(0.8), link: .white)
            }
            .galleryCaption()
        } else {
            riderCaption(page)
        }
    }

    private func riderCaption(_ page: TrailPhotoPage) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 10) {
                Avatar(
                    url: page.avatar, name: AppStrings.string(LabelText.shared.name(name: page.author)), size: 32,
                    blurred: page.avatarBlurred)
                VStack(alignment: .leading, spacing: 0) {
                    Text(LabelText.shared.name(name: page.author)).font(.headline)
                    Text(page.age).font(.subheadline).foregroundStyle(.white.opacity(0.8))
                }
            }
            .accessibilityElement(children: .combine)
            if let tags = page.tags {
                Text(tags).font(.subheadline)
            }
            if let alt = page.alt, !alt.isEmpty {
                Text(verbatim: alt).font(.footnote).foregroundStyle(.white.opacity(0.7)).lineLimit(4)
            }
            HStack(spacing: 20) {
                AppTextButton(.trailPhotoSeeReport) { send(TrailPhotosEvent.OpenReport.shared) }
                if page.offersSegment {
                    AppTextButton(.trailPhotoSeeSegment) { send(TrailPhotosEvent.OpenSegment.shared) }
                }
            }
            .font(.subheadline.weight(.semibold))
            .padding(.top, 4)
        }
        .galleryCaption()
    }

    /// A page: the photo fitted to the screen, or its label's cover with Show.
    @ViewBuilder private func photo(_ page: TrailPhotoPage, index: Int) -> some View {
        if let blur = page.blur, !revealed.contains(index) {
            CoveredPhoto(reason: Text(blur), show: Text(.trailPhotoHidden), style: .screen) {
                revealed.insert(index)
            } picture: {
                RemoteImage(page.url, fits: true) { Color.clear }
            }
        } else {
            RemoteImage(page.url, fits: true) { Color.clear }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .contentShape(Rectangle())
                .onTapGesture { zoomedURL = page.url }
                .accessibilityElement()
                .accessibilityLabel(photoDescription(page))
                .accessibilityHint(Text(MediaGalleryTexts.shared.zoomHint))
                .accessibilityAddTraits([.isImage, .isButton])
                .accessibilityAction { zoomedURL = page.url }
        }
    }

    private func photoDescription(_ page: TrailPhotoPage) -> Text {
        Text(LabelText.shared.photoDescription(alt: page.alt))
    }

    private func retry() {
        send(TrailPhotosEvent.Retry.shared)
    }

    private func send(_ event: any TrailPhotosEvent) {
        state.eventSink(event)
    }
}

/// A trail report's or photo's menu items: on the viewer's own, its removal (worded `removal`); on anyone else's, Report while a labeler
/// is set up (`offersReport`), then Block.
private struct RiderMenuItems: View {
    let own: Bool
    let removal: LocalizedStringResource
    let offersReport: Bool
    let remove: () -> Void
    let report: () -> Void
    let block: () -> Void

    var body: some View {
        if own {
            Button(role: .destructive, action: remove) {
                Text(removal)
            }
        } else {
            if offersReport {
                Button(action: report) {
                    Text(.actionReport)
                }
            }
            Button(role: .destructive, action: block) {
                Text(.actionBlock)
            }
        }
    }
}

extension View {
    /// Block's confirmation for `subject`'s author, titled by Kotlin (`blockTitle`), as a profile or comment asks it.
    fileprivate func blockConfirmation<Subject>(
        _ subject: Subject?, title: @escaping (Subject) -> any AppText, isPresented: Binding<Bool>, block: @escaping (Subject) -> Void
    ) -> some View {
        alert(subject.map { Text(title($0)) } ?? Text(verbatim: ""), isPresented: isPresented, presenting: subject) { subject in
            Button(role: .destructive) {
                block(subject)
            } label: {
                Text(.actionBlock)
            }
            Button(.actionCancel, role: .cancel) {}
        } message: { _ in
            Text(ReportTexts.shared.blockConfirmMessage)
        }
    }
}

#if DEBUG
    #Preview("Trail reports") {
        SamplePages(Samples.trailReports) { state in NavigationStack { TrailReportsView(state: state) } }
    }

    #Preview("Trail photos") {
        NavigationStack { TrailPhotosView(state: Samples.trailPhotos) }
    }
#endif
