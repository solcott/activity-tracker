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
/// 1. the activity's map over its figures (figures only when it has no route);
/// 2. Photos, with Add up to the activity's limit;
/// 3. strips for the sport, the title and description, the gear and who sees it, each a `StripLabel` summing its value up in a line,
///    opening in place (gear opens its sheet).
///
/// A form whose activity takes no photos or description (Join activity's copy) passes no `details`: it has no Photos section, and its
/// title strip holds the title alone.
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
    var gear: GearField?
    var visibility: VisibilityFields?
    var enabled = true
    @ViewBuilder let map: () -> Map
    @ViewBuilder let more: () -> More

    @State private var open: Strip?

    private enum Strip { case sport, title, visibility }

    init(
        title: KotlinTextFieldState, titleHint: (any AppText)?, details: ActivityDetailsFields?, sport: ActivityFormSport<SportPicker>?,
        figures: [LabeledText] = [], gear: GearField? = nil, visibility: VisibilityFields? = nil, enabled: Bool = true,
        @ViewBuilder map: @escaping () -> Map, @ViewBuilder more: @escaping () -> More
    ) {
        self.title = title
        self.titleHint = titleHint
        self.details = details
        self.sport = sport
        self.figures = figures
        self.gear = gear
        self.visibility = visibility
        self.enabled = enabled
        self.map = map
        self.more = more
    }

    var body: some View {
        if Map.self != EmptyView.self || !figures.isEmpty {
            Section {
                map().listRowInsets(EdgeInsets())
                if !figures.isEmpty {
                    FigureRow(figures, spacing: 16).padding(.vertical, 4)
                }
            }
        }
        if let details {
            ActivityPhotosSection(fields: details, enabled: enabled)
        }
        Section {
            if let sport { ActivityFormSportStrip(sport: sport, isOpen: .strip(.sport, of: $open), enabled: enabled) }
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
        figures: [LabeledText] = [], gear: GearField? = nil, visibility: VisibilityFields? = nil, enabled: Bool = true
    ) {
        self.init(
            title: title, titleHint: titleHint, details: details, sport: sport, figures: figures, gear: gear, visibility: visibility,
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

/// The form's Title strip (the shared `ActivityFormTitleStrip`): the title and, with `details`, the description, the dive site unless
/// `withDiveSite` is off (Edit gives it a strip of its own, `ActivityFormDiveSiteStrip`) and the card's preview. Its line is the title
/// and the description's first line, or the title alone in a form with no description. Its fields follow their Kotlin states.
struct ActivityFormTitleStrip: View {
    let title: KotlinTextFieldState
    /// What a blank title saves as, shown while it is blank: the activity's type.
    let titleHint: (any AppText)?
    let details: ActivityDetailsFields?
    @Binding var isOpen: Bool
    var enabled = true
    var withDiveSite = true

    @State private var titleModel: TextFieldModel
    @State private var aboutModel: TextFieldModel?
    @State private var diveSite: TextFieldModel?

    init(
        title: KotlinTextFieldState, titleHint: (any AppText)?, details: ActivityDetailsFields?, isOpen: Binding<Bool>,
        enabled: Bool = true,
        withDiveSite: Bool = true
    ) {
        self.title = title
        self.titleHint = titleHint
        self.details = details
        _isOpen = isOpen
        self.enabled = enabled
        self.withDiveSite = withDiveSite
        _titleModel = State(initialValue: TextFieldModel(title))
        _aboutModel = State(initialValue: details.map { TextFieldModel($0.about) })
        _diveSite = State(initialValue: withDiveSite ? details?.diveSite.map { TextFieldModel($0) } : nil)
    }

    var body: some View {
        DisclosureGroup(isExpanded: $isOpen) {
            ActivityTitleField(label: .detailsTitleLabel, model: titleModel, state: title, hint: titleHint.map { Text($0) })
            if let details, let aboutModel {
                AppTextField(
                    label: .detailsDescriptionLabel, model: aboutModel, state: details.about, layout: .multiline,
                    hint: Text(.detailsDescriptionPlaceholder),
                    supportingText: ActivityTextLimits.shared.descriptionCounter(text: aboutModel.text).map { AppStrings.string($0) },
                    isError: !ActivityTextLimits.shared.descriptionFits(text: aboutModel.text))
                if let diveSite, let site = details.diveSite {
                    AppTextField(label: .detailsDiveSiteLabel, model: diveSite, state: site, layout: .row)
                }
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
/// your track"), opening to the crags near the track, nearest first, then None, as an inline picker, then a search over every crag by
/// name with its answers under it. What each says is Kotlin's `CragStripTexts`.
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
                Text(texts.title), options: texts.nearby(field: field, units: stats.units), selected: selected, enabled: enabled,
                onSelect: pick)
            AppTextField(
                label: texts.search, model: query, state: field.query, layout: .row, hint: Text(texts.searchHint)
            )
            .disabled(!enabled)
            if field.noResults {
                Text(texts.noResults).font(.footnote).foregroundStyle(.secondary)
            }
            let results = texts.results(field: field, units: stats.units)
            if !results.isEmpty {
                ChoiceList(Text(texts.search), options: results, selected: selected, enabled: enabled, onSelect: pick)
            }
        } label: {
            StripLabel(Text(texts.title), summary: Text(texts.summary(field: field)))
        }
    }

    private func pick(_ key: String) {
        field.eventSink(CragStripTexts.shared.pick(key: key))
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
