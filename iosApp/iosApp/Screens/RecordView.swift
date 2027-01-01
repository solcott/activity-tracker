import MapKit
import SwiftUI
import UIKit

/// The sheet's three heights on the recording screen (DESIGN.md "Live capture"), as SwiftUI presentation detents.
enum RecordSheetHeight: CaseIterable {
    case down, middle, up

    /// The sheet's detent. On a phone held sideways (`compact`, a compact vertical size class) the window is under 450 points tall, so
    /// the lower heights shrink to leave the map in sight.
    func detent(compact: Bool) -> PresentationDetent {
        switch self {
        case .up: .large
        default: .height(points(compact: compact))
        }
    }

    /// The sheet's height in points at the lower two detents, and a stand-in for the top one where a preview draws it in place.
    func points(compact: Bool) -> CGFloat {
        switch self {
        case .down: compact ? 110 : 150
        case .middle: compact ? 220 : 400
        case .up: 620
        }
    }
}

/// Recording an activity (record/record-screen-layout, record/gps-recording), over the states `RecordPresenter` publishes: the live map
/// fills the screen, back, the sport and the GPS status float over its top and Recenter and the camera sit on its edge, and a sheet at
/// three heights (presentation detents) holds the time, figures and controls, the controls kept at its bottom: Ready with the sport and
/// Start (held while GPS searches, with Start without GPS), or Open Settings once location was refused; Pause and Finish; Resume and Finish; Finish asking Save ride, Keep going or
/// Discard (which asks again). Save ride opens the Save step, the shared activity form (`ActivityFormSections`), whose back returns to
/// the question. Recording is Kotlin's (`ActivityRecorder`); this draws the state and sends events. Start without location access asks Core
/// Location (`LocationAuthorization`) and sends the answer. What follows a rule is Kotlin's (`RecordTexts`), shared with the Compose screen.
struct RecordView: View {
    let state: RecordState
    /// For a preview or snapshot, which can't show a presented sheet: the sheet drawn in place at this height. Nil presents the real one.
    private let sheetInPlace: RecordSheetHeight?

