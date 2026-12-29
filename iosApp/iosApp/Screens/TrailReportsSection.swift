import PhotosUI
import SwiftUI

/// What a segment is like now on its native page (segments/trail-reports): the Conditions section between the elevation profile and the
/// boards, and, over the page, the report sheet with adding photos from the viewer's rides and the question before a non-public ride's
/// photo is shared. Every word and condition is Kotlin's (`TrailReportTexts`, `ReportFields`), shared with the Compose page.

/// The Conditions group, its heading opening every report when there are any: the lead tag in large type (Closed in red with its symbol), the riders line, the other tags, the newest note
/// with its author, or that nothing is current and the last report; all of which opens every report. Then the photo strip, See all, and
/// for a viewer who may report, the question after a recent ride with Report conditions and Add photos.
struct TrailConditionsSection: View {
    let fields: TrailReportFields
    let card: ConditionsCard
    /// Opens the steward's work day (segments/trail-updates).
    var openWorkday: (String) -> Void = { _ in }
    /// Whether this card leads a place page's map sheet (a crag's, sites/crags): its leading rows are marked (`mapSheetLead()`), never
    /// the `Section`, which the mark would fold.
    var lead = false
    /// The space above its heading.
    var top: CGFloat = PageRhythm.sectionGap

    var body: some View {
        OpenGroup(top: top) {
            rows.openQuiet()
        } heading: {
            // The one Trail conditions heading, as the trail page's: its count, then the mark while it opens the reports, trailing.
            if card.opensReports {
                Button(action: openReports) { heading.contentShape(Rectangle()) }.buttonStyle(.plain)
            } else {
                heading
            }
        }
    }

    private var heading: some View {
        SectionHeader(
            Text(.trailConditionsTitle),
            trailing: {
                HStack(spacing: 6) {
                    if let count = card.count { Text(count).font(.footnote).foregroundStyle(.secondary) }
                    if card.opensReports { DisclosureMark() }
                }
            })
    }

    @ViewBuilder private var rows: some View {
        // What the trail's steward says leads the card (segments/trail-updates).
        if let steward = card.steward {
            StewardCardRows(card: steward, openWorkday: openWorkday, lead: lead)
        }
        if let band = card.official {
            OfficialBandView(band: band).leadUnless(!lead).openInsets(vertical: 6)
        }
        // With no report on a crag or spot there is nothing to list, so its summary opens nothing (sites/crags).
        if card.opensReports {
            Button(action: openReports) {
                summary.frame(maxWidth: .infinity, alignment: .leading).contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityElement(children: .combine)
            .accessibilityAddTraits(.isButton)
            .leadUnless(!lead)
            .openInsets(vertical: 6)
        } else {
            summary.accessibilityElement(children: .combine).leadUnless(!lead).openInsets(vertical: 6)
        }
        let photos = card.shownPhotos
        if !photos.isEmpty {
            TrailPhotoStrip(photos: photos, more: card.morePhotos) { send(TrailReportEvent.OpenPhoto(index: Int32($0))) }
                .openInsets(vertical: 6)
            if let seeAll = card.seeAll {
                Button {
                    send(TrailReportEvent.OpenPhoto(index: 0))
                } label: {
                    Text(seeAll).foregroundStyle(.tint)
                }
            }
        }
        if card.offersReport {
            if let ask = card.ask {
                Text(ask)
            }
            Button {
                send(TrailReportEvent.Open.shared)
            } label: {
                Label {
                    Text(.trailReportConditions).foregroundStyle(.tint)
                } icon: {
                    Image(.report)
                }
            }
            if card.offersAddPhotos {
                Button {
                    send(TrailReportEvent.OpenAddPhotos.shared)
                } label: {
                    Label {
                        Text(.trailAddPhotos).foregroundStyle(.tint)
                    } icon: {
                        Image(AppIcon.addPhoto)
                    }
                }
            }
        }
        // The steward's or land manager's status change, for a viewer who may post for them (sites/crags).
        if card.offersStatus {
            Button {
                send(TrailReportEvent.OpenStatus.shared)
            } label: {
                Label {
                    Text(.stewardChangeStatus).foregroundStyle(.tint)
                } icon: {
                    Image(AppIcon.closed)
                }
            }
        }
    }

    private func openReports() {
        send(TrailReportEvent.OpenReports.shared)
    }

    /// The conditions themselves, or that none are current.
    @ViewBuilder private var summary: some View {
        VStack(alignment: .leading, spacing: 6) {
            if let lead = card.lead {
                // Under a steward's word the riders' lead steps down to a headline, so the band stays the card's headline (DESIGN.md
                // "The One Authority Rule").
                ConditionLead(text: lead, closed: card.closed, font: card.quietLead ? .headline : .title2.weight(.bold))
            }
            // A water spot's cells, one per group (sites/water-spots).
            if card.hasCells {
                ConditionCellsRow(cells: card.shownCells)
            }
            if let line = card.leadLine {
                Text(line).font(.subheadline).foregroundStyle(.secondary)
            }
            if let empty = card.empty {
                Text(empty).font(.headline)
            }
            if let detail = card.emptyDetail {
                Text(detail).font(.subheadline).foregroundStyle(.secondary)
            }
            let tags = card.shownTags
            if !tags.isEmpty {
                ConditionTags(tags: tags)
            }
            if let note = card.note {
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Text(LabelText.shared.name(name: note.author)).font(.subheadline.weight(.semibold))
                        Text(note.age).font(.subheadline).foregroundStyle(.secondary)
                    }
                    MentionedText(text: note.text, font: .subheadline)
                }
                .padding(.top, 2)
            }
        }
        .padding(.vertical, 4)
    }

    private func send(_ event: any TrailReportEvent) {
        fields.eventSink(event)
    }
}

