import SwiftUI

/// Settings' list (ui/settings-layout), drawn from the states `SettingsPresenter` publishes: the units choice, saved in place, and a
/// row for each page, grouped, each summarizing its page where it has been read. What the summaries say is Kotlin's `SettingsTexts`,
/// shared with the Compose list. On a wide window the shell shows the chosen page beside it (`SettingsColumns`), and the list marks
/// that page's row.
///
/// Moderation isn't offered: moderators review on desktop and web.
struct SettingsView: View {
    let state: SettingsState
    @Environment(\.settingsLayout) private var layout
    @State private var query: TextFieldModel
    /// The open strip, on the list or among the results: a match's key, or none.
    @State private var openMatch: String?

    init(state: SettingsState) {
        self.state = state
        _query = State(initialValue: TextFieldModel(state.search))
    }

    var body: some View {
        List {
            if let results = state.results {
                searchResults(results.elements(as: SettingsResultGroup.self))
            } else {
                settingsList
            }
        }
        .listStyle(.insetGrouped)
        .navigationTitle(Text(.settingsTitle))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar { if layout.pane.twoPane { titleOverList } }
        .searchable(text: query.binding, placement: .navigationBarDrawer(displayMode: .always), prompt: Text(.settingsSearchHint))
        .autocorrectionDisabled()
        .follows(query, state: state.search)
        // The index in the shown words, which the presenter matches what's typed against.
        .task { state.eventSink(SettingsEvent.SearchWords(words: SettingsIndex.shared.searchTexts().map(AppStrings.string))) }
    }

    /// The list as it shows with nothing typed: the sections in order.
    @ViewBuilder private var settingsList: some View {
        Section {
            accountCard
        } header: {
            SectionHeader(Text(.settingsSectionAccount))
        }
        Section {
            units
        } header: {
            SectionHeader(Text(.settingsSectionGeneral))
        }
        Section {
            row(
                .settingsActivityDefaults,
                summary: SettingsTexts.shared.defaultVisibility(visibility: state.defaultActivityVisibility),
                opens: SettingsRows.activityDefaults)
            row(
                .settingsPrivacyZones,
                summary: SettingsTexts.shared.privacyZones(count: state.privacyZoneCount, hidesRouteEnds: state.hidesRouteEnds),
                opens: SettingsRows.privacyZones)
            // In place of the two choices below, which are left out until they're read.
            if let error = state.readError {
                ErrorMessage(error, layout: .row, retry: { state.eventSink(SettingsEvent.Retry.shared) })
            }
            // Whether a link opens Public activities and posts without an account (profile/signed-out-visibility), once it's read.
            if let shown = state.signedOutShown {
                SettingSwitchRow(
                    title: Text(SettingsTexts.shared.signedOut), isOn: shown, enabled: !state.savingSignedOut,
                    explanation: SettingsTexts.shared.signedOutExplanation, note: SettingsTexts.shared.signedOutStatus(state: state)
                ) { state.eventSink(SettingsEvent.SignedOutShownChanged(shown: $0)) }
            }
            // Who can mention the athlete (graph/mention-policy), opening in place, once it's read.
            if let mentions = state.mentions {
                matchRow(mentions)
            }
            // This device's choice to search Bluesky at sign-in, the login offer's (auth/handle-typeahead), once it's read.
            if let on = state.blueskySearch {
                SettingSwitchRow(
                    title: Text(SettingsTexts.shared.blueskySearch), isOn: on, enabled: true,
                    explanation: SettingsTexts.shared.blueskySearchExplanation, note: nil
                ) { state.eventSink(SettingsEvent.BlueskySearchChanged(on: $0)) }
            }
            row(
                .settingsSegmentsAndGroups,
                summary: SettingsTexts.shared.segmentMatching(on: state.segmentMatching),
                opens: SettingsRows.segmentsAndGroups)
            row(
                .settingsClubs,
                summary: ClubsSettingsTexts.shared.summary(showByDefault: state.clubsShownByDefault),
                opens: SettingsRows.clubs)
            row(
                AiUseTexts.shared.title,
                summary: state.aiUse,
                opens: SettingsRows.aiUse)
            row(
                OrganizationSettingsTexts.shared.title,
                summary: state.organization,
                opens: SettingsRows.organization)
        } header: {
            SectionHeader(Text(.settingsSectionPrivacy))
        }
        Section {
            row(.settingsZones, opens: SettingsRows.trainingZones)
            row(.settingsGear, opens: SettingsRows.gear)
            // Only where the phone reads sensors; the iOS app always does.
            if let sensors = state.sensors {
                row(.sensorsTitle, summary: sensors, opens: SettingsRows.sensors)
            }
        } header: {
            SectionHeader(Text(.settingsSectionTraining))
        }
        Section {
            row(.settingsBlockedAccounts, opens: SettingsRows.blocked)
            row(.settingsMutedAccounts, opens: SettingsRows.muted)
        } header: {
            SectionHeader(Text(.settingsSectionSafety))
        }
        Section {
            row(HelpTexts.shared.title, opens: SettingsRows.help)
        }
    }

