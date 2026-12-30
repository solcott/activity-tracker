import SwiftUI

/// The sport strip of an `ActivityFormSections`: the line it shows (the sport chosen) and what it opens, the page's own picker. A recording
/// passes `locked`, since its sport is fixed once it starts, and the line then opens nothing.
struct ActivityFormSport<Picker: View> {
    let summary: any AppText
    /// The sport chosen, whose icon marks the strip.
    var type: KotlinActivityType?
    var locked = false
    @ViewBuilder let picker: () -> Picker
}

extension ActivityFormSport where Picker == EmptyView {
    init(summary: any AppText, type: KotlinActivityType? = nil) {
        self.init(summary: summary, type: type, locked: true) { EmptyView() }
    }
}

/// One activity form for every way an activity comes in (DESIGN.md "Activity form"; the shared `ActivityForm`), as sections of a grouped
/// `Form`: Save after a recording, Manual activity, a single-file import and Edit. In order:
/// 1. the activity's map over its figures (figures only when it has no route), the map edge to edge by its own zero row insets;
/// 2. the sport with the strips it brings: a climb's crag and routes, an indoor session's venue, a typed swim's pool, a dive's site and
///    typed figures and a workout's sets;
/// 3. Photos, with Add up to the activity's limit;
/// 4. the title and description, the gear and who sees it.
///
/// Each strip is a `StripLabel` summing its value up in a line, opening in place (gear opens its sheet), one at a time across both sections.
///
/// A form whose activity takes no photos or description (Join activity's copy) passes no `details`: it has no Photos section, and its
/// title strip holds the title alone; one that passes no `sport` has no section for it.
///
/// What each strip says is Kotlin's (`ActivityFormTexts`). Anything only one entry needs goes above it, and what only it adds to the
/// strips (Manual's distance and time) in `more`, a section after them.
struct ActivityFormSections<Map: View, SportPicker: View, More: View>: View {
    let title: KotlinTextFieldState
    /// What a blank title saves as, shown while it is blank: the activity's type.
    let titleHint: (any AppText)?
    let details: ActivityDetailsFields?
    let sport: ActivityFormSport<SportPicker>?
    var figures: [LabeledText] = []
    /// What the sport brings, for a form that takes it (Add activity).
    var crag: CragField?
    var ticks: TicksField?
    var venue: VenueField?
    var sets: SetsField?
    var dive: DiveField?
    var pool: PoolField?
    var gear: GearField?
    var visibility: VisibilityFields?
    var enabled = true
    @ViewBuilder let map: () -> Map
    @ViewBuilder let more: () -> More

    @State private var open: Strip?

    private enum Strip { case sport, crag, routes, venue, pool, diveSite, dive, sets, title, visibility }

    init(
        title: KotlinTextFieldState, titleHint: (any AppText)?, details: ActivityDetailsFields?, sport: ActivityFormSport<SportPicker>?,
        figures: [LabeledText] = [], crag: CragField? = nil, ticks: TicksField? = nil, venue: VenueField? = nil, sets: SetsField? = nil,
        dive: DiveField? = nil, pool: PoolField? = nil, gear: GearField? = nil, visibility: VisibilityFields? = nil,
        enabled: Bool = true,
        @ViewBuilder map: @escaping () -> Map, @ViewBuilder more: @escaping () -> More
    ) {
        self.title = title
        self.titleHint = titleHint
        self.details = details
        self.sport = sport
        self.figures = figures
        self.crag = crag
        self.ticks = ticks
        self.venue = venue
        self.sets = sets
        self.dive = dive
        self.pool = pool
        self.gear = gear
        self.visibility = visibility
        self.enabled = enabled
        self.map = map
        self.more = more
    }