/// What the land manager says (segments/official-trail-status), as a band of its own above the riders' word: closed in red on a red tint
/// behind the closed symbol, open on the system's quiet fill behind a check, never green (green is for difficulty). One element to
/// VoiceOver; it grows with Dynamic Type rather than truncating. Kotlin's `OfficialStatusBand` says what it reads.
struct OfficialBandView: View {
    let band: OfficialStatusBand

    var body: some View {
        StatusBand(closed: band.closed, title: band.title, detail: band.detail, detailTinted: true)
    }
}

/// A status band, a land manager's or a steward's line: `title` over `detail`, closed in red on a red tint behind the closed symbol, open
/// on the system's quiet fill behind a check. `detailTinted` draws the detail in the band's colour (red while closed); otherwise it is the
/// system's secondary label colour, not the hierarchical style, which would be the band's red dimmed. One element to VoiceOver.
struct StatusBand: View {
    let closed: Bool
    let title: any AppText
    let detail: (any AppText)?
    let detailTinted: Bool
    /// The clock its times of day are read on ("Checked 5:40 AM"), so a preview's or a snapshot's fixed clock words them too.
    @Environment(\.clock) private var clock

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 10) {
            Image(closed ? AppIcon.closed : AppIcon.check)
                .foregroundStyle(closed ? AnyShapeStyle(.error) : AnyShapeStyle(.secondary))
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                clock.text(title).font(.subheadline.weight(.semibold))
                if let detail {
                    clock.text(detail).font(.footnote).foregroundStyle(detailStyle)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .foregroundStyle(closed ? AnyShapeStyle(.error) : AnyShapeStyle(.primary))
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .background(
            closed ? AnyShapeStyle(Color.error.opacity(0.12)) : AnyShapeStyle(Color(.secondarySystemFill)),
            in: RoundedRectangle(cornerRadius: 8, style: .continuous),
        )
        .accessibilityElement(children: .combine)
    }

    private var detailStyle: AnyShapeStyle {
        guard detailTinted else { return AnyShapeStyle(Color.secondary) }
        return closed ? AnyShapeStyle(.error) : AnyShapeStyle(.secondary)
    }
}

/// A condition leading a summary: Closed in the error colour with its symbol, so it reads without colour too; anything else plain.
struct ConditionLead: View {
    let text: any AppText
    let closed: Bool
    var font: Font = .body

    var body: some View {
        HStack(spacing: 6) {
            if closed {
                Image(.closed).accessibilityHidden(true)
            }
            Text(text)
        }
        .font(font)
        .foregroundStyle(closed ? AnyShapeStyle(.error) : AnyShapeStyle(.primary))
    }
}

/// Condition tags as neutral tonal chips that wrap.
struct ConditionTags: View {
    let tags: [any AppText]

    var body: some View {
        FlowRow(spacing: 6, lineSpacing: 6) {
            ForEach(Array(tags.enumerated()), id: \.offset) { _, tag in
                // Closed in red with its symbol, as the lead and the Compose chips draw it, so it never reads as just another tag.
                if TrailReportTexts.shared.isClosed(tag: tag) {
                    HStack(spacing: 4) {
                        Image(.closed).accessibilityHidden(true)
                        Text(tag)
                    }
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(.error)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(Color.error.opacity(0.15), in: Capsule())
                } else {
                    Text(tag)
                        .font(.footnote)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(Color(.tertiarySystemFill), in: Capsule())
                }
            }
        }
    }
}