    /// The account card: the avatar, the display name (or handle) over the handle, and that the sign-in needs renewing.
    private var accountCard: some View {
        AppListRow(selected: layout.marks(SettingsRows.account), opens: { open(SettingsRows.account) }) {
            AccountHeader(
                avatar: state.avatar, name: state.accountName, handle: state.handle,
                summary: SettingsTexts.shared.accountSummary(state: state))
        }
    }

    /// What a search found, under each page's name, or that nothing matched, with a way back to the list.
    @ViewBuilder private func searchResults(_ groups: [SettingsResultGroup]) -> some View {
        if groups.isEmpty {
            Section {
                Text(SettingsTexts.shared.searchNone(query: query.text))
                AppTextButton(.searchClear) { state.eventSink(SettingsEvent.ClearSearch.shared) }
            }
        } else {
            ForEach(Array(groups.enumerated()), id: \.offset) { _, group in
                Section {
                    ForEach(group.matches.elements(as: (any SettingsMatch).self), id: \.key) { match in
                        matchRow(match)
                    }
                } header: {
                    SectionHeader(Text(group.title))
                }
            }
        }
    }

    /// One match, drawn as the setting itself: a page's row, a switch, or a choice.
    @ViewBuilder private func matchRow(_ match: any SettingsMatch) -> some View {
        if let page = match as? SettingsMatch.Page {
            AppListRow(
                Text(page.title), summary: page.summary.map { Text($0) },
                opens: {
                    state.eventSink(SettingsEvent.OpenMatch(key: page.key))
                })
        } else if let toggle = match as? SettingsMatch.Toggle {
            SettingSwitchRow(
                title: Text(toggle.title), isOn: toggle.checked, enabled: toggle.enabled, explanation: toggle.explanation,
                note: toggle.note
            ) { state.eventSink(SettingsEvent.Toggle(key: toggle.key, on: $0)) }
        } else if let choice = match as? SettingsMatch.Choice {
            let options = choice.options.elements(as: ChoiceOption.self)
            if choice.segmented {
                VStack(alignment: .leading, spacing: 8) {
                    Text(choice.title)
                    Picker(selection: Binding(get: { choice.selected }, set: { send(choice, $0) })) {
                        ForEach(options, id: \.key) { Text($0.title).tag($0.key) }
                    } label: {
                        Text(choice.title)
                    }
                    .segmentedChoice()
                    .labelsHidden()
                    .disabled(!choice.enabled)
                    if let line = choice.note ?? options.first(where: { $0.key == choice.selected })?.line {
                        Text(line).font(.footnote).foregroundStyle(.secondary)
                    }
                }
                .padding(.vertical, 4)
            } else {
                ChoiceStripRow(
                    title: Text(choice.title), summary: Text(choice.summary), options: options, selected: choice.selected,
                    enabled: choice.enabled, isOpen: .strip(choice.key, of: $openMatch),
                    help: choice.explanation?.line, note: choice.note
                ) { send(choice, $0) }
            }
        }
    }

    private func send(_ choice: SettingsMatch.Choice, _ key: String) {
        state.eventSink(SettingsEvent.Choose(key: choice.key, choice: key))
    }

    /// Beside a page the bar spans both columns, and its title, centred in the window, would sit over the page. So there the bar's
    /// centre is left empty and the title goes next to the back button, over the list it names.
    @ToolbarContentBuilder private var titleOverList: some ToolbarContent {
        ToolbarItem(placement: .principal) { Color.clear.frame(width: 1, height: 1).accessibilityHidden(true) }
        if #available(iOS 26.0, *) {
            // Text, not a button: without the glass a bar item gets.
            ToolbarItem(placement: .topBarLeading) { leadingTitle }.sharedBackgroundVisibility(.hidden)
        } else {
            ToolbarItem(placement: .topBarLeading) { leadingTitle }
        }
    }

    private var leadingTitle: some View {
        Text(.settingsTitle).font(.headline).fixedSize().accessibilityAddTraits(.isHeader)
    }

    /// The units choice, saved as soon as it changes, with what it means under it.
    private var units: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(.settingsUnitsHeading)
            Picker(selection: unitsChoice) {
                UnitSystemChoices()
            } label: {
                Text(.settingsUnitsHeading)
            }
            .segmentedChoice()
            .labelsHidden()
            .disabled(state.saving)
            Text(SettingsTexts.shared.unitsNote(units: state.units, saving: state.saving))
                .font(.footnote)
                .foregroundStyle(.secondary)
            if let error = state.error {
                ErrorMessage(error, layout: .row).font(.footnote)
            }
        }
        .padding(.vertical, 4)
    }

    /// The presenter's choice, which it changes at once and puts back if the save fails.
    private var unitsChoice: Binding<UnitSystem> {
        Binding(get: { state.units }, set: { state.eventSink(SettingsEvent.UnitsChanged(units: $0)) })
    }

    private func row(_ title: LocalizedStringResource, summary: (any AppText)? = nil, opens page: any SettingsPage) -> some View {
        listRow(Text(title), summary: summary, opens: page)
    }

    private func row(_ title: any AppText, summary: (any AppText)? = nil, opens page: any SettingsPage) -> some View {
        listRow(Text(title), summary: summary, opens: page)
    }

    /// A row titled `title` that opens `page`, marked while it's the page shown beside the list.
    private func listRow(_ title: Text, summary: (any AppText)?, opens page: any SettingsPage) -> some View {
        AppListRow(title, summary: summary.map { Text($0) }, selected: layout.marks(page), opens: { open(page) })
    }

    private func open(_ page: any SettingsPage) {
        state.eventSink(SettingsEvent.Open(page: page))
    }
}

