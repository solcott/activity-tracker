import SwiftUI

/// Adding a missing route at a crag (climbing/route-records; DESIGN.md "Save bar"), from the tick editor's route search, a grouped form
/// over the states `CreateRoutePresenter` publishes: the routes at the crag the name already holds, each with Tick this instead, today's
/// allowance used and a failed check or publish above the strips, then Name (open at first), Style, Grade (its system and grade, each a
/// menu choice) and Length (metres and pitches) as disclosure rows opened from `state.openStrip`, what publishing makes public under them,
/// and Publish in the bottom `SaveBar` naming the route's parts, with progress while it runs. What it says is Kotlin's (`CreateRouteState`,
/// `RouteTexts`), shared with the Compose form.
struct CreateRouteView: View {
    let state: CreateRouteState

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadCragRoutes, retry: { send(CreateRouteEvent.Retry.shared) }) {
            // The crag is read from the typed getter, never from the content's erased value.
            if state.cragUri != nil {
                FormWithSaveBar {
                    CreateRouteForm(state: state)
                } bar: { inPane in
                    SaveBar(publishes: state, inPane: inPane) { send(CreateRouteEvent.Publish.shared) }
                }
            }
        }
        .pageTitle(Text(.routeCreateTitle))
    }

    private func send(_ event: any CreateRouteEvent) {
        state.eventSink(event)
    }
}

/// The form once the crag has loaded, made then so its fields follow the state from the start.
private struct CreateRouteForm: View {
    let state: CreateRouteState
    @State private var name: TextFieldModel
    @State private var length: TextFieldModel
    @State private var pitches: TextFieldModel
    @Environment(\.stats) private var stats

    /// The most digits a length or pitch count takes (2,000 m), as the shared form's.
    private static let digits = TextFieldRules(digitsOnly: true, maxLength: 4)
    /// The grade menu's key for no grade.
    private static let noGrade = ""

    init(state: CreateRouteState) {
        self.state = state
        _name = State(initialValue: TextFieldModel(state.name))
        _length = State(initialValue: TextFieldModel(state.length, rules: Self.digits))
        _pitches = State(initialValue: TextFieldModel(state.pitches, rules: Self.digits))
    }

    var body: some View {
        let enabled = !state.publishing
        Form {
            duplicates
            CreatePlaceNotices(
                error: state.actionError, limit: state.limitReached ? .routeCreateLimit : nil, duplicatesHeader: .routeCreateDuplicate,
                duplicates: [])
            Section {
                CreatePlaceNameStrip(
                    isExpanded: binding(.Name), title: CreatePlaceTexts.shared.nameTitle, fieldLabel: .routeCreateName, model: name,
                    state: state.name, disabled: !enabled)
                DisclosureGroup(isExpanded: binding(.Style)) {
                    ChoiceList(
                        Text(.routeCreateStyle),
                        options: state.styles.elements(as: String.self).map {
                            ChoiceOption(key: $0, title: state.styleLabel(style: $0), line: nil, unavailable: nil)
                        }, selected: state.style, enabled: enabled
                    ) { send(CreateRouteEvent.StyleChosen(style: $0)) }
                } label: {
                    StripLabel(Text(.routeCreateStyle), summary: Text(state.styleSummary))
                }
                DisclosureGroup(isExpanded: binding(.Grade)) {
                    grade(enabled: enabled)
                } label: {
                    StripLabel(Text(.routeCreateGrade), summary: Text(state.gradeSummary))
                }
                DisclosureGroup(isExpanded: binding(.Length)) {
                    AppTextField(
                        label: state.lengthLabel, model: length, state: state.length, layout: .row,
                        options: TextFieldOptions(keyboard: .numberPad))
                    AppTextField(
                        label: .routeCreatePitches, model: pitches, state: state.pitches, layout: .row,
                        options: TextFieldOptions(keyboard: .numberPad))
                } label: {
                    StripLabel(Text(.routeCreateLength), summary: state.lengthSummary.map { Text($0) })
                }
                .disabled(!enabled)
            } footer: {
                Text(.routeCreatePublic)
            }
            .stripMotion(state.openStrip)
        }
    }

    /// The routes at the crag this name already holds, each opening its page, with Tick this instead handing it back.
    @ViewBuilder private var duplicates: some View {
        let routes = state.duplicates.elements(as: RouteView.self)
        if !routes.isEmpty {
            Section {
                ForEach(routes, id: \.uri.value) { route in
                    let basic = RouteTexts.shared.basic(view: route)
                    RouteRow(
                        route: basic, line: RouteTexts.shared.rowLine(route: basic, units: stats.units, best: nil),
                        opens: { send(CreateRouteEvent.OpenRoute(route: route)) }
                    ) {
                        AppTextButton(.routeCreateTickInstead) { send(CreateRouteEvent.TickInstead(route: route)) }
                    }
                }
            } header: {
                SectionHeader(Text(.routeCreateDuplicate))
            }
        }
    }

    /// The grade system, then the grade in it or none, each a menu choice kept trailing on its row.
    @ViewBuilder private func grade(enabled: Bool) -> some View {
        let systems = state.systems.elements(as: String.self)
        AppPickerRow(
            name: String(localized: .routeCreateGradeSystem),
            selection: Binding(get: { state.gradeSystem }, set: { send(CreateRouteEvent.SystemChosen(system: $0)) }),
            options: systems, optionLabel: { AppStrings.string(RouteTexts.shared.system(system: $0)) }
        ) {
            Text(.routeCreateGradeSystem)
        }
        .disabled(!enabled)
        AppPickerRow(
            name: String(localized: .routeCreateGrade),
            selection: Binding(
                get: { state.grade ?? Self.noGrade },
                set: { send(CreateRouteEvent.GradeChosen(grade: $0 == Self.noGrade ? nil : $0)) }),
            options: [Self.noGrade] + state.grades.elements(as: String.self),
            optionLabel: { AppStrings.string(RouteTexts.shared.gradeChip(grade: $0 == Self.noGrade ? nil : $0)) }
        ) {
            Text(.routeCreateGrade)
        }
        .disabled(!enabled)
    }

    private func binding(_ strip: CreateRouteStrip) -> Binding<Bool> {
        .strip(isOpen: { state.isOpen(strip: strip) }, toggle: { send(CreateRouteEvent.ToggleStrip(strip: strip)) })
    }

    private func send(_ event: any CreateRouteEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Add route") {
        SamplePages(Samples.createRoute) { state in NavigationStack { CreateRouteView(state: state) } }
    }

    #Preview("Add route, beyond these") {
        SamplePages(Samples.createRouteVariants) { state in NavigationStack { CreateRouteView(state: state) } }
    }
#endif