/// Trail photos in a row of squares sharing the width, none larger than `size` (Kotlin gives at most a strip's worth): "+13" over the
/// last when there are more, and a photo under a media label blurred behind its reason until a tap shows it. A tap on a shown photo
/// opens it at its index.
struct TrailPhotoStrip: View {
    let photos: [PhotoThumb]
    var more: (any AppText)?
    var size: CGFloat = 96
    /// Opens a photo; nil draws the photos with no tap.
    var open: ((Int) -> Void)?

    /// The labelled photos the viewer has chosen to see here.
    @State private var revealed: Set<Int> = []

    var body: some View {
        HStack(spacing: 8) {
            ForEach(Array(photos.enumerated()), id: \.offset) { index, photo in
                Color.clear
                    .aspectRatio(1, contentMode: .fit)
                    .overlay { tile(photo, index: index) }
                    .frame(maxWidth: size)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var shape: RoundedRectangle { RoundedRectangle(cornerRadius: 10, style: .continuous) }

    @ViewBuilder private func tile(_ photo: PhotoThumb, index: Int) -> some View {
        // The square comes from a clear shape: a filling picture in a flexible frame would size the frame to itself and spill out of the
        // tile.
        let picture = Color.clear
            .overlay { RemoteImage(photo.url, maxSize: CGSize(width: size, height: size)) { Color(.secondarySystemFill) } }
            .clipped()
        if let blur = photo.blur, !revealed.contains(index) {
            CoveredPhoto(reason: Text(blur), show: Text(.trailPhotoHidden), style: .smallTile) {
                revealed.insert(index)
            } picture: {
                picture
            }
            .clipShape(shape)
        } else {
            let last = index == photos.count - 1
            let covered =
                picture
                .overlay {
                    if last, let more { MorePhotosOverlay(more: more) }
                }
                .clipShape(shape)
            Group {
                if let open {
                    Button {
                        open(index)
                    } label: {
                        covered
                    }
                    .buttonStyle(.borderless)
                } else {
                    covered.accessibilityElement(children: .ignore)
                }
            }
            .accessibilityLabel(Text(LabelText.shared.photoDescription(alt: photo.alt)))
            .accessibilityValue(last ? (more.map { Text($0) } ?? Text(verbatim: "")) : Text(verbatim: ""))
            .accessibilityAddTraits(.isImage)
        }
    }
}

extension View {
    /// Shows `ReportFields`' report sheet over the page, SwiftUI's own, sending Close on a swipe down.
    func trailReportSheet(_ fields: TrailReportFields) -> some View {
        sheet(isPresented: .shown(fields.sheet != nil) { fields.eventSink(TrailReportEvent.Close.shared) }) {
            if let sheet = fields.sheet {
                TrailReportSheetView(sheet: sheet, fields: fields)
            }
        }
    }
}

/// The report sheet: "How's the trail?" with what the viewer rode, Cancel and Post report in its bar; the Surface and On the trail tags
/// as checkmark rows (Closed in red), the note with its count, the photos picked with the library's picker and from the viewer's rides
/// (pushed in the sheet's own stack), and that the report is public. Posting a non-public ride's photo asks first.
struct TrailReportSheetView: View {
    let sheet: TrailReportSheet
    let fields: TrailReportFields
    @State private var note: TextFieldModel
    @State private var picked: [PhotosPickerItem] = []
    @State private var preparing = false

    init(sheet: TrailReportSheet, fields: TrailReportFields) {
        self.sheet = sheet
        self.fields = fields
        _note = State(initialValue: TextFieldModel(sheet.note))
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Text(sheet.subtitle).font(.subheadline).foregroundStyle(.secondary)
                }
                if !sheet.shownSurface.isEmpty {
                    tagSection(sheet.surfaceTitle, tags: sheet.shownSurface)
                }
                // A water spot's groups, each under its heading, and the water's stepper (sites/water-spots).
                ForEach(Array(sheet.shownGroups.enumerated()), id: \.offset) { _, group in
                    tagSection(group.title, tags: group.shownToggles)
                }
                if let water = sheet.water {
                    WaterStepperSection(water: water) { send(TrailReportEvent.WaterTemp(tenths: $0)) }
                }
                if !sheet.shownOnTrail.isEmpty {
                    tagSection(sheet.onTrailTitle, tags: sheet.shownOnTrail)
                }
                Section {
                    MentionField(
                        label: Text(.trailReportNote), model: note, state: sheet.note, mentions: sheet.mentions,
                        supportingText: AppStrings.string(sheet.noteCount),
                        isError: !sheet.noteFits)
                }
                photos
                FormErrorSection(fields.error)
            }
            .disabled(sheet.posting)
            .formFoot(sheet.mentions)
            .navigationTitle(Text(sheet.title))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(.actionCancel) { send(TrailReportEvent.Close.shared) }
                }
                ToolbarItem(placement: .confirmationAction) {
                    AppBarAction(.trailReportPost, busy: sheet.posting, smallSpinner: true, enabled: sheet.canPost) {
                        send(TrailReportEvent.Post.shared)
                    }
                }
            }
            .navigationDestination(
                isPresented: .shown(fields.addPhotos != nil) { send(TrailReportEvent.CloseAddPhotos.shared) }
            ) {
                if let adding = fields.addPhotos {
                    TrailAddPhotosView(adding: adding, send: send)
                }
            }
        }
        .alert(
            Text(.trailReportShareTitle),
            isPresented: .shown(fields.confirmingShare) { send(TrailReportEvent.ConfirmShare(share: false)) }
        ) {
            Button(.trailReportShareConfirm) { send(TrailReportEvent.ConfirmShare(share: true)) }
            Button(.actionCancel, role: .cancel) { send(TrailReportEvent.ConfirmShare(share: false)) }
        } message: {
            Text(.trailReportShareBody)
        }
        .photosPicked($picked, preparing: $preparing) { send(TrailReportEvent.AddPicked(photos: $0)) }
        .reportPhotoDescriptionSheet(sheet.descriptions, photos: sheet.shownPhotos)
    }

    /// One group of tags as chips (`ConditionTagChips`), filled while chosen, under its heading when it has one.
    @ViewBuilder private func tagSection(_ title: (any AppText)?, tags: [TagToggle]) -> some View {
        if let title {
            Section {
                ConditionTagChips(tags: tags) { send(TrailReportEvent.Toggle(value: $0)) }
            } header: {
                SectionHeader(Text(title))
            }
        } else {
            Section {
                ConditionTagChips(tags: tags) { send(TrailReportEvent.Toggle(value: $0)) }
            }
        }
    }

    /// The photos picked so far, each with Remove; then, while the report can hold more, the library's picker and the viewer's rides.
    private var photos: some View {
        ReportPhotosSection(
            photos: sheet.shownPhotos, room: Int(sheet.room), canAdd: sheet.canAddPhotos, picked: $picked, preparing: preparing,
            addLabel: .trailPhotosChoose, remove: { send(TrailReportEvent.RemovePhoto(key: $0)) }, descriptions: sheet.descriptions
        ) {
            // A crag's report adds new photos alone, so it offers no rides (sites/crags).
            if sheet.offersRides {
                AppListRow(opens: { send(TrailReportEvent.OpenAddPhotos.shared) }) {
                    Label {
                        Text(.trailPhotosFromRides)
                    } icon: {
                        Image(.ride)
                    }
                    .foregroundStyle(.tint)
                }
            }
        } footer: {
            VStack(alignment: .leading, spacing: 8) {
                Text(sheet.photosLimit)
                Text(sheet.notice)
            }
        }
    }

    private func send(_ event: any TrailReportEvent) {
        fields.eventSink(event)
    }
}

