import SwiftUI

// What the Create segment and Create dive site forms share, as the shared UI's `CreatePlaceParts` (`:app-common-ui`): their notices,
// their Name and Who sees it strips and their publish bar, saying what Kotlin's `CreatePlaceTexts` chooses.

/// A place a create form's drawing duplicates: its row's text and what opening it sends.
struct CreatePlaceDuplicate: Identifiable {
    let id: String
    let label: Text
    let open: () -> Void
}

/// A create form's notices above its strips: a failed check or publish, that today's allowance is used (`limit`, when it is), and the
/// places already there (`duplicates`, under `duplicatesHeader`), each opening its page.
struct CreatePlaceNotices: View {
    let error: UiError?
    let limit: LocalizedStringResource?
    let duplicatesHeader: LocalizedStringResource
    let duplicates: [CreatePlaceDuplicate]

    var body: some View {
        FormErrorSection(error)
        if let limit {
            Section {
                Text(limit).foregroundStyle(.secondary)
            }
        }
        if !duplicates.isEmpty {
            Section {
                ForEach(duplicates) { duplicate in
                    AppListRow(duplicate.label, icon: .location, opens: duplicate.open)
                }
            } header: {
                SectionHeader(Text(duplicatesHeader))
            }
        }
    }
}

/// A create form's Name strip: `title` over the name as typed, or "Not named yet", opening its field labelled `fieldLabel`.
struct CreatePlaceNameStrip: View {
    let isExpanded: Binding<Bool>
    let title: any AppText
    let fieldLabel: LocalizedStringResource
    let model: TextFieldModel
    let state: KotlinTextFieldState
    let disabled: Bool

    var body: some View {
        DisclosureGroup(isExpanded: isExpanded) {
            AppTextField(label: fieldLabel, model: model, state: state, layout: .row)
                .disabled(disabled)
        } label: {
            StripLabel(Text(title), summary: Text(CreatePlaceTexts.shared.nameSummary(name: model.text)))
        }
    }
}

/// A create form's Who sees it strip: `summary` under its title, opening `note`, what publishing makes public.
struct CreatePlaceVisibilityStrip: View {
    let isExpanded: Binding<Bool>
    let summary: any AppText
    let note: any AppText

    var body: some View {
        DisclosureGroup(isExpanded: isExpanded) {
            Text(note).font(.subheadline).foregroundStyle(.secondary)
        } label: {
            StripLabel(Text(CreatePlaceTexts.shared.visibilityTitle), summary: Text(summary))
        }
    }
}

/// A create form's publish bar: `title` over `line`, what publishing makes public or why it can't, and Publish, busy while `publishing`.
struct CreatePlacePublishBar: View {
    let title: any AppText
    let line: any AppText
    let enabled: Bool
    let publishing: Bool
    let inPane: Bool
    let publish: () -> Void

    var body: some View {
        SaveBar(
            title: Text(title), line: Text(line), saveLabel: CreatePlaceTexts.shared.publish(publishing: false), enabled: enabled,
            inPane: inPane, busy: publishing, save: publish)
    }
}