    @State private var location = LocationAuthorization()
    @State private var confirmingDiscard = false
    @State private var height: PresentationDetent
    @State private var following = true
    @State private var takingPhoto = false
    @Environment(\.stats) private var stats
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.verticalSizeClass) private var verticalSizeClass
    @Environment(\.liveCamera) private var liveCamera
    @Environment(\.hostRecord) private var record
    @Environment(\.topPageKey) private var topPage

    init(state: RecordState, sheet: RecordSheetHeight? = nil) {
        self.state = state
        sheetInPlace = sheet
        _height = State(initialValue: (sheet ?? .middle).detent(compact: false))
    }

    var body: some View {
        Group {
            if state.phase == .Save {
                RecordSaveStep(state: state)
            } else {
                live
            }
        }
        .onChange(of: scenePhase) { _, phase in
            // Back from Settings, where the athlete may have allowed it.
            if phase == .active { send(RecordEvent.CheckAccess.shared) }
        }
        // VoiceOver hears the recording start, pause and resume, and the GPS signal's notice change, as the shared screen's live regions say them.
        .onChange(of: state.phase) { _, _ in announce(RecordTexts.shared.phaseAnnouncement(state: state)) }
        .onChange(of: RecordTexts.shared.signalNotice(state: state).map { AppStrings.string($0) }) { _, _ in
            announce(RecordTexts.shared.signalNotice(state: state))
        }
        .onChange(of: RecordTexts.shared.readyNotice(state: state).map { AppStrings.string($0) }) { _, _ in
            if state.phase == .Ready { announce(RecordTexts.shared.readyNotice(state: state)) }
        }
        // Turning the phone keeps the sheet at the same step, moved to that step's height for the new shape.
        .onChange(of: compact) { was, now in
            let step = RecordSheetHeight.allCases.first { $0.detent(compact: was) == height } ?? .middle
            height = step.detent(compact: now)
        }
    }

    private var shownHeight: RecordSheetHeight {
        RecordSheetHeight.allCases.first { $0.detent(compact: compact) == height } ?? .middle
    }

    private var compact: Bool { verticalSizeClass == .compact }

    /// Whether Record is the page on screen, so its sheet isn't left over a page a link opened above it.
    private var onTop: Bool { topPage.map { $0 == record?.key } ?? true }

    private func announce(_ text: (any AppText)?) {
        guard let text else { return }
        AccessibilityNotification.Announcement(AppStrings.string(text)).post()
    }

    private var live: some View {
        RecordLiveMap(state: state, following: $following)
            .ignoresSafeArea()
            .overlay(alignment: .top) { topRow }
            .overlay(alignment: .bottomTrailing) {
                mapActions.padding(.trailing, 16).padding(.bottom, mapActionsBottom)
            }
            .overlay(alignment: .bottom) {
                if let sheetInPlace {
                    RecordSheet(state: state, height: sheetInPlace, perform: perform)
                        .frame(height: inPlaceHeight(sheetInPlace))
                        .background(.background, in: UnevenRoundedRectangle(topLeadingRadius: 28, topTrailingRadius: 28))
                        .shadow(color: .black.opacity(0.12), radius: 6, y: -1)
                }
            }
            .toolbar(.hidden, for: .navigationBar)
            .sheet(isPresented: .constant(sheetInPlace == nil && onTop)) {
                RecordSheet(state: state, height: shownHeight, perform: perform)
                    .presentationDetents(Set(RecordSheetHeight.allCases.map { $0.detent(compact: compact) }), selection: $height)
                    .presentationBackgroundInteraction(.enabled(upThrough: RecordSheetHeight.middle.detent(compact: compact)))
                    .presentationCornerRadius(28)
                    .interactiveDismissDisabled()
                    // Asked from the sheet: asked from the page under it, the question closes the sheet and never shows.
                    .confirmationDialog(
                        Text(RecordTexts.shared.discardConfirm), isPresented: $confirmingDiscard, titleVisibility: .visible,
                        actions: { discardButton }
                    )
                    .sensorsSheet(state)
                    .sheet(isPresented: $takingPhoto) {
                        CameraPicker { data in
                            Task { await RecordCamera.handOff(data) { send(RecordEvent.PhotoTaken(photo: $0)) } }
                        }
                        .ignoresSafeArea()
                    }
            }
    }

    private var discardButton: some View {
        Button(role: .destructive) {
            send(RecordEvent.Discard.shared)
        } label: {
            Text(RecordTexts.shared.label(action: .Discard, sport: state.type.selected.sport))
        }
    }

    private var mapActionsBottom: CGFloat {
        inPlaceHeight(sheetInPlace ?? shownHeight) + 16
    }

    private func inPlaceHeight(_ height: RecordSheetHeight) -> CGFloat {
        height.points(compact: compact)
    }

    /// Back, the sport (once recording) and the status pill, floating over the map's top edge.
    private var topRow: some View {
        HStack(spacing: 8) {
            Button {
                send(RecordEvent.Back.shared)
            } label: {
                Image(.back).font(.body.weight(.semibold)).frame(width: 44, height: 44)
            }
            .buttonStyle(.plain)
            .floatingControl(in: Circle())
            .accessibilityLabel(Text(.actionBack))
            if state.phase != .Ready {
                Text(LabelText.shared.activityType(type: state.type.selected))
                    .font(.subheadline.weight(.semibold))
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                    .padding(.horizontal, 14)
                    .frame(minHeight: 36)
                    .floatingControl(in: Capsule())
            }
            Spacer()
            // One button for the whole pill: it opens Sensors (record/sensors).
            StatusPillButton(label: Text(RecordTexts.shared.statusPill(state: state)), action: { send(RecordEvent.OpenSensors.shared) }) {
                GpsStatus(GpsGlyph(state.signal))
                HeartStatus(
                    HeartGlyph(state.heart.status), rate: RecordTexts.shared.pillRate(heart: state.heart).map { AppStrings.string($0) }
                )
            }
            .lineLimit(1)
            .fixedSize()
        }
        .padding(.horizontal, 16)
        .padding(.top, 8)
        // They float over the map, so past this size they would cover it and each other.
        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
    }

    /// Recenter, while the athlete has moved the map, and the camera, round on the map's trailing edge above the sheet.
    @ViewBuilder private var mapActions: some View {
        VStack(spacing: 12) {
            if !following {
                MapRoundButton(icon: .location, label: Text(RecordTexts.shared.recenter)) { following = true }
            }
            if state.phase == .Recording || state.phase == .Paused {
                MapRoundButton(
                    icon: .camera, label: Text(state.photosFull ? RecordTexts.shared.photosFull : RecordTexts.shared.takePhoto)
                ) {
                    takingPhoto = true
                }
                .disabled(!state.canTakePhoto || (liveCamera && !UIImagePickerController.isSourceTypeAvailable(.camera)))
            }
        }
        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
    }

    private func perform(_ action: RecordAction) {
        switch action {
        case .Start:
            if state.hasPermission {
                send(RecordEvent.Start.shared)
            } else {
                Task {
                    let granted = await location.request()
                    send(RecordEvent.PermissionResult(granted: granted, canAskAgain: granted || !location.refused))
                }
            }
        case .StartWithoutGps: send(RecordEvent.StartWithoutGps.shared)
        case .OpenSettings:
            send(RecordEvent.SettingsOpened.shared)
            UIApplication.shared.openAppSettings()
        case .Pause: send(RecordEvent.Pause.shared)
        case .Resume: send(RecordEvent.Resume.shared)
        case .Finish: send(RecordEvent.Finish.shared)
        case .SaveRide: send(RecordEvent.SaveRide.shared)
        case .KeepGoing: send(RecordEvent.KeepGoing.shared)
        case .Discard: confirmingDiscard = true
        case .Save: send(RecordEvent.Save.shared)
        }
    }

    private func send(_ event: any RecordEvent) {
        state.eventSink(event)
    }
}

