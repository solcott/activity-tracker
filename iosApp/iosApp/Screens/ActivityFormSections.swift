import PhotosUI
import SwiftUI
import UIKit

/// What the activity's feed card shows (feed/feed-cards), as the shared form's picker, a row in the Title strip: automatic, or each
/// preview the activity has something for, Kotlin's `CardPreviewField`, with what it does under it.
struct CardPreviewRow: View {
    let field: CardPreviewField
    let send: (any DetailsEvent) -> Void

    var body: some View {
        let options = field.options.elements(as: CardPreviewOption.self)
        VStack(alignment: .leading, spacing: 4) {
            AppPickerRow(
                String(localized: .cardPreviewTitle),
                selection: Binding(get: { Int(field.chosenIndex) }, set: { send(field.choose(index: Int32($0))) }),
                options: Array(options.indices),
                optionLabel: { options.indices.contains($0) ? AppStrings.string(options[$0].label) : "" })
            Text(.cardPreviewHelp).font(.footnote).foregroundStyle(.secondary)
        }
    }
}

/// An activity's title in a form's row, on every form that writes one (the shared `ActivityTitleField`), with its counter under it once
/// it nears its limit, red past it. The counter follows the text the field holds, ahead of the state, so it changes as each letter is
/// typed; Save follows the state's own rule (`textsFit`). No rule refuses typing, so a title already too long can still be shortened.
struct ActivityTitleField: View {
    let label: LocalizedStringResource
    let model: TextFieldModel
    let state: KotlinTextFieldState
    var hint: Text?

    var body: some View {
        AppTextField(
            label: label, model: model, state: state, layout: .row, hint: hint,
            supportingText: ActivityTextLimits.shared.titleCounter(text: model.text).map { AppStrings.string($0) },
            isError: !ActivityTextLimits.shared.titleFits(text: model.text))
    }
}

/// The form's photos as a section of their own (Save after a recording, Manual, a single import), headed with their count: the tiles
/// (`ActivityPhotoTiles`), and a note while picked photos are being prepared.
struct ActivityPhotosSection: View {
    let fields: ActivityDetailsFields
    var enabled = true
    @State private var preparing = false

    var body: some View {
        Section {
            ActivityPhotoTiles(fields: fields, enabled: enabled, preparing: $preparing)
        } header: {
            HStack {
                Text(.detailsPhotosHeading)
                Spacer()
                Text(DetailsFormTexts.shared.photosCount(fields: fields))
            }
        } footer: {
            if preparing { Text(.detailsPreparingPhotos) }
        }
    }
}

/// The form's photo tiles: a tile each, the saved ones from their URLs and the picked ones from their bytes, with Remove on each, and a
/// tile to pick more from the library while the activity can hold them. Picked photos go through the photo compression (`PhotoPick`)
/// and are sent together, as the shared form sends them; `preparing` is true meanwhile.
struct ActivityPhotoTiles: View {
    let fields: ActivityDetailsFields
    var enabled = true
    @Binding var preparing: Bool
    @State private var picked: [PhotosPickerItem] = []

    private static let tile: CGFloat = 88

    var body: some View {
        let media = fields.media.elements(as: (any EditMedia).self)
        LazyVGrid(columns: [GridItem(.adaptive(minimum: Self.tile), spacing: 8)], alignment: .leading, spacing: 8) {
            ForEach(media.indices, id: \.self) { index in
                PhotoTile(media: media[index], index: index, count: media.count) {
                    fields.eventSink(DetailsEvent.RemoveMedia(index: Int32(index)))
                }
                .photoAltChip(fields.descriptions, index: index)
                .disabled(!enabled)
            }
            if fields.canAddMedia {
                PhotosPicker(
                    selection: $picked, maxSelectionCount: max(Int(fields.photosLeft), 1), matching: .images,
                    preferredItemEncoding: .current
                ) { [tile = AddPhotoTile(size: Self.tile, preparing: preparing)] in
                    tile
                }
                .buttonStyle(.plain)
                .disabled(!enabled || preparing)
            }
        }
        .padding(.vertical, 4)
        .photosPicked($picked, preparing: $preparing) { fields.eventSink(DetailsEvent.PhotosPicked(photos: $0)) }
        .photoDescriptionSheet(fields.descriptions) { index in
            if index < media.count { PhotoPicture(media: media[index], size: 240) }
        }
    }
}

/// One of the form's photos with its Remove button, named to VoiceOver by its description, else by its place ("Photo 2 of 3").
private struct PhotoTile: View {
    let media: any EditMedia
    let index: Int
    let count: Int
    let remove: () -> Void

