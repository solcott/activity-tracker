import SwiftUI

/// The sport strip of an `ActivityFormSections`: the line it shows (the sport chosen) and what it opens, the page's own picker. A recording
/// passes `locked`, since its sport is fixed once it starts, and the line then opens nothing.
struct ActivityFormSport<Picker: View> {
    let summary: any AppText
    var locked = false
    @ViewBuilder let picker: () -> Picker
}

extension ActivityFormSport where Picker == EmptyView {
    init(summary: any AppText) {
        self.init(summary: summary, locked: true) { EmptyView() }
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

    @State private var titleModel: TextFieldModel
    @State private var aboutModel: TextFieldModel?
    @State private var diveSite: TextFieldModel?
    @State private var open: Strip?
    @State private var choosingGear = false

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
        _titleModel = State(initialValue: TextFieldModel(title))
        _aboutModel = State(initialValue: details.map { TextFieldModel($0.about) })
        _diveSite = State(initialValue: details?.diveSite.map { TextFieldModel($0) })
    }

    var body: some View {
        if Map.self != EmptyView.self || !figures.isEmpty {
            Section {
                map().listRowInsets(EdgeInsets())
                if !figures.isEmpty {
                    HStack(alignment: .top, spacing: 16) {
                        ForEach(figures.indices, id: \.self) { index in
                            StatBlock(value: Text(figures[index].value), label: Text(figures[index].label), alignment: .leading)
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }
                    }
                    .padding(.vertical, 4)
                }
            }
        }
        if let details {
            ActivityPhotosSection(fields: details, enabled: enabled)
        }
        Section {
            if let sport { sportStrip(sport) }
            titleStrip
            if let gear { gearStrip(gear) }
            if let visibility { visibilityStrip(visibility) }
        }
        .stripMotion(open)
        if More.self != EmptyView.self {
            Section { more() }.disabled(!enabled)
        }
    }

    @ViewBuilder private func sportStrip(_ sport: ActivityFormSport<SportPicker>) -> some View {
        let label = StripLabel(Text(ActivityFormTexts.shared.sportTitle), summary: Text(sport.summary))
        if sport.locked {
            label.accessibilityElement(children: .combine)
        } else {
            DisclosureGroup(isExpanded: binding(.sport)) {
                sport.picker().disabled(!enabled)
            } label: {
                label
            }
        }
    }

    private var titleStrip: some View {
        DisclosureGroup(isExpanded: binding(.title)) {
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
            }
        } label: {
            StripLabel(
                Text(aboutModel == nil ? ActivityFormTexts.shared.titleOnlyTitle : ActivityFormTexts.shared.titleTitle),
                summary: Text(titleSummary))
        }
        .disabled(!enabled)
    }

    /// The title strip's line: the title and the description's first line, or the title alone in a form with no description.
    private var titleSummary: any AppText {
        if let aboutModel {
            ActivityFormTexts.shared.titleSummary(title: titleModel.text, placeholder: titleHint, description: aboutModel.text)
        } else {
            ActivityFormTexts.shared.titleSummary(title: titleModel.text, placeholder: titleHint)
        }
    }

    private func gearStrip(_ gear: GearField) -> some View {
        Button {
            choosingGear = true
        } label: {
            HStack(spacing: 8) {
                StripLabel(Text(ActivityFormTexts.shared.gearTitle), summary: Text(GearFieldTexts.shared.summary(field: gear)))
                    .frame(maxWidth: .infinity, alignment: .leading)
                DisclosureMark()
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .sheet(isPresented: $choosingGear) {
            GearFieldSheet(field: gear)
        }
    }

    private func visibilityStrip(_ fields: VisibilityFields) -> some View {
        let rows = VisibilityRows(fields: fields)
        return DisclosureGroup(isExpanded: binding(.visibility)) {
            let label = String(localized: .activityVisibilityHeading)
            rows.activityPicker(Text(verbatim: label), name: label).disabled(!(enabled && fields.canChoose))
            rows.categoryPickers.disabled(!enabled)
            Text(VisibilityTexts.shared.activityNote(fields: fields)).font(.footnote).foregroundStyle(.secondary)
        } label: {
            StripLabel(
                Text(ActivityFormTexts.shared.visibilityTitle), summary: Text(ActivityFormTexts.shared.visibilitySummary(fields: fields)))
        }
    }

    private func binding(_ strip: Strip) -> Binding<Bool> {
        Binding(get: { open == strip }, set: { open = $0 ? strip : nil })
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