extension GpsGlyph {
    /// The glyph for Kotlin's signal.
    init(_ signal: GpsSignal) {
        switch signal {
        case .Searching: self = .searching
        case .Weak: self = .weak
        case .Good: self = .good
        case .Lost: self = .lost
        }
    }
}

/// A 48-point round button on the map, on the regular material so it reads over any map.
private struct MapRoundButton: View {
    let icon: AppIcon
    let label: Text
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(icon, filled: true).font(.body.weight(.semibold)).frame(width: 48, height: 48)
        }
        .buttonStyle(.plain)
        .floatingControl(in: Circle())
        .accessibilityLabel(label)
    }
}

/// What the sheet holds at each height, its controls kept at its bottom.
struct RecordSheet: View {
    let state: RecordState
    let height: RecordSheetHeight
    let perform: (RecordAction) -> Void
    /// Between the sheet's parts; a named group adds the rest of its own gap.
    static let gap: CGFloat = 16
    static let groupTop = PageRhythm.groupGap - gap
    @Environment(\.stats) private var stats
    /// The timer's size, 60 points (44 beside a segment) at the default text size, growing and shrinking with Dynamic Type.
    @ScaledMetric(relativeTo: .largeTitle) private var timerSize: CGFloat = 60
    @ScaledMetric(relativeTo: .largeTitle) private var smallTimerSize: CGFloat = 44
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let texts = RecordTexts.shared
        VStack(spacing: 0) {
            if height != .down {
                ScrollView {
                    VStack(alignment: .leading, spacing: Self.gap) {
                        notices
                        switch state.phase {
                        case .Ready: ready
                        case .Finishing: finishing
                        default:
                            let segments = state.segments
                            // Pulled up, the tiles carry these figures, and the Segments group the live segment and those done.
                            if height == .up {
                                timer()
                                RecordTiles(state: state)
                                RecordHeartZones(state: state)
                                RecordSegmentsGroup(segments: segments)
                                RecordLaps(state: state)
                            } else if let done = segments.justDone {
                                // For a few seconds the segment's time leads, over the smaller time.
                                RecordSegmentDone(row: done).insetTile()
                                timer(small: true)
                            } else if let card = segments.current {
                                // The live segment takes the figures' place, and the time makes room for it.
                                timer(label: texts.timeWithDistance(state: state, units: stats.units), small: true)
                                RecordLiveSegment(card: card).insetTile()
                            } else {
                                timer()
                                // At the accessibility sizes a second row would stand under the controls; pulled up, the tiles have them all.
                                let figures = texts.stats(state: state, units: stats.units)
                                RecordFigures(figures: typeSize.isAccessibilitySize ? Array(figures.prefix(2)) : figures)
                            }
                        }
                    }
                    .padding(.horizontal, 24)
                    .padding(.top, 20)
                }
            }
            controls
        }
    }

    /// Said in words: paused, the signal turning weak or lost (lost in an error banner with the slashed glyph), a recording offered
    /// back, a save that failed, a photo just taken.
    @ViewBuilder private var notices: some View {
        let texts = RecordTexts.shared
        if let paused = texts.pausedNotice(state: state) {
            Text(paused).font(.headline).foregroundStyle(.secondary).frame(maxWidth: .infinity)
        }
        if let notice = texts.signalNotice(state: state) {
            if state.signal == .Lost {
                HStack(spacing: 12) {
                    GpsStatus(.lost)
                    Text(notice).font(.subheadline)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
                .background(Color.error.opacity(0.12), in: RoundedRectangle(cornerRadius: 12))
                .accessibilityElement(children: .combine)
            } else {
                Text(notice).font(.subheadline).foregroundStyle(.secondary)
            }
        }
        if let lost = texts.heartNotice(state: state) {
            // In ink with the slashed heart, never the error colour: the recording goes on without the strap.
            HStack(spacing: 8) {
                HeartStatus(.lost)
                Text(lost).font(.subheadline)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityElement(children: .combine)
        }
        if state.recovered { Text(texts.recovered).font(.subheadline) }
        if state.saveFailed { ErrorMessage(texts.saveFailed) }
        if let taken = state.photoJustTaken {
            HStack {
                Text(texts.photoTaken).font(.subheadline)
                Spacer()
                AppTextButton(texts.undo) { state.eventSink(RecordEvent.UndoPhoto.shared) }
            }
            .task(id: taken) {
                try? await Task.sleep(for: .seconds(4))
                state.eventSink(RecordEvent.PhotoNoticeShown.shared)
            }
        }
    }

    /// The time over its label, 60 points, or 44 while a segment shares the sheet.
    private func timer(label: (any AppText)? = nil, small: Bool = false) -> some View {
        VStack(spacing: 2) {
            Text(RecordTexts.shared.elapsed(state: state))
                .font(.system(size: small ? smallTimerSize : timerSize, weight: .semibold, design: .rounded))
                .foregroundStyle(state.phase == .Paused ? .secondary : .primary)
                .monospacedDigit()
                .lineLimit(1)
                .minimumScaleFactor(0.5)
            Text(label ?? RecordTexts.shared.timeLabel).font(.subheadline).foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
    }

    /// What Start needs, said first (location access, in full ink since it's the athlete's to give, or a fix it waits for); then the
    /// recent sports as a few chips, More sports opening the full picker.
    @ViewBuilder private var ready: some View {
        if let notice = RecordTexts.shared.readyNotice(state: state) {
            Text(notice).font(.subheadline).foregroundStyle(state.hasPermission ? .secondary : .primary)
        }
        RecentSportChips(field: state.type, enabled: RecordTexts.shared.typeChangeable(state: state))
    }

    @ViewBuilder private var finishing: some View {
        let texts = RecordTexts.shared
        Text(texts.finishQuestion).font(.title3.weight(.semibold)).accessibilityAddTraits(.isHeader)
        FigureRow.card(texts.finishSummary(state: state, units: stats.units))
        if let photos = texts.photosTaken(state: state) { Text(photos).font(.subheadline) }
        if let trim = state.trim {
            AppListRow(Text(.trimOffer), summary: trim.summary(units: stats.units).map { Text($0) }, icon: .trim) {
                state.eventSink(RecordEvent.Trim.shared)
            }
        }
        if let notice = state.signInAgainNotice {
            SignInAgainNoticeRow(notice: notice, alignment: .leading) { state.eventSink(RecordEvent.SignInAgain.shared) }
        } else if let error = state.error {
            ErrorMessage(error)
        }
    }

    /// Pulled down, the time and distance with the main control; otherwise every control for the phase, the main one filled, with Lap
    /// first while recording with the sheet up; at accessibility sizes three don't fit a row, so the main one has its own over the others.
    private var controls: some View {
        let texts = RecordTexts.shared
        return HStack(spacing: 12) {
            if height == .down {
                Text(texts.brief(state: state, units: stats.units)).font(.title3.weight(.semibold)).monospacedDigit()
                    .frame(maxWidth: .infinity, alignment: .leading)
                if let main = texts.mainControl(state: state) { button(main) }
            } else if state.phase == .Finishing {
                // Save ride and Keep going side by side, Discard quiet under them.
                let controls = texts.controls(state: state)
                VStack(spacing: 8) {
                    HStack(spacing: 12) { ForEach(controls.filter { !$0.quiet }, id: \.action) { button($0) } }
                    ForEach(controls.filter(\.quiet), id: \.action) { button($0) }
                }
            } else if height == .up && state.phase == .Recording {
                let controls = texts.controls(state: state)
                if typeSize.isAccessibilitySize {
                    VStack(spacing: 12) {
                        ForEach(controls.filter(\.filled), id: \.action) { button($0) }
                        HStack(spacing: 12) {
                            lap
                            ForEach(controls.filter { !$0.filled }, id: \.action) { button($0) }
                        }
                    }
                } else {
                    lap
                    ForEach(controls, id: \.action) { button($0) }
                }
            } else {
                ForEach(texts.controls(state: state), id: \.action) { button($0) }
            }
        }
        // Each control keeps its label on one line, smaller where large text leaves it too little room.
        .lineLimit(1)
        .minimumScaleFactor(0.4)
        .padding(.horizontal, 24)
        .padding(.vertical, 16)
        .disabled(state.saving)
    }

    private var lap: some View {
        AppSecondaryButton(RecordTexts.shared.lapLabel, wide: true) { state.eventSink(RecordEvent.Lap.shared) }.tint(.primary)
    }

    @ViewBuilder private func button(_ control: RecordControl) -> some View {
        Group {
            if control.quiet {
                Button(role: .destructive) {
                    perform(control.action)
                } label: {
                    Text(control.label)
                }
                .buttonStyle(.borderless)
                .padding(.top, 4)
            } else if control.filled {
                AppButton(control.label, wide: true) { perform(control.action) }
            } else {
                // Violet is for the main control only (DESIGN.md "Live capture"): the others in ink.
                AppSecondaryButton(control.label, wide: true) { perform(control.action) }.tint(.primary)
            }
        }
        .disabled(!state.enabled(action: control.action))
    }
}

/// The sheet's figures in a row, or two to a row at accessibility sizes so a value keeps its unit.
private struct RecordFigures: View {
    let figures: [LabeledText]
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        if typeSize.isAccessibilitySize {
            LazyVGrid(columns: [GridItem(.flexible(), alignment: .leading), GridItem(.flexible(), alignment: .leading)], spacing: 12) {
                ForEach(Array(figures.enumerated()), id: \.offset) { _, figure in
                    StatBlock(value: Text(figure.value), label: Text(figure.label), alignment: .leading, font: .headline)
                }
            }
        } else {
            FigureRow.card(figures)
        }
    }
}

/// Record's Ready step: the athlete's few recent outdoor sports as chips, the chosen one filled, then More sports opening the full
/// picker (`ActivityTypeField.recentChoices`).
private struct RecentSportChips: View {
    let field: ActivityTypeField
    let enabled: Bool
    @State private var choosing = false

    var body: some View {
        FlowRow {
            ForEach(field.recentChoices(outdoorOnly: true, count: 4), id: \.key) { type in
                let chosen = type.key == field.selected.key
                AppChip(selected: chosen) {
                    field.eventSink(ActivityTypeEvent.Select(type: type))
                } label: {
                    Label {
                        Text(LabelText.shared.activityType(type: type))
                    } icon: {
                        SportIcon(type, size: 16)
                    }
                }
                .tint(chosen ? .accentColor : .primary)
            }
            AppChip(filled: false) {
                choosing = true
            } label: {
                Label {
                    Text(RecordTexts.shared.moreSports)
                } icon: {
                    Image(.chevronDown)
                }
                .labelStyle(TrailingIconLabelStyle())
            }
            .tint(.primary)
        }
        .disabled(!enabled)
        .sheet(isPresented: $choosing) {
            ActivityTypeSheet(field: field, outdoorOnly: true)
        }
    }
}

/// A label with its icon after the title, as a chip that opens something shows its chevron.
private struct TrailingIconLabelStyle: LabelStyle {
    func makeBody(configuration: Configuration) -> some View {
        HStack(spacing: 4) {
            configuration.title
            configuration.icon.font(.caption.weight(.semibold))
        }
    }
}

/// Time in heart rate zones while a sensor is paired (record/sensors): its heading, then the zone the rate is in now and its time, the dot in the zone's colour, over the strip of time so far; without zones, why it's empty and a link to set them.
private struct RecordHeartZones: View {
    let state: RecordState

    var body: some View {
        let heart = state.heart
        let texts = RecordTexts.shared
        if heart.showsZones {
            OpenBlock(texts.zonesHeading, top: RecordSheet.groupTop) {
                VStack(alignment: .leading, spacing: 12) {
                    if let zones = heart.zones {
                        HStack(spacing: 8) {
                            if let current = zones.currentRow {
                                Circle().fill(ZoneColors.color(current.tone)).frame(width: 12, height: 12)
                                    .accessibilityHidden(true)
                            }
                            // The one thing the group answers at a glance mid-effort, so it's set larger than the body.
                            Text(texts.zoneLine(zones: zones)).font(.headline)
                        }
                        ZoneStripBar(rows: zones.rows.elements(as: ZoneRow.self))
                    } else {
                        Text(texts.zonesMissing).font(.subheadline)
                        AppTextButton(texts.setZones) { state.eventSink(RecordEvent.OpenTrainingZones.shared) }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
    }
}

/// Six figure tiles, each choosing its figure from a menu, kept per sport on the device: two to a row, or one at the largest text sizes, so
/// a figure is never split over two lines.
private struct RecordTiles: View {
    let state: RecordState
    @Environment(\.stats) private var stats
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let texts = RecordTexts.shared
        let kinds = state.tiles.elements(as: FigureTile.self).map(\.kind)
        let columns = typeSize >= .accessibility3 ? 1 : 2
        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: columns), spacing: 8) {
            ForEach(kinds.indices, id: \.self) { index in
                let figure = texts.tile(kind: kinds[index], state: state, units: stats.units)
                Menu {
                    ForEach(texts.tileChoices, id: \.kind) { choice in
                        Button {
                            state.eventSink(RecordEvent.ChooseTile(index: Int32(index), kind: choice.kind))
                        } label: {
                            Text(texts.tileLabel(kind: choice.kind, sport: state.type.selected.sport))
                        }
                    }
                } label: {
                    StatBlock(value: Text(figure.value), label: Text(figure.label), alignment: .leading, font: .headline)
                        .lineLimit(1)
                        .minimumScaleFactor(0.6)
                        .insetTile()
                }
                .buttonStyle(.plain)
            }
        }
    }
}

/// The laps, newest first, the current one marked.
private struct RecordLaps: View {
    let state: RecordState
    @Environment(\.stats) private var stats

    var body: some View {
        let laps = state.laps.elements(as: LapRow.self)
        if !laps.isEmpty {
            OpenBlock(RecordTexts.shared.lapsTitle, top: RecordSheet.groupTop) {
                ForEach(laps, id: \.number) { lap in
                    let text = RecordTexts.shared.lap(row: lap, units: stats.units)
                    if lap.number != laps.first?.number { Hairline() }
                    HStack {
                        Text(text.label).fontWeight(lap.current ? .semibold : .regular)
                        Spacer()
                        Text(text.value).monospacedDigit()
                    }
                    .padding(.vertical, 11)
                }
            }
        }
    }
}

/// The segment the athlete is on (record/live-segments): its name and how far along, a progress bar, the time on it and the gap to
/// their best, or the distance to go without one.
private struct RecordLiveSegment: View {
    let card: LiveSegmentCard
    @Environment(\.stats) private var stats
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let texts = RecordTexts.shared
        // The distance goes under the name where large text leaves no room beside it.
        let heading =
            typeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 2)) : AnyLayout(HStackLayout(alignment: .firstTextBaseline, spacing: 12))
        VStack(alignment: .leading, spacing: 12) {
            heading {
                Text(card.name).font(.headline).lineLimit(typeSize.isAccessibilitySize ? nil : 2).frame(
                    maxWidth: .infinity, alignment: .leading)
                Text(texts.segmentProgress(card: card, units: stats.units)).font(.subheadline).foregroundStyle(.secondary)
                    .monospacedDigit()
            }
            ProgressView(value: Double(card.fraction))
            RecordFigures(figures: texts.segmentFigures(card: card, units: stats.units))
        }
    }
}