    var body: some View {
        RemovablePhotoTile(
            size: 88, label: Text(PhotoLabels.shared.of(alt: media.alt, index: Int32(index), count: Int32(count), subject: nil)),
            removeLabel: removePhotoLabel(count > 1 ? index + 1 : nil), remove: remove
        ) {
            PhotoPicture(media: media, size: 88)
        }
    }
}

/// A photo's Remove label: numbered among several ("Remove photo 2"), as the shared form's.
func removePhotoLabel(_ number: Int?) -> Text {
    number.map { Text(.detailsRemovePhotoNumbered(String($0))) } ?? Text(.detailsRemovePhoto)
}

/// One of the form's photos at `size`: a saved one from its URL, a picked one from its bytes, a grey square while either loads.
struct PhotoPicture: View {
    let media: any EditMedia
    let size: CGFloat

    var body: some View {
        PhotoThumbnail(
            picked: (media as? EditMedia.Picked)?.photo.bytes, url: ((media as? EditMedia.Existing)?.item as? MediaPhoto)?.url,
            size: size, shape: Rectangle()
        ) { placeholder }
    }

    private var placeholder: some View {
        Rectangle().fill(Color(.tertiarySystemFill))
    }
}

/// The form's gear (gear/activity-gear): a row naming the items chosen, which opens a sheet of the athlete's items to tick. What it says
/// is Kotlin's (`GearFieldTexts`), shared with the Compose picker.
struct GearFieldRow: View {
    let field: GearField
    var enabled = true
    @State private var choosing = false

    var body: some View {
        AppListRow(Text(.gearFieldTitle), summary: Text(GearFieldTexts.shared.summary(field: field)), opens: { choosing = true })
            .disabled(!enabled)
            .sheet(isPresented: $choosing) {
                GearFieldSheet(field: field)
            }
    }
}

/// The athlete's items, each ticked when the activity lists it, with its kind and who may see it; Add collection and Remove all over
/// them. A tap ticks or unticks at once, as the shared sheet does, so Done only closes it.
struct GearFieldSheet: View {
    let field: GearField
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        let options = field.options.elements(as: GearOption.self)
        NavigationStack {
            List {
                if options.isEmpty {
                    Text(.gearFieldEmpty).foregroundStyle(.secondary)
                } else {
                    Section {
                        ForEach(options, id: \.uri.value) { option in
                            row(option)
                        }
                    } footer: {
                        if let notAdded = GearFieldTexts.shared.notAdded(field: field) {
                            ErrorMessage(notAdded, layout: .row, font: .footnote)
                        }
                    }
                }
            }
            .navigationTitle(Text(.gearFieldChoose))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .confirmationAction) { Button(.actionDone) { dismiss() } }
                if !options.isEmpty {
                    ToolbarItemGroup(placement: .bottomBar) {
                        collectionMenu
                        Spacer()
                        if field.offersClear {
                            Button(.gearFieldClear) { field.eventSink(GearFieldEvent.Clear.shared) }
                        }
                    }
                }
            }
        }
    }

    /// Add collection: each of the athlete's collections, adding its items. None when they have no collection.
    @ViewBuilder private var collectionMenu: some View {
        let collections = field.collections.elements(as: GearCollectionOption.self)
        if !collections.isEmpty {
            Menu {
                ForEach(collections, id: \.rkey) { collection in
                    Button(AppStrings.string(GearFieldTexts.shared.collection(collection: collection))) {
                        field.eventSink(GearFieldEvent.AddCollection(rkey: collection.rkey))
                    }
                }
            } label: {
                Text(.gearFieldAddCollection)
            }
        }
    }

    private func row(_ option: GearOption) -> some View {
        let chosen = field.isSelected(option: option)
        return AppCheckRow(checked: chosen, spacing: 12) {
            field.eventSink(GearFieldEvent.Toggle(uri: option.uri))
        } label: {
            VStack(alignment: .leading, spacing: 2) {
                Text(verbatim: option.name).foregroundStyle(.primary)
                Text(GearFieldTexts.shared.line(option: option)).font(.footnote).foregroundStyle(.secondary)
            }
        }
    }
}

/// The form's activity type (record/activity-type-picker): a row with the chosen type and its icon, which opens a searchable sheet of
/// every type, and under it the chosen sport's generic form and sub-sports to choose from (`SportTypeGroups.subSportChoices`).
struct ActivityTypeRow: View {
    let field: ActivityTypeField
    var enabled = true
    /// Leaves out types that can't use GPS, for recording, as the shared picker does.
    var outdoorOnly = false
    @State private var choosing = false