    var body: some View {
        if Map.self != EmptyView.self || !figures.isEmpty {
            Section {
                // A map runs edge to edge by its own `listRowInsets`; figures typed in this card keep the form's insets.
                map()
                if !figures.isEmpty {
                    FigureRow(figures, spacing: 16).padding(.vertical, 4)
                }
            }
        }
        if let sport {
            Section {
                ActivityFormSportStrip(sport: sport, isOpen: .strip(.sport, of: $open), enabled: enabled)
                if let crag { ActivityFormCragStrip(field: crag, isOpen: .strip(.crag, of: $open), enabled: enabled) }
                if let ticks { ActivityFormTicksStrip(field: ticks, isOpen: .strip(.routes, of: $open), enabled: enabled) }
                if let venue { ActivityFormVenueStrip(field: venue, isOpen: .strip(.venue, of: $open), enabled: enabled) }
                if let pool { ActivityFormPoolStrip(field: pool, isOpen: .strip(.pool, of: $open), enabled: enabled) }
                if let site = details?.diveSite {
                    ActivityFormDiveSiteStrip(site: site, isOpen: .strip(.diveSite, of: $open), enabled: enabled)
                }
                if let dive { ActivityFormDiveStrip(field: dive, isOpen: .strip(.dive, of: $open), enabled: enabled) }
                if let sets { ActivityFormSetsStrip(field: sets, isOpen: .strip(.sets, of: $open), enabled: enabled) }
            }
            .stripMotion(open)
        }
        if let details {
            ActivityPhotosSection(fields: details, enabled: enabled)
        }
        Section {
            ActivityFormTitleStrip(
                title: title, titleHint: titleHint, details: details, isOpen: .strip(.title, of: $open), enabled: enabled)
            if let gear { ActivityFormGearStrip(gear: gear, enabled: enabled) }
            if let visibility { ActivityFormVisibilityStrip(fields: visibility, isOpen: .strip(.visibility, of: $open), enabled: enabled) }
        }
        .stripMotion(open)
        if More.self != EmptyView.self {
            Section { more() }.disabled(!enabled)
        }
    }
}

extension ActivityFormSections where Map == EmptyView, More == EmptyView {
    init(
        title: KotlinTextFieldState, titleHint: (any AppText)?, details: ActivityDetailsFields?, sport: ActivityFormSport<SportPicker>?,
        figures: [LabeledText] = [], crag: CragField? = nil, ticks: TicksField? = nil, venue: VenueField? = nil, sets: SetsField? = nil,
        dive: DiveField? = nil, pool: PoolField? = nil, gear: GearField? = nil, visibility: VisibilityFields? = nil,
        enabled: Bool = true
    ) {
        self.init(
            title: title, titleHint: titleHint, details: details, sport: sport, figures: figures, crag: crag, ticks: ticks, venue: venue,
            sets: sets, dive: dive, pool: pool, gear: gear, visibility: visibility,
            enabled: enabled, map: { EmptyView() }, more: { EmptyView() })
    }
}

/// The form's Sport strip (the shared `ActivityFormSportStrip`): the sport chosen on its line, opening to the page's picker unless the
/// sport is locked.
struct ActivityFormSportStrip<Picker: View>: View {
    let sport: ActivityFormSport<Picker>
    @Binding var isOpen: Bool
    var enabled = true

    var body: some View {
        let label = StripLabel(Text(ActivityFormTexts.shared.sportTitle), summary: Text(sport.summary)) {
            if let type = sport.type { SportIcon(type).foregroundStyle(.secondary).accessibilityHidden(true) }
        }
        if sport.locked {
            label.accessibilityElement(children: .combine)
        } else {
            DisclosureGroup(isExpanded: $isOpen) {
                sport.picker().disabled(!enabled)
            } label: {
                label
            }
        }
    }
}

/// The form's Title strip (the shared `ActivityFormTitleStrip`): the title and, with `details`, the description and the
/// card's preview (a dive's site is a strip of its own, `ActivityFormDiveSiteStrip`). Its line is the title and the description's first
/// line, or the title alone in a form with no description. Its fields follow their Kotlin states.
struct ActivityFormTitleStrip: View {
    let title: KotlinTextFieldState
    /// What a blank title saves as, shown while it is blank: the activity's type.
    let titleHint: (any AppText)?
    let details: ActivityDetailsFields?
    @Binding var isOpen: Bool
    var enabled = true

    @State private var titleModel: TextFieldModel
    @State private var aboutModel: TextFieldModel?

    init(
        title: KotlinTextFieldState, titleHint: (any AppText)?, details: ActivityDetailsFields?, isOpen: Binding<Bool>,
        enabled: Bool = true
    ) {
        self.title = title
        self.titleHint = titleHint
        self.details = details
        _isOpen = isOpen
        self.enabled = enabled
        _titleModel = State(initialValue: TextFieldModel(title))
        _aboutModel = State(initialValue: details.map { TextFieldModel($0.about) })
    }