/// A segment just finished: what it is, then its time leading with the name beside it, and how it compared with the athlete's best.
private struct RecordSegmentDone: View {
    let row: DoneSegmentRow
    @ScaledMetric(relativeTo: .largeTitle) private var timeSize: CGFloat = 36
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let texts = RecordTexts.shared
        let line =
            typeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 4)) : AnyLayout(HStackLayout(alignment: .firstTextBaseline, spacing: 12))
        VStack(alignment: .leading, spacing: 4) {
            Text(texts.segmentDone).font(.subheadline.weight(.semibold)).foregroundStyle(.secondary)
            line {
                Text(texts.segmentTime(row: row)).font(.system(size: timeSize, weight: .semibold, design: .rounded)).monospacedDigit()
                Text(row.name).font(.headline).lineLimit(typeSize.isAccessibilitySize ? nil : 2).frame(
                    maxWidth: .infinity, alignment: .leading)
            }
            if let versus = texts.versusBest(row: row) { Text(versus).font(.subheadline).foregroundStyle(.secondary) }
        }
        .accessibilityElement(children: .combine)
    }
}

/// Pulled up: the Segments heading over the live segment, then this ride's done segments, newest first; nothing without either.
private struct RecordSegmentsGroup: View {
    let segments: LiveSegmentsField