/// The page each of Settings' rows opens. Four contract modules hold them: settings' own, gear's, sensors' and the profile's.
enum SettingsRows {
    static var account: any SettingsPage { SettingsPackage.AccountScreen.shared }
    static var activityDefaults: any SettingsPage { SettingsPackage.ActivityDefaultsScreen.shared }
    static var privacyZones: any SettingsPage { SettingsPackage.PrivacyZonesScreen.shared }
    static var segmentsAndGroups: any SettingsPage { SettingsPackage.SegmentsAndGroupsScreen.shared }
    static var clubs: any SettingsPage { SettingsPackage.ClubsSettingsScreen.shared }
    static var aiUse: any SettingsPage { SettingsPackage.AiUseScreen.shared }
    static var organization: any SettingsPage { SettingsPackage.OrganizationSettingsScreen.shared }
    static var trainingZones: any SettingsPage { SettingsPackage.TrainingZonesScreen.shared }
    static var gear: any SettingsPage { GearListScreen.shared }
    static var sensors: any SettingsPage { SensorsScreen.shared }
    static var blocked: any SettingsPage { BlockListScreen(kind: .Blocked) }
    static var muted: any SettingsPage { BlockListScreen(kind: .Muted) }
    static var help: any SettingsPage { SettingsPackage.HelpScreen.shared }
}

/// How Settings is laid out around its list: one page at a time, or the list beside a page, whose row it marks. Kotlin's `SettingsPane`
/// holds it and decides which row is marked (`marks`), as it does for the Compose list.
struct SettingsLayout: @unchecked Sendable {
    // Unchecked because a Kotlin class isn't declared Sendable in Swift; this one is an immutable value.
    let pane: SettingsPane

    /// One page at a time: no row is marked.
    static var single: SettingsLayout { SettingsLayout(pane: SettingsPane.Companion.shared.Single) }

    /// The list beside `page`.
    static func beside(_ page: any SettingsPage) -> SettingsLayout {
        SettingsLayout(pane: SettingsPane(twoPane: true, shownPage: page))
    }

    func marks(_ page: any SettingsPage) -> Bool { pane.marks(page: page) }
}

extension EnvironmentValues {
    /// How Settings is laid out, for its list. The shell sets it when it draws a page beside the list.
    @Entry var settingsLayout = SettingsLayout.single
}

/// Settings' list with, on a wide window, the page it opened beside it (ui/settings-layout). The list is the same view narrow and wide,
/// so crossing the width keeps its scroll position. There is no navigation container in here: the bar over both columns is the stack's
/// own, with its back button, and a page draws whatever bar it has under it. (A `NavigationStack` inside a stack's destination is never
/// shown, and a `NavigationSplitView` there chooses for itself which column shows; the roadmap's phase 4 probes.)
struct SettingsColumns<ListContent: View, Page: View>: View {
    private let list: ListContent
    private let page: Page?

    /// `page` is nil for one page at a time.
    init(@ViewBuilder list: () -> ListContent, page: Page?) {
        self.list = list()
        self.page = page
    }

    var body: some View {
        HStack(spacing: 0) {
            list.frame(maxWidth: page == nil ? .infinity : SettingsColumnsMetrics.listWidth)
            if let page {
                Divider().ignoresSafeArea()
                page.frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
    }
}

enum SettingsColumnsMetrics {
    /// The list's width beside a page, as on the other platforms.
    static let listWidth: CGFloat = 360
}

#if DEBUG
    #Preview("Settings") {
        SamplePages(Samples.settings) { state in NavigationStack { SettingsView(state: state) } }
    }

    #Preview("Settings beside a page", traits: .landscapeLeft) {
        if let settings = Samples.settings["loaded"] {
            NavigationStack {
                SettingsColumns(
                    list: {
                        SettingsView(state: settings)
                            .environment(\.settingsLayout, .beside(SettingsRows.privacyZones))
                    },
                    page: Text(verbatim: "Privacy zones"))
            }
        }
    }
#endif