    var body: some View {
        DisclosureGroup(isExpanded: $isOpen) {
            ActivityTitleField(label: .detailsTitleLabel, model: titleModel, state: title, hint: titleHint.map { Text($0) })
            if let details, let aboutModel {
                MentionField(
                    label: Text(.detailsDescriptionLabel), model: aboutModel, state: details.about, mentions: details.mentions,
                    hint: Text(.detailsDescriptionPlaceholder),
                    supportingText: ActivityTextLimits.shared.descriptionCounter(text: aboutModel.text).map { AppStrings.string($0) },
                    isError: !ActivityTextLimits.shared.descriptionFits(text: aboutModel.text))
                if let preview = details.cardPreview {
                    CardPreviewRow(field: preview, send: { details.eventSink($0) })
                }
            }
        } label: {
            StripLabel(
                Text(aboutModel == nil ? ActivityFormTexts.shared.titleOnlyTitle : ActivityFormTexts.shared.titleTitle),
                summary: Text(summary))
        }
        .disabled(!enabled)
    }

    private var summary: any AppText {
        if let aboutModel {
            ActivityFormTexts.shared.titleSummary(title: titleModel.text, placeholder: titleHint, description: aboutModel.text)
        } else {
            ActivityFormTexts.shared.titleSummary(title: titleModel.text, placeholder: titleHint)
        }
    }
}

/// The form's Gear strip (the shared `ActivityFormGearStrip`): the items chosen on its line, opening the athlete's items in a sheet
/// rather than in place, since a long list of checkboxes would push the rest of the form away.
struct ActivityFormGearStrip: View {
    let gear: GearField
    var enabled = true
    @State private var choosing = false

    var body: some View {
        AppListRow(opens: { choosing = true }) {
            StripLabel(Text(ActivityFormTexts.shared.gearTitle), summary: Text(GearFieldTexts.shared.summary(field: gear)))
        }
        .disabled(!enabled)
        .sheet(isPresented: $choosing) {
            GearFieldSheet(field: gear)
        }
    }
}

/// A climb's crag as a strip of the form (sites/crags; the shared `ActivityFormCragStrip`): the choice on its line ("Left Flank · from
/// your track"), opening to the crags near the track, nearest first, or the athlete's own under "Your crags", then None, as an inline
/// picker, then a search over every crag by name with its answers under it. What each says is Kotlin's `CragStripTexts`.
struct ActivityFormCragStrip: View {
    let field: CragField
    @Binding var isOpen: Bool
    var enabled = true
    @State private var query: TextFieldModel
    @Environment(\.stats) private var stats

    init(field: CragField, isOpen: Binding<Bool>, enabled: Bool = true) {
        self.field = field
        _isOpen = isOpen
        self.enabled = enabled
        _query = State(initialValue: TextFieldModel(field.query))
    }

    var body: some View {
        let texts = CragStripTexts.shared
        let selected = texts.selected(field: field)
        DisclosureGroup(isExpanded: $isOpen) {
            ChoiceList(
                Text(texts.title),
                groups: [
                    ChoiceGroup(
                        title: texts.listedTitle(field: field).map { Text($0) }, options: texts.listed(field: field, units: stats.units))
                ],
                selected: selected, enabled: enabled, onSelect: pick)
            StripSearchRows(
                label: texts.search, hint: texts.searchHint, model: query, state: field.query,
                noResults: field.noResults ? texts.noResults : nil,
                results: texts.results(field: field, units: stats.units), selected: selected, enabled: enabled, pick: pick)
        } label: {
            StripLabel(Text(texts.title), summary: Text(texts.summary(field: field)))
        }
    }

    private func pick(_ key: String) {
        field.eventSink(CragStripTexts.shared.pick(key: key))
    }
}

/// A place strip's search (the Crag and Venue strips): the field over every place by name, "No matches" when the search found nothing,
/// then its answers as choices.
private struct StripSearchRows: View {
    let label: any AppText
    let hint: any AppText
    let model: TextFieldModel
    let state: KotlinTextFieldState
    let noResults: (any AppText)?
    let results: [ChoiceOption]
    let selected: String
    let enabled: Bool
    let pick: (String) -> Void