    var body: some View {
        let texts = RecordTexts.shared
        let done = segments.done.elements(as: DoneSegmentRow.self)
        if segments.current != nil || !done.isEmpty {
            OpenBlock(texts.segmentsTitle, top: RecordSheet.groupTop) {
                if let card = segments.current { RecordLiveSegment(card: card).padding(.bottom, 12) }
                ForEach(Array(done.enumerated()), id: \.element.key) { index, row in
                    if index > 0 || segments.current != nil { Hairline() }
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(row.name).lineLimit(2)
                            Text(texts.doneLine(row: row)).font(.subheadline).foregroundStyle(.secondary)
                        }
                        Spacer(minLength: 12)
                        Text(texts.segmentTime(row: row)).fontWeight(.semibold).monospacedDigit()
                    }
                    .padding(.vertical, 11)
                    .accessibilityElement(children: .combine)
                }
            }
        }
    }
}

/// The live map: MapKit following the athlete with the route from its start, the segment they're on in the highlight colour, and pins
/// where photos were taken, or the route sketched in
/// previews and snapshots (`\.liveMaps`). A drag stops the following until Recenter.
private struct RecordLiveMap: View {
    let state: RecordState
    @Binding var following: Bool
    @Environment(\.liveMaps) private var liveMaps
    @State private var camera: MapCameraPosition = .userLocation(fallback: .automatic)