/// Adding photos from the viewer's own rides on the segment: a section per ride, newest first, titled with its date and name and its
/// visibility, its photos ticked while chosen and dimmed once the report is full; Add in the bar once anything is ticked.
struct TrailAddPhotosView: View {
    let adding: TrailAddPhotos
    let send: (any TrailReportEvent) -> Void

    private static let tile: CGFloat = 96

    var body: some View {
        List {
            if adding.loading {
                AppProgress().frame(maxWidth: .infinity).listRowBackground(Color.clear)
            }
            ForEach(Array(adding.shownRides.enumerated()), id: \.offset) { _, ride in
                Section {
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: Self.tile), spacing: 8)], alignment: .leading, spacing: 8) {
                        ForEach(ride.shownPhotos, id: \.key) { photo in tile(photo) }
                    }
                    .padding(.vertical, 4)
                } header: {
                    HStack {
                        Text(ride.title)
                        Spacer()
                        Text(ride.visibility)
                    }
                }
            }
        }
        .navigationTitle(Text(.trailPhotosFromRides))
        .navigationBarTitleDisplayMode(.inline)
        .safeAreaInset(edge: .bottom) {
            Text(.trailPhotosLimit)
                .font(.footnote)
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 20)
                .padding(.vertical, 8)
        }
        .appToolbar {
            ToolbarItem(placement: .confirmationAction) {
                if let add = adding.addLabel {
                    Button {
                        send(TrailReportEvent.AddTicked.shared)
                    } label: {
                        Text(add)
                    }
                }
            }
        }
    }

    private func tile(_ photo: RidePhoto) -> some View {
        Button {
            send(TrailReportEvent.TogglePhoto(key: photo.key))
        } label: {
            RemoteImage(photo.url, maxSize: CGSize(width: Self.tile, height: Self.tile)) { Color(.tertiarySystemFill) }
                .frame(width: Self.tile, height: Self.tile)
                .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                .overlay {
                    if photo.selected {
                        RoundedRectangle(cornerRadius: 8, style: .continuous).strokeBorder(.tint, lineWidth: 3)
                    }
                }
                .overlay(alignment: .topTrailing) {
                    SelectionMark(onPhoto: photo.selected)
                        .font(.title3)
                        .padding(4)
                }
                .opacity(photo.enabled ? 1 : 0.4)
        }
        .buttonStyle(.borderless)
        .disabled(!photo.enabled)
        .accessibilityLabel(Text(LabelText.shared.photoDescription(alt: photo.alt)))
        .accessibilityAddTraits(photo.selected ? .isSelected : [])
    }
}