    var body: some View {
        // Stacked, so the box spans the strip's width (a row's text field was left a narrow trailing slot).
        AppTextField(label: label, model: model, state: state, layout: .stacked, hint: Text(hint))
            .disabled(!enabled)
        if let noResults {
            Text(noResults).font(.footnote).foregroundStyle(.secondary)
        }
        if !results.isEmpty {
            ChoiceList(Text(label), options: results, selected: selected, enabled: enabled, onSelect: pick)
        }
    }
}

/// An indoor session's venue as a strip of the form (sites/venues; the shared `ActivityFormVenueStrip`): the choice on its line
/// ("Northwest Aquatics · your pick"), opening inline to where the track starts and the athlete's own venues, the Nearby row (our words
/// first, then the system's prompt, which offers Allow Once, only on Use my location; one quiet line after a refusal, never a second ask),
/// the venues near the fix, None, and a search over every venue by name. Closing it sends `Closed`, which drops the fix. What each says is
/// Kotlin's `VenueStripTexts`.
struct ActivityFormVenueStrip: View {
    let field: VenueField
    @Binding var isOpen: Bool
    var enabled = true
    @State private var query: TextFieldModel
    @State private var location = LocationAuthorization()
    @Environment(\.stats) private var stats

    init(field: VenueField, isOpen: Binding<Bool>, enabled: Bool = true) {
        self.field = field
        _isOpen = isOpen
        self.enabled = enabled
        _query = State(initialValue: TextFieldModel(field.query))
    }

    var body: some View {
        let texts = VenueStripTexts.shared
        let selected = texts.selected(field: field)
        DisclosureGroup(isExpanded: $isOpen) {
            let yours = texts.yours(field: field, units: stats.units)
            if !yours.isEmpty {
                ChoiceList(
                    Text(texts.yoursTitle), groups: [ChoiceGroup(title: Text(texts.yoursTitle), options: yours)], selected: selected,
                    enabled: enabled, onSelect: pick)
            }
            if field.offersNearby && field.nearby != .Found { VenueNearbyRow(field: field, enabled: enabled) }
            let near = texts.near(field: field, units: stats.units)
            if field.nearby == .Found && !near.isEmpty {
                ChoiceList(
                    Text(texts.nearTitle), groups: [ChoiceGroup(title: Text(texts.nearTitle), options: near)], selected: selected,
                    enabled: enabled, onSelect: pick)
            }
            ChoiceList(Text(texts.title), options: [texts.noneChoice], selected: selected, enabled: enabled, onSelect: pick)
            StripSearchRows(
                label: texts.search, hint: texts.searchHint, model: query, state: field.query,
                noResults: field.noResults ? texts.noResults : nil,
                results: texts.results(field: field, units: stats.units), selected: selected, enabled: enabled, pick: pick)
        } label: {
            StripLabel(Text(texts.title), summary: Text(texts.summary(field: field))) {
                // Map's audience, as every detail row marks it; nothing while it is unknown.
                if let audience = texts.audience(field: field), let icon = texts.audienceIcon(field: field) {
                    AudienceMark(audience: audience, description: texts.audienceDescription(field: field), icon: icon)
                }
            }
        }
        // Core Location asks while in use, which offers Allow Once; the answer goes back to the strip's holder.
        .task(id: field.askPermission) {
            guard field.askPermission else { return }
            let granted = await location.request()
            field.eventSink(VenueEvent.PermissionResult(granted: granted))
        }
        .onChange(of: isOpen) { _, open in
            if !open { field.eventSink(VenueEvent.Closed.shared) }
        }
    }

    private func pick(_ key: String) {
        field.eventSink(VenueStripTexts.shared.pick(key: key))
    }
}

/// The Venue strip's Nearby row (sites/venues): "Find pools near you" over what the ask does, with Use my location under them; while
/// finding, its words and a spinner; after a refusal or with nothing mapped near, why there's no list.
private struct VenueNearbyRow: View {
    let field: VenueField
    let enabled: Bool