    var body: some View {
        if liveMaps {
            let lines = state.route?.pieces.elements(as: MapLine.self).map(\.coordinates) ?? []
            let pins = state.photoMarks.elements(as: PhotoMark.self)
            Map(position: $camera) {
                UserAnnotation()
                ForEach(Array(lines.enumerated()), id: \.offset) { _, line in
                    MapPolyline(coordinates: line).stroke(Color(.accent), style: RouteMarkerStyle.line)
                }
                // The segment the athlete is on (record/live-segments), wider in the highlight colour.
                if let highlight = state.route?.highlight {
                    MapPolyline(coordinates: highlight.coordinates).stroke(
                        RouteMarkerStyle.highlightColor, style: RouteMarkerStyle.highlight)
                }
                if let start = state.route?.start {
                    Annotation("", coordinate: start.coordinate, anchor: .center) {
                        RouteMarkerDot(fill: RouteMarkerStyle.startColor, ring: .white)
                    }
                    .annotationTitles(.hidden)
                }
                ForEach(pins, id: \.id) { pin in
                    Annotation("", coordinate: pin.at.coordinate, anchor: .center) {
                        RouteMarkerDot(fill: Color(.accent), ring: .white)
                    }
                    .annotationTitles(.hidden)
                }
            }
            .mapStyle(.standard(pointsOfInterest: .excludingAll))
            .mapControlVisibility(.hidden)
            .onMapCameraChange(frequency: .onEnd) {
                // The camera leaves the athlete only when they move it.
                if !camera.followsUserLocation { following = false }
            }
            .onChange(of: following) { _, now in
                if now { withMotion { camera = .userLocation(fallback: .automatic) } }
            }
        } else {
            RouteSketch { size in state.route?.sketch(width: size.width, height: size.height, pad: RouteMarkerStyle.sketchPad) }
        }
    }
}