/// A water spot's Conditions cells (sites/water-spots), as the shared `ConditionCells`: equal cells parted by hairlines, each its group's
/// label over the lead answer (a dash when nobody gave one) and how many named it, read as one element.
struct ConditionCellsRow: View {
    let cells: [ConditionCell]
    @Environment(\.stats) private var stats

    var body: some View {
        VStack(spacing: 8) {
            HStack(alignment: .top, spacing: 8) {
                ForEach(Array(cells.enumerated()), id: \.offset) { index, cell in
                    if index > 0 { Divider() }
                    VStack(alignment: .leading, spacing: 1) {
                        Text(cell.label).font(.caption2).foregroundStyle(.secondary).lineLimit(1)
                        Text(cell.shown(units: stats.units)).font(.subheadline.weight(.semibold)).lineLimit(2)
                        if let count = cell.countText {
                            Text(count).font(.caption2).foregroundStyle(.secondary)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(Text(cell.spoken(units: stats.units)))
                }
            }
            .fixedSize(horizontal: false, vertical: true)
        }
    }
}

/// A spot report's water temperature (sites/water-spots), as the shared sheet's: colder and warmer around the value in the athlete's units,
/// or "optional" until a first step gives it one; Clear takes it away again.
struct WaterStepperSection: View {
    let water: WaterStepper
    let change: (Int32?) -> Void
    @Environment(\.stats) private var stats

    var body: some View {
        Section {
            HStack(spacing: 12) {
                AppIconButton(.minus, label: .spotReportWaterLess) {
                    change(water.stepped(up: false, units: stats.units))
                }
                Text(water.shown(units: stats.units))
                    .font(.headline)
                    .foregroundStyle(water.tenthsCelsius == nil ? .secondary : .primary)
                AppIconButton(.add, label: .spotReportWaterMore) {
                    change(water.stepped(up: true, units: stats.units))
                }
                Spacer()
                if water.tenthsCelsius != nil {
                    AppTextButton(.spotReportWaterClear) { change(nil) }
                }
            }
        } header: {
            SectionHeader(Text(.spotGroupWater))
        }
    }
}

/// A sheet's group of condition tags as chips that wrap, as the shared sheets draw them: each filled while chosen, Closed with its symbol
/// so it reads without colour. Tapping one sends its value.
struct ConditionTagChips: View {
    let tags: [TagToggle]
    let toggle: (String) -> Void

    var body: some View {
        FlowRow {
            ForEach(tags, id: \.value) { tag in
                AppChip(selected: tag.selected) {
                    toggle(tag.value)
                } label: {
                    HStack(spacing: 4) {
                        if tag.warns { Image(AppIcon.closed).imageScale(.small) }
                        Text(tag.label)
                    }
                }
            }
        }
        .padding(.vertical, 4)
    }
}

/// A sheet's section of one group of condition tags (Surface, On the trail) under its heading, as `ConditionTagChips`.
struct ConditionTagSection: View {
    let title: LocalizedStringResource
    let tags: [TagToggle]
    let toggle: (String) -> Void

    var body: some View {
        Section {
            ConditionTagChips(tags: tags, toggle: toggle)
        } header: {
            SectionHeader(Text(title))
        }
    }
}

/// The photos a trail sheet will post (a rider's report, a steward's update) as a section: each with Remove, shown from its URL or, picked
/// just now, its bytes; then, while there's `room`, the library's picker under `addLabel` and the sheet's `more` rows; its `footer` under.
struct ReportPhotosSection<More: View, Footer: View>: View {
    let photos: [ReportPhotoChoice]
    let room: Int
    let canAdd: Bool
    @Binding var picked: [PhotosPickerItem]
    let preparing: Bool
    let addLabel: LocalizedStringResource
    let remove: (String) -> Void
    /// The photos' descriptions (feed/photo-descriptions): an ALT chip on each tile and the reminder under them; the sheet that edits them
    /// is `reportPhotoDescriptionSheet`, on the caller's root.
    var descriptions: PhotoDescriptions?
    @ViewBuilder let more: () -> More
    @ViewBuilder let footer: () -> Footer

    private var tile: CGFloat { 72 }

    var body: some View {
        Section {
            if !photos.isEmpty {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(Array(photos.enumerated()), id: \.element.key) { index, photo in tile(photo, index: index) }
                    }
                }
                .scrollClipDisabled()
                .padding(.vertical, 4)
                // feed/photo-descriptions: these sheets post from their own button, so the reminder sits under the photos.
                if let descriptions, descriptions.remind {
                    PhotoReminderNote(descriptions: descriptions)
                }
            }
            if canAdd, room > 0 {
                HStack {
                    PhotosPicker(selection: $picked, maxSelectionCount: room, matching: .images, preferredItemEncoding: .current) {
                        [icon = Image(.photos)] in
                        Label {
                            Text(addLabel)
                        } icon: {
                            icon
                        }
                    }
                    .disabled(preparing)
                    Spacer()
                    if preparing { AppProgress(small: true) }
                }
                more()
            }
        } header: {
            SectionHeader(Text(.trailPhotosTitle))
        } footer: {
            footer()
        }
    }

