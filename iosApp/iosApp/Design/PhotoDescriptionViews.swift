import SwiftUI

/// The ALT chip in a photo tile's lower-leading corner (feed/photo-descriptions), as the shared `PhotoAltChip`: "+ ALT" until the photo is
/// described, "ALT ✓" after, ink on a white scrim so it reads on any photo, with a 44-point touch area. VoiceOver reads it as "Add
/// description to photo 2" (or Edit); `open` shows the description sheet.
struct PhotoAltChip: View {
    let described: Bool
    let index: Int
    let open: () -> Void

    var body: some View {
        Button(action: open) {
            Text(chipText)
                .font(.caption2.bold())
                .foregroundStyle(.black)
                .padding(.horizontal, 6)
                .padding(.vertical, 2)
                .background(.white.opacity(0.85), in: Capsule())
                .padding(4)
                .frame(minWidth: 44, minHeight: 44, alignment: .bottomLeading)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Text(PhotoDescriptionTexts.shared.chipLabel(described: described, index: Int32(index))))
    }

    private var chipText: String {
        let chip = AppStrings.string(PhotoDescriptionTexts.shared.chip(described: described))
        return described ? chip + " ✓" : chip
    }
}

extension View {
    /// The ALT chip over a form's photo tile at `index` of `descriptions`, in the tile's lower-leading corner; none without descriptions.
    func photoAltChip(_ descriptions: PhotoDescriptions?, index: Int) -> some View {
        overlay(alignment: .bottomLeading) {
            if let descriptions {
                PhotoAltChip(described: descriptions.isDescribed(index: Int32(index)), index: index) {
                    descriptions.eventSink(PhotoDescriptionsEvent.Open(index: Int32(index)))
                }
            }
        }
    }

    /// The description sheet over a form while `descriptions` has a photo open (feed/photo-descriptions): the photo, drawn by `picture`,
    /// over the description field, Cancel and Done in its bar, Done held back past the limit. A swipe down cancels.
    func photoDescriptionSheet<Picture: View>(
        _ descriptions: PhotoDescriptions?, @ViewBuilder picture: @escaping (Int) -> Picture
    ) -> some View {
        sheet(
            isPresented: .shown(descriptions?.editing != nil) {
                descriptions?.eventSink(PhotoDescriptionsEvent.Cancel.shared)
            }
        ) {
            if let descriptions, let index = descriptions.editing {
                PhotoDescriptionSheet(descriptions: descriptions, index: Int(index)) { picture($0) }
            }
        }
    }
}

/// The sheet's content: its own bar (Cancel, "Describe photo", Done), the photo up to 240 points tall, and the field, focused, with its
/// count under it, red over the limit.
struct PhotoDescriptionSheet<Picture: View>: View {
    let descriptions: PhotoDescriptions
    let index: Int
    @ViewBuilder let picture: (Int) -> Picture
    @State private var model: TextFieldModel

    init(descriptions: PhotoDescriptions, index: Int, @ViewBuilder picture: @escaping (Int) -> Picture) {
        self.descriptions = descriptions
        self.index = index
        self.picture = picture
        _model = State(initialValue: TextFieldModel(descriptions.field))
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    picture(index)
                        .frame(maxWidth: .infinity, maxHeight: 240)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        .accessibilityHidden(true)
                }
                .listRowBackground(Color.clear)
                .listRowInsets(EdgeInsets())
                Section {
                    AppTextField(
                        label: PhotoDescriptionTexts.shared.fieldLabel, model: model, state: descriptions.field, layout: .multiline,
                        options: TextFieldOptions(focusesOnAppear: true),
                        hint: Text(PhotoDescriptionTexts.shared.fieldHint),
                        supportingText: AppStrings.string(PhotoDescriptionTexts.shared.count(descriptions: descriptions)),
                        isError: !descriptions.canSave
                    )
                }
            }
            .navigationTitle(Text(PhotoDescriptionTexts.shared.sheetTitle))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(.actionCancel) { descriptions.eventSink(PhotoDescriptionsEvent.Cancel.shared) }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(.actionDone) { descriptions.eventSink(PhotoDescriptionsEvent.Done.shared) }
                        .disabled(!descriptions.canSave)
                }
            }
        }
        .presentationDetents([.medium, .large])
    }
}

/// The reminder that photos about to be posted have no description (feed/photo-descriptions), as the shared `PhotoReminderNote`: while
/// `descriptions` says to remind, its count with Describe (the first photo with none) and Don't remind me. An ink note, not an error.
struct PhotoReminderNote: View {
    let descriptions: PhotoDescriptions

    var body: some View {
        if descriptions.remind {
            VStack(alignment: .leading, spacing: 8) {
                Text(PhotoDescriptionTexts.shared.reminder(descriptions: descriptions))
                    .font(.subheadline)
                HStack(spacing: 16) {
                    Spacer()
                    Button {
                        descriptions.eventSink(PhotoDescriptionsEvent.DismissReminder.shared)
                    } label: {
                        Text(PhotoDescriptionTexts.shared.dontRemind)
                    }
                    if let describe = descriptions.describeFirst {
                        Button {
                            descriptions.eventSink(describe)
                        } label: {
                            Text(PhotoDescriptionTexts.shared.describe)
                        }
                    }
                }
                .font(.subheadline)
            }
            .padding(12)
            .appCardBackground()
        }
    }
}
