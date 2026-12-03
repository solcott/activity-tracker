import PhotosUI
import SwiftUI

/// The gear form (ui/settings-layout, gear-redesign), drawn from the states `EditGearPresenter` publishes, in four headed sections of
/// strips folded to one line: About it (Type with its icon, Name and notes, Brand, model and weight, Photo), Its usage (Sports and Use by
/// default for, each opening its sheet, and Before tracking), Who sees it (the item's audience and its collections) and, for a saved
/// item, Its life (what it is mounted on, Retire, waiting while anything is unsaved, and Delete). Save sits in `SaveBar`, naming what
/// changed, at the bottom; Cancel leads the bar, since leaving asks first when something changed (the stack's own back would leave
/// without asking). What it says, limits and offers is Kotlin's (`EditGearState`'s getters, `EditGearTexts`, `EditGearLimits`,
/// `SportTypeGroups`), shared with the Compose form. It opens full width over Settings.
struct EditGearView: View {
    let state: EditGearState

    @State private var name: TextFieldModel
    @State private var brand: TextFieldModel
    @State private var model: TextFieldModel
    @State private var weight: TextFieldModel
    @State private var startingDistance: TextFieldModel
    @State private var startingTime: TextFieldModel
    @State private var notes: TextFieldModel
    @State private var choosing: TypeChoice?
    @State private var photoItem: PhotosPickerItem?
    @State private var open: String?
    @Environment(\.stats) private var stats

    private static let typeStrip = "type"
    private static let nameStrip = "name"
    private static let makerStrip = "maker"
    private static let photoStrip = "photo"
    private static let startingStrip = "starting"
    private static let audienceStrip = "audience"
    private static let collectionsStrip = "collections"

