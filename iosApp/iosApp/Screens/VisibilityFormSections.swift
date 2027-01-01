import SwiftUI

/// An activity form's Privacy section (import, edit, manual entry, recording, accepting an invite): who may see the activity, its detail
/// categories folded under a row summing them up (`DetailsSummary.of`) until opened, then the rows the form adds (`more`,
/// such as Edit's leaderboard choice), with the notes under the section.
struct ActivityPrivacySection<More: View>: View {
    let fields: VisibilityFields
    /// What the activity's picker is called: who can see this activity, or the batch's.
    var label = String(localized: .activityVisibilityHeading)
    let enabled: Bool
    @ViewBuilder let more: () -> More
    @State private var detailsExpanded = false

    var body: some View {
        let rows = VisibilityRows(fields: fields)
        PageGroup {
            rows.activityPicker(Text(verbatim: label), name: label).disabled(!(enabled && fields.canChoose))
            if !rows.categories.isEmpty {
                DisclosureGroup(isExpanded: $detailsExpanded) {
                    if fields.offersMatchActivity || fields.offersDefaults {
                        // AppTextButton is borderless, so each takes only its own taps in the shared row.
                        HStack(spacing: 16) {
                            if fields.offersMatchActivity {
                                AppTextButton(.detailVisibilityMatchActivity) { fields.eventSink(VisibilityEvent.MatchActivity.shared) }
                            }
                            if fields.offersDefaults {
                                AppTextButton(.detailVisibilityUseDefaults) { fields.eventSink(VisibilityEvent.UseDefaults.shared) }
                            }
                        }
                        .disabled(!enabled)
                    }
                    rows.categoryPickers.disabled(!enabled)
                } label: {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(.detailVisibilityRow)
                        ForEach(0..<DetailsSummary.shared.of(fields: fields).count, id: \.self) { index in
                            DetailsSummaryText(line: DetailsSummary.shared.line(fields: fields, index: Int32(index)))
                        }
                    }
                }
            }
            more()
        } heading: {
            SectionHeader(Text(.activityPrivacyHeading))
        } footer: {
            VStack(alignment: .leading, spacing: 8) {
                // Said once, whether the activity or (shown) a detail is for followers.
                rows.note(
                    VisibilityTexts.shared.followersNote(selected: fields.chosen, approvesFollowers: fields.approvesFollowers)
                        ?? (detailsExpanded ? rows.categoriesFollowersNote : nil))
                if detailsExpanded {
                    Text(.detailVisibilityHelp)
                }
                KeptPublicNote(fields: fields)
                Text(VisibilityTexts.shared.activityNote(fields: fields))
            }
        }
    }
}

extension ActivityPrivacySection where More == EmptyView {
    init(fields: VisibilityFields, label: String = String(localized: .activityVisibilityHeading), enabled: Bool) {
        self.init(fields: fields, label: label, enabled: enabled) { EmptyView() }
    }
}

/// A summary line, its tier set off in semibold, all of it secondary so the row's title stays the strongest text.
private struct DetailsSummaryText: View {
    let line: DetailsSummaryLine

    var body: some View {
        let strong = AttributeContainer().inlinePresentationIntent(.stronglyEmphasized)
        Text(AttributedString(AppStrings.string(line.text), emphasizing: AppStrings.string(line.tier), strong))
            .font(.subheadline)
            .foregroundStyle(.secondary)
    }
}

/// The rows both layouts draw from the same fields.
struct VisibilityRows {
    let fields: VisibilityFields

    var categories: [CategoryVisibility] { fields.categories.elements(as: CategoryVisibility.self) }

    /// The activity's picker, called `label` (`name` for VoiceOver), and under it whom the description mentions that the choice leaves out.
    func activityPicker(_ label: Text, name: String) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            picker(
                label,
                name: name,
                selection: Binding(
                    get: { fields.chosen ?? "" }, set: { fields.eventSink(VisibilityEvent.ActivityChanged(visibility: $0)) }),
                options: fields.activityOptions.elements(as: String.self)
            )
            if let line = fields.unseenMentions { Text(line).font(.footnote).foregroundStyle(.secondary) }
        }
        .announcesUnseenMentions(fields)
    }

    /// A picker per category, each offering the activity's visibility or narrower.
    var categoryPickers: some View {
        let options = fields.categoryOptions.elements(as: String.self)
        return ForEach(categories, id: \.category) { category in
            picker(
                label(category.category),
                name: AppStrings.string(VisibilityTexts.shared.categoryName(fields: fields, category: category.category)),
                selection: Binding(
                    get: { category.visibility },
                    set: { fields.eventSink(VisibilityEvent.CategoryChanged(category: category.category, visibility: $0)) }),
                options: options
            )
        }
    }

    /// The followers note, if any category is shown to followers.
    var categoriesFollowersNote: (any AppText)? {
        categories.lazy.compactMap {
            VisibilityTexts.shared.followersNote(selected: $0.visibility, approvesFollowers: fields.approvesFollowers)
        }.first
    }

    @ViewBuilder func note(_ text: (any AppText)?) -> some View {
        if let text { Text(text) }
    }

    /// A category's name, with what it covers under it for the categories whose name doesn't say.
    private func label(_ category: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(VisibilityTexts.shared.categoryName(fields: fields, category: category))
            if let help = VisibilityTexts.shared.categoryHelp(category: category) {
                Text(help).font(.footnote).foregroundStyle(.secondary)
            }
        }
    }

    /// A menu of `options`, `Visibility` values each named as every picker names it, with the one chosen shown at the row's trailing
    /// edge (`AppPickerRow`). The presenter changes `selection` when told. `name` is what VoiceOver calls it.
    private func picker(_ label: some View, name: String, selection: Binding<String>, options: [String]) -> some View {
        AppPickerRow(
            name: name, selection: selection, options: options,
            // Empty while the athlete has yet to choose (`VisibilityFields.mustChoose`).
            optionLabel: {
                AppStrings.string($0.isEmpty ? VisibilityTexts.shared.choose : LabelText.shared.visibility(visibility: $0))
            }
        ) {
            label
        }
    }
}

/// The ink line under an activity's audience choices when another app keeps a public copy of the workout (feed/formy-adoption), with
/// More: never the error colour, no action. Nothing when there's no such copy.
struct KeptPublicNote: View {
    let fields: VisibilityFields

    var body: some View {
        if let text = VisibilityTexts.shared.keptPublic(fields: fields) {
            Explanation(text, style: .primary)
        }
    }
}