    var body: some View {
        let texts = VenueStripTexts.shared
        let finding = field.nearby == .Finding
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(texts.nearbyTitle(field: field))
                    if let line = texts.nearbyLine(field: field) {
                        Text(line).font(.footnote).foregroundStyle(.secondary)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                if finding {
                    AppProgress()
                }
            }
            // Under its explanation, so the explanation keeps the row's width.
            if !finding, field.offersAsk {
                AppSecondaryButton(texts.useLocation) { field.eventSink(VenueEvent.UseLocation.shared) }
                    .fixedSize()
                    .disabled(!enabled)
            }
        }
    }
}

/// The form's Who sees it strip (the shared `ActivityFormVisibilityStrip`): the activity's audience, then each detail category's, and
/// the cap's note.
struct ActivityFormVisibilityStrip: View {
    let fields: VisibilityFields
    @Binding var isOpen: Bool
    var enabled = true

    var body: some View {
        let rows = VisibilityRows(fields: fields)
        DisclosureGroup(isExpanded: $isOpen) {
            let label = String(localized: .activityVisibilityHeading)
            rows.activityPicker(Text(verbatim: label), name: label).disabled(!(enabled && fields.canChoose))
            rows.categoryPickers.disabled(!enabled)
            KeptPublicNote(fields: fields)
            Text(VisibilityTexts.shared.activityNote(fields: fields)).font(.footnote).foregroundStyle(.secondary)
            // Offered only to an athlete in a club (clubs/club-feed); it changes no one's view of the activity, so it's never locked.
            ClubsShownToggle(fields: fields, enabled: enabled)
        } label: {
            StripLabel(
                Text(ActivityFormTexts.shared.visibilityTitle), summary: Text(ActivityFormTexts.shared.visibilitySummary(fields: fields)))
        }
    }
}

/// Whether the activity shows in the athlete's clubs' feeds and stats (clubs/club-feed), a switch with what it means, while `fields` offer
/// it (`VisibilityFields.clubsShown`): to an athlete in a club, or while the activity is kept off.
struct ClubsShownToggle: View {
    let fields: VisibilityFields
    var enabled = true

    var body: some View {
        if let shown = fields.clubsShown {
            SettingSwitchRow(
                title: Text(ActivityFormTexts.shared.clubsShownTitle), isOn: shown, enabled: enabled,
                note: Text(ActivityFormTexts.shared.clubsShownHelp)
            ) { fields.eventSink(VisibilityEvent.ClubsShownChanged(shown: $0)) }
        }
    }
}

/// Photos as a strip, for a form that groups its strips (Edit activity; the shared `ActivityFormPhotosStrip`): the count on its line
/// ("3 of 10") with the first few photos trailing while it is closed, opening to the tiles with Add.
struct ActivityFormPhotosStrip: View {
    let fields: ActivityDetailsFields
    @Binding var isOpen: Bool
    var enabled = true
    @State private var preparing = false

    private static let thumbnails = 3

    var body: some View {
        let media = fields.media.elements(as: (any EditMedia).self)
        DisclosureGroup(isExpanded: $isOpen) {
            ActivityPhotoTiles(fields: fields, enabled: enabled, preparing: $preparing)
            if preparing {
                Text(.detailsPreparingPhotos).font(.footnote).foregroundStyle(.secondary)
            }
        } label: {
            StripLabel(Text(ActivityFormTexts.shared.photosTitle), summary: Text(ActivityFormTexts.shared.photosSummary(fields: fields))) {
                if !isOpen && !media.isEmpty {
                    HStack(spacing: 4) {
                        ForEach(Array(media.prefix(Self.thumbnails).enumerated()), id: \.offset) { _, item in
                            PhotoPicture(media: item, size: 28).clipShape(RoundedRectangle(cornerRadius: 4, style: .continuous))
                        }
                    }
                    .accessibilityHidden(true)
                }
            }
        }
    }
}

/// A dive's site as a strip of its own (the shared `ActivityFormDiveSiteStrip`): the name on its line, opening to the field.
struct ActivityFormDiveSiteStrip: View {
    let site: KotlinTextFieldState
    @Binding var isOpen: Bool
    var enabled = true
    @State private var model: TextFieldModel

    init(site: KotlinTextFieldState, isOpen: Binding<Bool>, enabled: Bool = true) {
        self.site = site
        _isOpen = isOpen
        self.enabled = enabled
        _model = State(initialValue: TextFieldModel(site))
    }