    private func tile(_ photo: ReportPhotoChoice, index: Int) -> some View {
        RemovablePhotoTile(
            size: tile, cornerStyle: .continuous, inset: 2,
            label: Text(PhotoLabels.shared.of(alt: photo.alt, index: Int32(index), count: Int32(photos.count), subject: nil)),
            removeLabel: removePhotoLabel(photos.count > 1 ? index + 1 : nil)
        ) {
            remove(photo.key)
        } picture: {
            PhotoThumbnail(picked: photo.picked, url: photo.url, size: tile, shape: Rectangle()) { Color(.tertiarySystemFill) }
        }
        .photoAltChip(descriptions, index: index)
    }
}

extension View {
    /// The describe sheet for the `photos` of a `ReportPhotosSection` (feed/photo-descriptions), put on the sheet's root: presented from the
    /// section inside its `Form`, SwiftUI dismissed the report sheet instead, losing the draft.
    func reportPhotoDescriptionSheet(_ descriptions: PhotoDescriptions?, photos: [ReportPhotoChoice]) -> some View {
        photoDescriptionSheet(descriptions) { index in
            if index < photos.count {
                PhotoThumbnail(picked: photos[index].picked, url: photos[index].url, size: 240, shape: Rectangle()) {
                    Color(.tertiarySystemFill)
                }
            }
        }
    }
}

extension ReportPhotosSection where Footer == EmptyView {
    /// A section with no footer.
    init(
        photos: [ReportPhotoChoice], room: Int, canAdd: Bool, picked: Binding<[PhotosPickerItem]>, preparing: Bool,
        addLabel: LocalizedStringResource, remove: @escaping (String) -> Void, descriptions: PhotoDescriptions? = nil,
        @ViewBuilder more: @escaping () -> More
    ) {
        self.init(
            photos: photos, room: room, canAdd: canAdd, picked: picked, preparing: preparing, addLabel: addLabel, remove: remove,
            descriptions: descriptions, more: more, footer: { EmptyView() })
    }
}
