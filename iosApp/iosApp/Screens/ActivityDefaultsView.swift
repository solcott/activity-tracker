import SwiftUI

/// Who new activities and each of their detail categories are shown to unless the athlete chooses otherwise (ui/settings-layout),
/// drawn from the states `ActivityDefaultsPresenter` publishes as a card of strips: new activities, then a strip per category, each
/// summarising its audience and opening to the four audiences with who each is, those wider than new activities unavailable. What it
/// says that follows a rule, and when it can be changed, is Kotlin's (`VisibilityTexts`, `SettingsTexts`, `canChange`), shared with the
/// Compose page.
///
/// Alone it is titled in the stack's bar; beside Settings' list, where it is the page shown until a row is chosen, in its own header.
struct ActivityDefaultsView: View {
    let state: ActivityDefaultsState
    /// The open strip: "activity", a category's token, or none.
    @State private var open: String?

    var body: some View {
        Form {
            SaveWaitingSection(waiting: state.saveWaiting)
            if let error = state.readError {
                Section { ErrorMessage(error, layout: .row, retry: { state.eventSink(ActivityDefaultsEvent.Retry.shared) }) }
            }
            if let defaults = state.defaults {
                content(defaults)
            } else if let error = state.error {
                // Nothing to choose from until the defaults are read, as the shared page.
                FormErrorSection(error)
            }
            photos
            sharing
        }
        .pageTitle(Text(.settingsActivityDefaults))
    }

    /// Whether this device's forms remind the athlete of photos with no description (feed/photo-descriptions), with the note under it.
    private var photos: some View {
        Section {
            SettingSwitchRow(title: Text(PhotoDescriptionTexts.shared.setting), isOn: state.remindToDescribe, note: nil) {
                state.eventSink(ActivityDefaultsEvent.RemindToDescribeChanged(on: $0))
            }
        } footer: {
            Text(PhotoDescriptionTexts.shared.settingNote)
        }
    }

    /// Whether Public activities are shared with other apps as for-my.space records (feed/formy-mirror), with one More for both switches.
    private var sharing: some View {
        let texts = SettingsTexts.shared
        let sharing = SettingExplanation(explanation: texts.sharingExplanation, note: texts.sharingStatus(state: state))
        let followDeletes = SettingExplanation(explanation: texts.followDeletesExplanation, note: texts.followDeletesStatus(state: state))
        return ExplainedSection(settings: [sharing, followDeletes], header: Text(.settingsSharingHeading)) {
            SettingSwitchRow(title: Text(.settingsSharing), isOn: state.sharingShownOn, enabled: state.canChangeSharing, setting: sharing) {
                state.eventSink(ActivityDefaultsEvent.SharingChanged(on: $0))
            }
            // Deletes made in another app follow here (feed/formy-adoption); on unless turned off.
            SettingSwitchRow(
                title: Text(texts.followDeletes), isOn: state.followDeletesShownOn, enabled: state.canChangeFollowDeletes,
                setting: followDeletes
            ) { state.eventSink(ActivityDefaultsEvent.FollowDeletesChanged(on: $0)) }
        } after: {
            // Offered only once the athlete's repo holds a workout another app shared that isn't here yet (feed/formy-adoption).
            if state.offersBringInAll {
                AppListRow(opens: { state.eventSink(ActivityDefaultsEvent.BringInAll.shared) }) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(texts.bringInAll)
                        Text(texts.bringInAllLine).font(.footnote).foregroundStyle(.secondary)
                    }
                }
            }
        }
    }

    @ViewBuilder private func content(_ defaults: VisibilityFields) -> some View {
        let texts = SettingsTexts.shared
        let categories = defaults.categories.elements(as: CategoryVisibility.self)
        Section {
            ChoiceStripRow(
                title: Text(.settingsDefaultsActivity), summary: nil,
                options: texts.activityOptions(defaults: defaults), selected: defaults.activity, enabled: state.canChange,
                isOpen: .strip("activity", of: $open)
            ) {
                AudienceMark(visibility: defaults.activity)
            } choose: {
                defaults.eventSink(VisibilityEvent.ActivityChanged(visibility: $0))
            }
        }
        if !categories.isEmpty {
            Section {
                let options = texts.categoryOptions(defaults: defaults)
                ForEach(categories, id: \.category) { category in
                    ChoiceStripRow(
                        title: Text(VisibilityTexts.shared.categoryName(fields: defaults, category: category.category)),
                        summary: nil, options: options,
                        selected: category.visibility, enabled: state.canChange, isOpen: .strip(category.category, of: $open),
                        note: VisibilityTexts.shared.categoryHelp(category: category.category)
                    ) {
                        AudienceMark(visibility: category.visibility)
                    } choose: {
                        defaults.eventSink(VisibilityEvent.CategoryChanged(category: category.category, visibility: $0))
                    }
                }
            } header: {
                SectionHeader(Text(.detailVisibilityHeading))
            }
        }
        // The page's notes, under its last section as the shared page ends with them, then a failed save.
        Section {
            if let error = state.error {
                ErrorMessage(error, layout: .row)
            }
        } footer: {
            VStack(alignment: .leading, spacing: 8) {
                if let followers = VisibilityTexts.shared.followersExplanation(fields: defaults) {
                    Explanation(followers, style: .primary)
                }
                SettingNote(
                    explanation: texts.defaultsExplanation, note: texts.defaultsStatus(defaults: defaults, saving: state.saving),
                    style: .primary)
            }
        }
    }
}

#if DEBUG
    #Preview("Activity defaults") {
        SamplePages(Samples.activityDefaults) { state in NavigationStack { ActivityDefaultsView(state: state) } }
    }

    #Preview("Activity defaults beside the list", traits: .landscapeLeft) {
        if let settings = Samples.settings["loaded"], let activityDefaults = Samples.activityDefaults["loaded"] {
            NavigationStack {
                SettingsColumns(
                    list: {
                        SettingsView(state: settings)
                            .environment(\.settingsLayout, .beside(SettingsRows.activityDefaults))
                    },
                    page: ActivityDefaultsView(state: activityDefaults).environment(\.inPane, true))
            }
        }
    }
#endif