    var body: some View {
        DisclosureGroup(isExpanded: $isOpen) {
            AppTextField(label: .detailsDiveSiteLabel, model: model, state: site, layout: .row)
        } label: {
            StripLabel(Text(.detailsDiveSiteLabel), summary: Text(ActivityFormTexts.shared.diveSiteSummary(site: model.text)))
        }
        .disabled(!enabled)
    }
}

/// An outdoor climb's ticks as a strip of the form, under Crag (climbing/route-ticks; the shared `ActivityFormTicksStrip`): the count and
/// hardest send on its line ("3 routes · hardest 5.11c"), opening to a row per tick (the grade chip, the route, its result and felt
/// grade), each opening the tick sheet, then Add route (`TickAddRows`: the crag's routes by grade under a search over every crag's, and
/// Add a missing route). The tick sheet (`TickSheetView`) shows while the field holds one. What each says is Kotlin's (`TicksTexts`,
/// `TickRow`, `RouteTexts`).
struct ActivityFormTicksStrip: View {
    let field: TicksField
    @Binding var isOpen: Bool
    var enabled = true

    var body: some View {
        let ticks = field.shown
        DisclosureGroup(isExpanded: $isOpen) {
            ForEach(ticks, id: \.index) { shown in
                RouteRow(
                    route: shown.row.route, name: Text(shown.row.name), line: shown.row.line,
                    opens: enabled ? { send(TicksEvent.OpenTick(index: shown.index)) } : nil
                ) { EmptyView() }
            }
            if let add = field.add {
                TickAddRows(add: add, enabled: enabled, send: send)
            } else if field.canAdd {
                Button {
                    send(TicksEvent.OpenAdd.shared)
                } label: {
                    Label {
                        Text(TicksTexts.shared.add)
                    } icon: {
                        Image(.add)
                    }
                }
                .disabled(!enabled)
            }
        } label: {
            StripLabel(Text(TicksTexts.shared.title), summary: Text(TicksTexts.shared.summary(field: field)))
                // On the label, the one row that is always there: on the group a form gives the sheet to each of its rows, and one that
                // comes or goes closes it as it opens.
                .sheet(isPresented: .shown(field.sheet != nil) { send(TicksEvent.Cancel.shared) }) {
                    if let sheet = field.sheet {
                        TickSheetView(sheet: sheet, send: send)
                    }
                }
        }
    }

    private func send(_ event: any TicksEvent) {
        field.eventSink(event)
    }
}

/// Add route in the open Routes strip (climbing/route-ticks): its heading with Cancel, the search over every crag's routes, then the
/// search's answers or, with none typed, the activity's crag's routes easiest first under their grade bands, each opening the tick
/// sheet; and Add a missing route at its foot when the field offers it.
struct TickAddRows: View {
    let add: AddRouteList
    let enabled: Bool
    let send: (any TicksEvent) -> Void
    @State private var query: TextFieldModel

    init(add: AddRouteList, enabled: Bool, send: @escaping (any TicksEvent) -> Void) {
        self.add = add
        self.enabled = enabled
        self.send = send
        _query = State(initialValue: TextFieldModel(add.query))
    }

    var body: some View {
        let texts = TicksTexts.shared
        HStack {
            Text(texts.addTitle).font(.subheadline.weight(.semibold)).accessibilityAddTraits(.isHeader)
            Spacer()
            AppTextButton(.actionCancel) { send(TicksEvent.CloseAdd.shared) }
        }
        AppTextField(label: texts.search, model: query, state: add.query, layout: .row, hint: Text(texts.searchHint))
            .disabled(!enabled)
        let searching = add.searching(typed: query.text)
        if searching && add.noResults {
            Text(texts.noResults).font(.footnote).foregroundStyle(.secondary)
        } else if searching {
            routes(add.results.elements(as: RouteViewBasic.self))
        } else if add.loading {
            AppProgress(small: true).frame(maxWidth: .infinity)
        } else {
            if let title = add.cragTitle {
                Text(title).font(.subheadline.weight(.semibold)).accessibilityAddTraits(.isHeader)
            }
            RouteBandRows(bands: add.bands, row: row)
        }
        if add.offersMissing {
            AppTextButton(texts.missing) { send(TicksEvent.AddMissing.shared) }
                .disabled(!enabled)
        }
    }