/// The Save step: the shared activity form for the recording, a bottom `SaveBar` saying what it saves beside Save (its progress inside the
/// button), its back returning to the Finish question.
private struct RecordSaveStep: View {
    let state: RecordState
    @Environment(\.stats) private var stats

    var body: some View {
        let texts = RecordTexts.shared
        Form {
            FormFailureSection(state.error, notice: state.signInAgainNotice) { state.eventSink(RecordEvent.SignInAgain.shared) }
            ActivityFormSections(
                title: state.title, titleHint: nil, details: state.details,
                sport: ActivityFormSport(summary: LabelText.shared.activityType(type: state.type.selected), type: state.type.selected),
                figures: texts.finishSummary(state: state, units: stats.units), gear: state.gear, visibility: state.visibility,
                enabled: !state.saving
            ) {
                if let route = state.route { RouteMapView(map: route, height: 200).listRowInsets(EdgeInsets()) }
            } more: {
                EmptyView()
            }
            // A strap no gear is linked to yet, offered as gear as an import's devices are (gear/gear-sensors).
            NewDevicesSections(fields: state.newDevices, enabled: !state.saving)
        }
        .saveBar(publishes: state, descriptions: state.details.descriptions, mentions: state.details.mentions) {
            state.eventSink(RecordEvent.Save.shared)
        }
        .pageTitle(Text(texts.saveStepTitle), back: { state.eventSink(RecordEvent.Back.shared) })
    }
}