    init(state: EditGearState) {
        self.state = state
        let limits = EditGearLimits.shared
        _name = State(initialValue: TextFieldModel(state.name, rules: TextFieldRules(maxLength: Int(limits.name))))
        _brand = State(initialValue: TextFieldModel(state.brand, rules: TextFieldRules(maxLength: Int(limits.brand))))
        _model = State(initialValue: TextFieldModel(state.model, rules: TextFieldRules(maxLength: Int(limits.brand))))
        _weight = State(
            initialValue: TextFieldModel(state.weight, rules: TextFieldRules(digitsOnly: true, maxLength: Int(limits.weightDigits))))
        _startingDistance = State(
            initialValue: TextFieldModel(state.startingDistance, rules: TextFieldRules(maxLength: Int(limits.starting))))
        _startingTime = State(initialValue: TextFieldModel(state.startingTime, rules: TextFieldRules(maxLength: Int(limits.starting))))
        _notes = State(initialValue: TextFieldModel(state.notes, rules: TextFieldRules(maxLength: Int(limits.notes))))
        _open = State(initialValue: state.opensName ? Self.nameStrip : nil)
    }

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadGear, retry: { send(EditGearEvent.Retry.shared) }) {
            form
                .safeAreaInset(edge: .bottom, spacing: 0) {
                    if state.showsSave {
                        SaveBar(
                            title: Text(state.changesTitle), line: Text(state.changesLine),
                            saveLabel: LabelText.shared.save(saving: state.saving), enabled: state.canSave
                        ) {
                            send(EditGearEvent.Save.shared)
                        }
                    }
                }
        }
        .pageTitle(Text(state.title), canGoBack: false)
        .appToolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button(.actionCancel) { send(EditGearEvent.Back.shared) }
            }
        }
        .onChange(of: state.nameMissing) { _, missing in
            if missing { open = Self.nameStrip }
        }
        .alert(
            Text(.editDiscardTitle),
            isPresented: .shown(state.confirmDiscard) { send(EditGearEvent.KeepEditing.shared) }
        ) {
            Button(.editDiscard, role: .destructive) { send(EditGearEvent.Discard.shared) }
            Button(.actionCancel, role: .cancel) {}
        } message: {
            Text(.editDiscardMessage)
        }
        .alert(
            Text(.gearDeleteTitle),
            isPresented: .shown(state.confirmingDelete) { send(EditGearEvent.DismissDelete.shared) }
        ) {
            if state.canRetire && !state.isRetired {
                Button(.gearRetire) { send(EditGearEvent.Retire.shared) }
            }
            Button(.gearDelete, role: .destructive) { send(EditGearEvent.ConfirmDelete.shared) }
            Button(.actionCancel, role: .cancel) {}
        } message: {
            Text(.gearDeleteMessage)
        }
        .sheet(item: $choosing) { choice in
            TypeChoiceSheet(choice: choice, state: state)
        }
        .photoPicked($photoItem, with: PhotoPick.app) { send(EditGearEvent.PhotoPicked(photo: $0)) }
    }

    private var form: some View {
        Form {
            // Why the save failed, at the top where it is seen.
            FormErrorSection(state.error)
            about
            usage
            audience
            if state.showsManagement { life }
            if state.saving {
                FormProgressSection()
            }
        }
        .stripMotion(open)
        .disabled(!state.enabled)
    }

    /// About it: Type (and kind), Name and notes, Brand, model and weight, and Photo.
    private var about: some View {
        Section {
            DisclosureGroup(isExpanded: binding(Self.typeStrip)) {
                ChoiceList(
                    Text(.gearType),
                    options: state.types.elements(as: String.self).map {
                        ChoiceOption(key: $0, title: GearTexts.shared.type(type: $0), line: nil, unavailable: nil)
                    },
                    selected: state.type
                ) { send(EditGearEvent.TypeChanged(type: $0)) }
                if state.showsKind {
                    let options = state.kindOptions.elements(as: GearKindOption.self)
                    ChoiceList(
                        Text(.gearKind),
                        options: options.map { ChoiceOption(key: $0.kind ?? "", title: $0.label, line: nil, unavailable: nil) },
                        selected: state.kind ?? ""
                    ) { send(EditGearEvent.KindChanged(kind: $0.isEmpty ? nil : $0)) }
                }
            } label: {
                StripLabel(Text(.gearType), summary: Text(state.typeSummary)) {
                    GearTile(type: state.type, photoUrl: nil, size: 28)
                }
            }
            DisclosureGroup(isExpanded: binding(Self.nameStrip)) {
                AppTextField(
                    label: .gearName, model: name, state: state.name, layout: .row,
                    supportingText: state.nameMissing ? String(localized: .gearNameRequired) : nil, isError: state.nameMissing)
                AppTextField(label: .gearNotes, model: notes, state: state.notes, layout: .multiline)
            } label: {
                StripLabel(Text(.gearChangeName), summary: Text(EditGearTexts.shared.nameSummary(name: name.text, notes: notes.text)))
            }
            DisclosureGroup(isExpanded: binding(Self.makerStrip)) {
                AppTextField(label: .gearBrand, model: brand, state: state.brand, layout: .row)
                AppTextField(label: .gearModel, model: model, state: state.model, layout: .row)
                AppTextField(
                    label: .gearWeight, model: weight, state: state.weight, layout: .row,
                    options: TextFieldOptions(keyboard: .numberPad))
            } label: {
                StripLabel(
                    Text(.gearChangeMaker),
                    summary: Text(
                        EditGearTexts.shared.makerSummary(
                            brand: brand.text, model: model.text, weightGrams: weight.text, units: stats.units)))
            }
            DisclosureGroup(isExpanded: binding(Self.photoStrip)) {
                photo
            } label: {
                StripLabel(Text(.gearPhoto), summary: Text(state.photoSummary)) {
                    if state.photo != nil {
                        GearPhotoView(photo: state.photo, size: 28)
                    }
                }
            }
        } header: {
            SectionHeader(Text(EditGearTexts.shared.aboutTitle))
        }
    }

    /// Its usage: Sports and Use by default for, each opening its sheet, and Before tracking.
    private var usage: some View {
        Section {
            AppListRow(Text(.gearSports), summary: Text(state.sportsLabel), opens: { choosing = .sports })
            AppListRow(Text(.gearDefaultFor), summary: Text(state.defaultForLabel), opens: { choosing = .defaultFor })
            DisclosureGroup(isExpanded: binding(Self.startingStrip)) {
                Text(.gearStartingHelp).font(.footnote).foregroundStyle(.secondary)
                acquired
                AppTextField(
                    label: state.startingDistanceLabel, model: startingDistance, state: state.startingDistance, layout: .row,
                    options: TextFieldOptions(keyboard: .decimalPad))
                AppTextField(
                    label: .gearStartingTime, model: startingTime, state: state.startingTime, layout: .row,
                    options: TextFieldOptions(keyboard: .decimalPad))
            } label: {
                StripLabel(
                    Text(.gearChangeStarting),
                    summary: Text(
                        EditGearTexts.shared.startingSummary(
                            distance: startingDistance.text, hours: startingTime.text, acquiredOn: state.acquiredOn, units: stats.units)))
            }
        } header: {
            SectionHeader(Text(EditGearTexts.shared.usageTitle))
        }
    }

    /// Who sees it: the item's audience as choices with the Followers note, then its collections ticked in place.
    private var audience: some View {
        Section {
            DisclosureGroup(isExpanded: binding(Self.audienceStrip)) {
                Text(.gearVisibilityHelp).font(.footnote).foregroundStyle(.secondary)
                ChoiceList(
                    Text(.gearEditItem),
                    options: VisibilityTexts.shared.options(approvesFollowers: state.approvesFollowers, cap: nil, cappedReason: nil),
                    selected: state.visibility
                ) { send(EditGearEvent.VisibilityChanged(visibility: $0)) }
                if let note = state.followersNote {
                    Text(note).font(.footnote).foregroundStyle(.secondary)
                }
            } label: {
                StripLabel(Text(.gearEditItem), summary: nil) {
                    AudienceMark(
                        audience: VisibilityTexts.shared.mark(visibility: state.visibility),
                        description: VisibilityTexts.shared.markDescription(visibility: state.visibility),
                        icon: VisibilityTexts.shared.markIcon(visibility: state.visibility))
                }
            }
            let choices = state.collections.elements(as: GearCollectionChoice.self)
            if !choices.isEmpty {
                DisclosureGroup(isExpanded: binding(Self.collectionsStrip)) {
                    ForEach(choices, id: \.rkey) { choice in
                        AppCheckRow(checked: choice.member) {
                            send(EditGearEvent.ToggleCollection(rkey: choice.rkey))
                        } label: {
                            Text(verbatim: choice.name)
                        }
                    }
                    Text(.gearCollectionsPrivate).font(.footnote).foregroundStyle(.secondary)
                } label: {
                    StripLabel(Text(.gearCollections), summary: Text(state.collectionsSummary))
                }
            }
        } header: {
            SectionHeader(Text(EditGearTexts.shared.audienceTitle))
        }
    }

    /// The day the athlete got the item, from a calendar of past days in a popover, and clearing it.
    private var acquired: some View {
        OptionalDayRow(
            label: .gearAcquired, shown: state.acquiredOn.map { EditGearTexts.shared.date(date: $0) }, day: state.acquiredOn,
            chooseLabel: .gearAcquiredChoose, clearLabel: .gearAcquiredClear,
            pick: { send(EditGearEvent.AcquiredChanged(date: $0)) },
            clear: { send(EditGearEvent.AcquiredChanged(date: nil)) })
    }

    /// The photo as it is now, picked from the library, changed or removed.
    private var photo: some View {
        HStack(spacing: 16) {
            GearPhotoView(photo: state.photo)
            VStack(alignment: .leading, spacing: 8) {
                PhotosPicker(selection: $photoItem, matching: .images, preferredItemEncoding: .current) {
                    Text(state.photoAction)
                }
                if state.photo != nil {
                    Button(.gearPhotoRemove, role: .destructive) { send(EditGearEvent.RemovePhoto.shared) }
                }
            }
            .buttonStyle(.borderless)
        }
    }

    /// Its life: what it is mounted on, when it was retired, Retire or Put back in use (waiting while anything is unsaved) and Delete.
    private var life: some View {
        Section {
            if let mounted = state.mountedOnLabel {
                AppListRow(Text(mounted), opens: { send(EditGearEvent.OpenMountedOn.shared) })
            }
            if let retired = state.retiredOnLabel {
                Text(retired)
            }
            HStack(spacing: 12) {
                AppSecondaryButton(state.isRetired ? .gearUnretire : .gearRetire) {
                    send(state.isRetired ? EditGearEvent.Unretire.shared : EditGearEvent.Retire.shared)
                }
                .disabled(!state.canRetire)
                AppDestructiveButton(.gearDelete) { send(EditGearEvent.Delete.shared) }
            }
            .buttonStyle(.borderless)
        } header: {
            SectionHeader(Text(EditGearTexts.shared.lifeTitle))
        } footer: {
            if let note = state.retireNote {
                Text(note)
            }
        }
    }

    /// Whether `strip` is the one open strip.
    private func binding(_ strip: String) -> Binding<Bool> {
        Binding(get: { open == strip }, set: { open = $0 ? strip : nil })
    }

    private func send(_ event: any EditGearEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Gear form") {
        SamplePages(Samples.editGear) { state in NavigationStack { EditGearView(state: state) } }
    }

    #Preview("Gear form, beyond loading") {
        SamplePages(Samples.editGearVariants) { state in NavigationStack { EditGearView(state: state) } }
    }
#endif