    private func routes(_ routes: [RouteViewBasic]) -> some View {
        ForEach(routes, id: \.uri.value, content: row)
    }

    /// A route's row, a route this activity already ticks showing its result (picking it opens that tick).
    @ViewBuilder private func row(_ route: RouteViewBasic) -> some View {
        let opens: (() -> Void)? = enabled ? { send(TicksEvent.PickRoute(uri: route.uri.value)) } : nil
        if let ticked = add.tickedResult(uri: route.uri.value) {
            RouteRow(route: route, routeLine: true, opens: opens) {
                ResultChip(result: ticked, boulder: RouteTexts.shared.isBoulder(route: route))
            }
        } else {
            RouteRow(route: route, opens: opens)
        }
    }
}

/// The tick sheet over one route (climbing/route-ticks; the shared `TickSheetContent`), committing from its bar: Cancel, the route's name,
/// Add or Done (`TickSheet.confirmLabel`, while `canConfirm`). Under the title the route's grade, style, length and crag; Result as an inline
/// picker (Onsight, Flash, Redpoint, then More… opening the rarer route results; a boulder problem's four); Felt like as a stepper of one
/// grade in the route's system a step, "Given 5.11c" under it, only for a route graded in a known system; the optional note with its count;
/// and Remove for a tick already in the strip.
struct TickSheetView: View {
    let sheet: TickSheet
    let send: (any TicksEvent) -> Void
    @State private var note: TextFieldModel
    @Environment(\.stats) private var stats

    /// The picker's selection while no result is chosen: no choice's key, so none is checked (More…'s is empty).
    private static let none = "none:"

    init(sheet: TickSheet, send: @escaping (any TicksEvent) -> Void) {
        self.sheet = sheet
        self.send = send
        _note = State(initialValue: TextFieldModel(sheet.note))
    }

    var body: some View {
        let texts = TicksTexts.shared
        NavigationStack {
            Form {
                if let line = sheet.line(units: stats.units) {
                    Section {
                        Text(line).foregroundStyle(.secondary)
                    }
                }
                Section {
                    ChoiceList(Text(texts.result), options: sheet.options, selected: sheet.result ?? Self.none) {
                        send(TicksEvent.ChooseResult(result: $0))
                    }
                } header: {
                    SectionHeader(Text(texts.result))
                }
                if sheet.offersFelt {
                    Section {
                        felt
                    } footer: {
                        if let given = sheet.feltGiven { Text(given) }
                    }
                }
                Section {
                    AppTextField(
                        label: texts.note, model: note, state: sheet.note, layout: .multiline,
                        supportingText: AppStrings.string(texts.noteCount(note: note.text)), isError: !texts.noteFits(note: note.text))
                }
                if sheet.existing {
                    Section {
                        Button(role: .destructive) {
                            send(TicksEvent.Remove.shared)
                        } label: {
                            Text(texts.remove)
                        }
                    }
                }
            }
            .navigationTitle(Text(sheet.title))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(.actionCancel) { send(TicksEvent.Cancel.shared) }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button {
                        send(TicksEvent.Confirm.shared)
                    } label: {
                        Text(sheet.confirmLabel)
                    }
                    .disabled(!sheet.canConfirm)
                }
            }
        }
    }

    /// Felt like: the grade, one grade of the route's system a step, neither past the scale's ends.
    private var felt: some View {
        let texts = TicksTexts.shared
        // A side past the scale's end is nil, which the stepper shows as unavailable.
        let harder: (() -> Void)? = sheet.canFeltHarder ? { send(TicksEvent.StepFelt(delta: 1)) } : nil
        let easier: (() -> Void)? = sheet.canFeltEasier ? { send(TicksEvent.StepFelt(delta: -1)) } : nil
        return Stepper(onIncrement: harder, onDecrement: easier) {
            HStack {
                Text(texts.felt)
                Spacer()
                Text(verbatim: sheet.felt ?? "").font(.body.weight(.semibold)).monospacedDigit()
            }
            .accessibilityElement(children: .combine)
        }
    }
}
