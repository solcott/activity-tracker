import SwiftUI

/// A form's field of several lines that takes `mentions` (feed/mentions), with the line about someone mentioned who can't read the text
/// under it. The list an @ opens lies over the form's foot (`formFoot`), and the line being written stays above it.
struct MentionField: View {
    let label: Text
    let model: TextFieldModel
    let state: KotlinTextFieldState
    let mentions: MentionPickerState
    var hint: Text?
    var supportingText: String?
    var isError = false

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            AppTextField(
                label: label, model: model, state: state, layout: .multiline, options: TextFieldOptions(reportsCursor: true), hint: hint,
                supportingText: supportingText, isError: isError)
            if let unseen = mentions.unseen { UnseenLine(text: unseen) }
        }
    }
}

/// Who mentioned in a text won't see it (feed/mentions), in secondary ink: it's worth knowing, and nothing is wrong.
struct UnseenLine: View {
    let text: any AppText

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 6) {
            Image(AppIcon.hide).accessibilityHidden(true)
            Text(text)
        }
        .font(.footnote)
        .foregroundStyle(.secondary)
        .accessibilityElement(children: .combine)
    }
}

extension View {
    /// Reads out whom an activity's description mentions that the audience chosen leaves out (feed/activity-visibility), as a choice brings
    /// the line and while it's `shown`. On the row that is always there, so the first time is heard too.
    func announcesUnseenMentions(_ fields: VisibilityFields, shown: Bool = true) -> some View {
        onChange(of: fields.unseenMentions.map(AppStrings.string)) { _, said in
            if shown, let said { AccessibilityNotification.Announcement(said).post() }
        }
    }
}