    var body: some View {
        let selected = field.selected
        let choices = SportTypeGroups.shared.subSportChoices(selected: selected, outdoorOnly: outdoorOnly).elements(
            as: KotlinActivityType.self)
        Button {
            choosing = true
        } label: {
            HStack(spacing: 12) {
                Text(.sportPickerLabel).foregroundStyle(.primary).frame(maxWidth: .infinity, alignment: .leading)
                SportIcon(selected).foregroundStyle(.tint)
                Text(LabelText.shared.activityType(type: selected)).foregroundStyle(.secondary).lineLimit(1).fixedSize()
                Image(.dropDown).font(.footnote).foregroundStyle(.tertiary)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .accessibilityValue(Text(LabelText.shared.activityType(type: selected)))
        .sheet(isPresented: $choosing) {
            ActivityTypeSheet(field: field, outdoorOnly: outdoorOnly)
        }
        if !choices.isEmpty {
            FlowRow {
                ChipChoices(
                    items: choices, id: \.key, isChosen: { $0.key == selected.key },
                    choose: { field.eventSink(ActivityTypeEvent.Select(type: $0)) }
                ) {
                    Text(LabelText.shared.activityType(type: $0))
                }
            }
            .disabled(!enabled)
            .padding(.vertical, 4)
        }
    }
}

/// Every type to choose one from: a search field, the quick types while nothing is typed, then each category, a sport with sub-sports
/// under it collapsed until disclosed, the athlete's most tracked first (`ActivityTypeField.groups`, the shared rule). While something is
/// typed it lists every match, expanded. The categories fold to a row each under All types, the chosen type's open. A collapsed sport
/// whose sub-sport is chosen names it under its label. Choosing closes the sheet.
struct ActivityTypeSheet: View {
    let field: ActivityTypeField
    /// Leaves out types that can't use GPS, quick types included, for recording.
    var outdoorOnly = false
    private let query: String
    private let expanded: Set<String>
    @Environment(\.dismiss) private var dismiss

    /// `query` starts the search typed and `expanded` the sports disclosed (by their token), for a preview or snapshot.
    init(field: ActivityTypeField, outdoorOnly: Bool = false, query: String = "", expanded: Set<String> = []) {
        self.field = field
        self.outdoorOnly = outdoorOnly
        self.query = query
        self.expanded = expanded
    }

    var body: some View {
        SportTypeSearchList(
            title: Text(.sportPickerLabel), foldedTitle: Text(.sportPickerAllTypes),
            quickTypes: field.offeredQuickTypes(outdoorOnly: outdoorOnly),
            openCategories: field.groups(query: "", source: CatalogText.shared, outdoorOnly: outdoorOnly).elements(as: SportTypeGroup.self)
                .map(\.category).filter { field.startsOpen(category: $0, outdoorOnly: outdoorOnly) },
            query: query, expanded: expanded,
            groups: { field.groups(query: $0, source: CatalogText.shared, outdoorOnly: outdoorOnly).elements(as: SportTypeGroup.self) }
        ) { type in
            choice(type)
        } header: { group, _ in
            Text(group.label)
        } row: { type, collapsed in
            choice(type, hidden: collapsed.first { $0.key == field.selected.key })
        } toolbar: {
            ToolbarItem(placement: .cancellationAction) { Button(.actionCancel) { dismiss() } }
        }
    }

    /// A type to choose, ticked while chosen; `hidden` is the chosen type when a collapsed sport holds it, named under its label.
    private func choice(_ type: KotlinActivityType, hidden: KotlinActivityType? = nil) -> some View {
        AppCheckRow(checked: type.key == field.selected.key, spacing: 12) {
            field.eventSink(ActivityTypeEvent.Select(type: type))
            dismiss()
        } label: {
            SportTypeLabel(type: type, hidden: hidden)
        }
    }
}

#if DEBUG
    #Preview("Gear sheet") {
        if let state = Samples.manualActivityVariants["full"] {
            GearFieldSheet(field: state.gear)
        }
    }

    #Preview("Type sheet") {
        if let state = Samples.manualActivityVariants["full"] {
            ActivityTypeSheet(field: state.type)
        }
    }

    #Preview("Type sheet, searching") {
        if let state = Samples.manualActivityVariants["full"] {
            ActivityTypeSheet(field: state.type, query: "gravel")
        }
    }
#endif