/// The camera, for a photo taken while recording.
private struct CameraPicker: UIViewControllerRepresentable {
    let taken: (Data) -> Void
    @Environment(\.dismiss) private var dismiss

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ controller: UIImagePickerController, context: Context) {}

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    final class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        private let parent: CameraPicker

        init(_ parent: CameraPicker) { self.parent = parent }

        func imagePickerController(
            _ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]
        ) {
            if let image = info[.originalImage] as? UIImage, let data = image.jpegData(compressionQuality: 0.95) { parent.taken(data) }
            parent.dismiss()
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) { parent.dismiss() }
    }
}

/// A photo the camera took, handed to the photo compression (`PhotoPick`) as a picked one is, so it's kept as WebP with no metadata
/// before the recording keeps it.
enum RecordCamera {
    static func handOff(_ data: Data, pick: PhotoPick = .app, send: (PickedPhoto) -> Void) async {
        await pick.pick({ data }, send: send)
    }
}

#if DEBUG
    #Preview("Record") {
        SamplePages(Samples.record) { state in NavigationStack { RecordView(state: state, sheet: .middle) } }
    }

    #Preview("Record, beyond these") {
        SamplePages(Samples.recordVariants) { state in NavigationStack { RecordView(state: state, sheet: .middle) } }
    }

    #Preview("Record, sheet down") {
        if let state = Samples.record["recording"] { NavigationStack { RecordView(state: state, sheet: .down) } }
    }

    #Preview("Record, sheet up") {
        if let state = Samples.record["laps"] { NavigationStack { RecordView(state: state, sheet: .up) } }
    }
#endif

extension HeartGlyph {
    /// The pill's heart for the sensor's state.
    init(_ status: HeartSensorStatus) {
        switch status {
        case .NotPaired: self = .notPaired
        case .Connecting: self = .connecting
        case .Connected: self = .connected
        case .Lost: self = .lost
        }
    }
}

extension View {
    /// The Sensors sheet the pill opens (record/sensors), over Record's own sheet, at half height and pulled up whole.
    fileprivate func sensorsSheet(_ state: RecordState) -> some View {
        subScreenSheet(
            state.sensorsSheet,
            closed: { state.eventSink(RecordEvent.CloseSensors.shared) },
            outerEvent: { event in
                if event is SensorsOuterEvent.Closed { state.eventSink(RecordEvent.CloseSensors.shared) }
            },
            content: { (sensors: SensorsState) in
                SensorsView(state: sensors).presentationDetents([.medium, .large])
            },
            question: SubScreenQuestion(
                title: Text(verbatim: ""), asked: false, dismissed: {}, actions: { EmptyView() }, message: { EmptyView() }))
    }
}

extension EnvironmentValues {
    /// Whether Record's camera button asks the device for a camera: everywhere but snapshots, which draw it as on a device that has
    /// one. A simulator has a camera only on a Mac with one, so the button came out greyed on a CI runner (dev/ios-snapshot-tests).
    @Entry var liveCamera = true
}
