import PhotosUI
import SwiftUI

/// Edit profile (profile/private-details), drawn from the states `EditProfilePresenter` publishes and laid out like the profile it edits:
/// the photo beside the name, then the name, bio and sports; each detail group folded to a row saying what it holds and who may see it,
/// opening in place to edit both; then Approve followers. What it says, counts, offers and allows is Kotlin's (`EditProfileState`'s
/// getters, `EditProfileTexts`, `GenderChoices`, `CountrySearch`), shared with the Compose form. Save is in a bottom `SaveBar` naming what
/// changed, leaving with changes asks first (`unsavedEditor`), and a failed save or the need to sign in again shows at the top. It is
/// pushed over the athlete's own profile.
struct EditProfileView: View {
    let state: EditProfileState

    @State private var displayName: TextFieldModel
    @State private var bio: TextFieldModel
    @State private var locality: TextFieldModel
    @State private var region: TextFieldModel
    @State private var gender: TextFieldModel
    @State private var weight: TextFieldModel
    @State private var height: TextFieldModel
    @State private var heightInches: TextFieldModel
    /// Self-describe was chosen and no known gender since, so its field stays while it is empty.
    @State private var choseSelfDescribe = false
    @State private var choosingCountry = false
    @State private var choosingSports = false
    @State private var photoItem: PhotosPickerItem?
    @State private var countries = CountryNames()
    /// The one detail group opened, or none; a group whose fields don't hold valid values stays open too.
    @State private var openGroup: DetailGroup?

    init(state: EditProfileState) {
        self.state = state
        // No rule refuses text past a limit: as on the shared form, the counter turns red and Save waits, so a saved value that is
        // already too long can still be shortened.
        _displayName = State(initialValue: TextFieldModel(state.displayName))
        _bio = State(initialValue: TextFieldModel(state.bio))
        _locality = State(initialValue: TextFieldModel(state.locality))
        _region = State(initialValue: TextFieldModel(state.region))
        _gender = State(initialValue: TextFieldModel(state.gender))
        _weight = State(initialValue: TextFieldModel(state.weight))
        _height = State(initialValue: TextFieldModel(state.height))
        _heightInches = State(initialValue: TextFieldModel(state.heightInches))
    }

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadProfile, retry: { send(EditProfileEvent.Retry.shared) }) {
            // Read here so typing, which changes no Kotlin state SwiftUI sees, redraws the bar's lines and whether Save can be used. A view
            // builder takes no `_ = typed`.
            // swiftlint:disable:next redundant_discardable_let
            let _ = typed
            form.saveBar(changes: state, mentions: state.mentions) { send(EditProfileEvent.Save.shared) }
        }
        .unsavedEditor(title: Text(.editProfileTitle), form: state)
        .sheet(isPresented: $choosingCountry) {
            CountrySheet(countries: countries, chosen: state.country) { send(EditProfileEvent.CountryChanged(value: $0)) }
        }
        .sheet(isPresented: $choosingSports) {
            ProfileSportsSheet(state: state)
        }
        .photoPicked($photoItem, with: AvatarPick.avatar) { send(EditProfileEvent.AvatarPicked(jpeg: $0)) }
    }

    /// Every field's text as typed, so a view reading it redraws on each keystroke.
    private var typed: [String] {
        [displayName, bio, locality, region, gender, weight, height, heightInches].map(\.text)
    }

    private var form: some View {
        _ = typed
        return Form {
            // Why the save failed, or that the session must sign in again, at the top where it is seen.
            if let notice = state.signInAgainNotice {
                Section {
                    SignInAgainNoticeRow(notice: notice, alignment: .leading) { send(EditProfileEvent.SignInAgain.shared) }
                }
            }
            // A save made earlier returns at once; until it's sent, say so.
            SaveWaitingSection(waiting: state.saveWaiting, text: EditProfileTexts.shared.saveWaiting)
            Section {
                identity
                AppTextField(
                    label: .editProfileDisplayName, model: displayName, state: state.displayName, layout: .row,
                    options: TextFieldOptions(capitalization: .words),
                    supportingText: state.displayNameCounterShown || !state.displayNameValid
                        ? AppStrings.string(state.displayNameCounter) : nil,
                    // A reserved name only warns (identity/reserved-names): Save stays enabled.
                    warning: state.nameWarning.map { AppStrings.string($0) },
                    isError: !state.displayNameValid)
                MentionField(
                    label: Text(.editProfileDescription), model: bio, state: state.bio, mentions: state.mentions,
                    supportingText: state.descriptionCounterShown || !state.descriptionValid
                        ? AppStrings.string(state.descriptionCounter) : nil,
                    isError: !state.descriptionValid)
                sports
            } footer: {
                Text(EditProfileTexts.shared.sportsHint)
            }
            Section {
                ForEach(DetailGroups.edited, id: \.self) { group in
                    strip(group)
                }
            } header: {
                SectionHeader(.editProfileDetailsHeading, help: EditProfileTexts.shared.detailsHelp)
            }
            Section {
                Toggle(
                    isOn: Binding(
                        get: { state.approveFollowers }, set: { send(EditProfileEvent.ApproveFollowersChanged(approve: $0)) })
                ) {
                    Text(.editProfileApproveFollowers)
                }
                .tint(.accentColor)
                .disabled(state.saving)
            } footer: {
                Text(.editProfileApproveFollowersHelp)
            }
        }
        .disabled(!state.loaded)
    }

    /// The photo at the profile's size with a pencil badge, beside the name as the profile will show it. A tap picks a photo, or, when
    /// there is one, offers changing or removing it.
    private var identity: some View {
        HStack(spacing: 16) {
            Group {
                if state.avatar == nil {
                    PhotosPicker(selection: $photoItem, matching: .images, preferredItemEncoding: .compatible) { [badgedPhoto] in
                        badgedPhoto
                    }
                    .accessibilityLabel(Text(.editProfilePhotoChange))
                } else {
                    Menu {
                        PhotosPicker(selection: $photoItem, matching: .images, preferredItemEncoding: .compatible) {
                            Text(.editProfilePhotoChange)
                        }
                        Button(.editProfilePhotoRemove, role: .destructive) { send(EditProfileEvent.RemoveAvatar.shared) }
                    } label: {
                        badgedPhoto
                    }
                    .accessibilityLabel(Text(EditProfileTexts.shared.photoEdit))
                }
            }
            .buttonStyle(.borderless)
            let name = displayName.text.trimmingCharacters(in: .whitespaces)
            Group {
                if name.isEmpty {
                    Text(.editProfileDisplayName).foregroundStyle(.secondary)
                } else {
                    Text(verbatim: name)
                }
            }
            .font(.title2.weight(.semibold))
            .lineLimit(2)
            .accessibilityHidden(true)
        }
        .padding(.vertical, 4)
    }

    private var badgedPhoto: BadgedProfilePhoto { BadgedProfilePhoto(avatar: state.avatar, name: displayName.text) }

    /// The sports as the profile lists them, a capsule each, then Add; any opens the sports sheet.
    private var sports: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(EditProfileTexts.shared.sportsLabel)
            FlowRow(spacing: 8, lineSpacing: 8) {
                ForEach(Array(EditProfileTexts.shared.sportPills(state: state).enumerated()), id: \.offset) { _, sport in
                    Button {
                        choosingSports = true
                    } label: {
                        SportCapsule {
                            SportIcon(sport.type, size: 18).foregroundStyle(.secondary)
                            Text(sport.label).foregroundStyle(.primary)
                        }
                    }
                }
                AddSportCapsule(EditProfileTexts.shared.sportsAdd) { choosingSports = true }
            }
            .buttonStyle(.borderless)
        }
        .padding(.vertical, 4)
    }

    /// One detail group folded to a row: its name over what it holds, and who may see it as the profile marks it.
    /// Open, its fields follow, then who may see all of them and the Followers note. An invalid group stays open, since Save waits on it.
    private func strip(_ group: DetailGroup) -> some View {
        DisclosureGroup(
            isExpanded: Binding(
                get: { openGroup == group || !state.groupValid(group: group) },
                set: { openGroup = $0 ? group : (openGroup == group ? nil : openGroup) })
        ) {
            stripFields(group)
            AppPickerRow(
                name: String(localized: .visibilityLabel),
                selection: Binding(
                    get: { state.visibilityOf(group: group) },
                    set: { send(EditProfileEvent.VisibilityChanged(group: group, visibility: $0)) }),
                options: state.visibilityOptions.elements(as: String.self),
                optionLabel: { AppStrings.string(LabelText.shared.visibility(visibility: $0)) }
            ) {
                Text(LabelText.shared.visibilityScope(group: group))
            }
            if let note = state.followersNote(group: group) {
                Text(note).font(.footnote).foregroundStyle(.secondary)
            }
        } label: {
            stripLabel(group)
        }
    }

    private func stripLabel(_ group: DetailGroup) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            StripLabel(
                Text(LabelText.shared.detailGroup(group: group)),
                summary: Text(EditProfileTexts.shared.summary(state: state, group: group, countryName: countries.name(of: state.country)))
            ) {
                AudienceMark(
                    audience: EditProfileTexts.shared.audience(state: state, group: group),
                    description: EditProfileTexts.shared.audienceDescription(state: state, group: group),
                    icon: EditProfileTexts.shared.audienceIcon(state: state, group: group))
            }
            if state.isNowHidden(group: group) {
                // A note, not an alarm (DESIGN.md "Amber Is Kudos"): muted, with the hidden eye.
                Label {
                    Text(EditProfileTexts.shared.nowHidden(group: group))
                } icon: {
                    Image(AppIcon.hide)
                }
                .font(.footnote)
                .foregroundStyle(.secondary)
            }
        }
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder private func stripFields(_ group: DetailGroup) -> some View {
        switch group {
        case .Location:
            detailField(.editProfileLocality, model: locality, state: state.locality)
            detailField(.editProfileRegion, model: region, state: state.region)
            AppListRow(
                Text(.editProfileCountry),
                summary: countries.name(of: state.country).map { Text(verbatim: $0) } ?? Text(.editProfileNotSet),
                opens: { choosingCountry = true })
        case .BirthDate: birthDate
        case .Gender: genderFields
        case .Body: bodyFields
        default: EmptyView()
        }
    }

    /// The birthdate written out (Kotlin's), from a calendar of past days in a popover, and clearing it.
    private var birthDate: some View {
        OptionalDayRow(
            label: .editProfileBirthDate, shown: EditProfileTexts.shared.birthDate(state: state), day: state.birthDay,
            chooseLabel: .editProfileBirthDateChoose, clearLabel: .editProfileClear,
            pick: { send(EditProfileEvent.BirthDateChanged(date: $0)) },
            clear: { send(EditProfileEvent.BirthDateChanged(value: "")) })
    }

    /// The gender's choice, and the athlete's own words when they describe it themselves.
    @ViewBuilder private var genderFields: some View {
        let choices = GenderChoices.shared
        // The state's own text, not the field's model: the field shows only once Self-describe is chosen, and a model whose field
        // isn't on screen never follows its state, so it would miss the saved words the presenter seeds after loading. The model is
        // read too, so typing redraws the choice.
        // swiftlint:disable:next redundant_discardable_let
        let _ = gender.text
        let words = state.gender.value
        AppPickerRow(
            String(localized: .editProfileGender),
            selection: Binding(
                get: { choices.chosen(gender: words, chose: choseSelfDescribe) },
                set: { choice in
                    choseSelfDescribe = choice == choices.SELF_DESCRIBE
                    send(EditProfileEvent.GenderChanged(value: choices.valueFor(choice: choice, gender: state.gender.value)))
                }),
            options: choices.all,
            optionLabel: { AppStrings.string(choices.label(choice: $0)) })
        if choices.selfDescribes(gender: words, chose: choseSelfDescribe) {
            AppTextField(
                label: .editProfileGenderDescribe, model: gender, state: state.gender, layout: .multiline,
                isError: !state.detailValid(text: words))
        }
    }

    /// Height in cm, or feet and inches as two rows, and weight, in the athlete's units.
    @ViewBuilder private var bodyFields: some View {
        if state.heightInFeetAndInches {
            AppTextField(
                label: state.heightLabel, model: height, state: state.height, layout: .row,
                options: TextFieldOptions(keyboard: .numberPad), isError: !state.heightValid)
            AppTextField(
                label: EditProfileTexts.shared.inchesRow, model: heightInches, state: state.heightInches, layout: .row,
                options: TextFieldOptions(keyboard: .decimalPad), isError: !state.heightValid)
        } else {
            AppTextField(
                label: state.heightLabel, model: height, state: state.height, layout: .row,
                options: TextFieldOptions(keyboard: .decimalPad), isError: !state.heightValid)
        }
        AppTextField(
            label: state.weightLabel, model: weight, state: state.weight, layout: .row,
            options: TextFieldOptions(keyboard: .decimalPad), isError: !state.weightValid)
    }

    /// A city or a state or province, in the error colour once longer than the detail limit.
    private func detailField(_ label: LocalizedStringResource, model: TextFieldModel, state field: KotlinTextFieldState) -> some View {
        AppTextField(
            label: label, model: model, state: field, layout: .row, options: TextFieldOptions(capitalization: .words),
            isError: !state.detailValid(text: model.text))
    }

    private func send(_ event: any EditProfileEvent) {
        state.eventSink(event)
    }
}

/// The profile photo at the profile's size with a pencil badge. A view of its own, so a photo picker's label, which may be made off the
/// main actor, can hold one.
private struct BadgedProfilePhoto: View {
    let avatar: (any AvatarImage)?
    let name: String

    /// The photo badge, sized with the text so its pencil grows with Dynamic Type.
    @ScaledMetric(relativeTo: .caption) private var photoBadge: CGFloat = 26

    var body: some View {
        ProfilePhotoView(avatar: avatar, name: name, size: 80)
            .overlay(alignment: .bottomTrailing) {
                Image(AppIcon.manualEntry)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(Color(.onAccent))
                    .frame(width: photoBadge, height: photoBadge)
                    .background(Color.accentColor, in: Circle())
                    .overlay(Circle().strokeBorder(Color(uiColor: .secondarySystemGroupedBackground), lineWidth: 2))
                    .offset(x: 2, y: 2)
            }
    }
}

/// The sports listed on the profile: each category's bare sports to tick (`TypeChoiceList`, the gear form's), in a stack of its own for
/// its title and Done. A tap ticks or unticks at once, as the shared sheet does, so Done only closes it.
struct ProfileSportsSheet: View {
    let state: EditProfileState
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            TypeChoiceList(
                groups: state.sportGroups.elements(as: SportTypeGroup.self),
                isChosen: { state.isSportChosen(sport: $0.sport) },
                toggle: { state.eventSink(EditProfileEvent.ToggleSport(sport: $0.sport)) }
            )
            // The limit, in red once it's reached: a tick past it does nothing, so it says why.
            .safeAreaInset(edge: .top) {
                Text(EditProfileTexts.shared.sportsLimit)
                    .font(.footnote)
                    .foregroundStyle(state.sportsFull ? AnyShapeStyle(.error) : AnyShapeStyle(.secondary))
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal)
                    .padding(.vertical, 4)
                    .background(.bar)
            }
            .navigationTitle(Text(EditProfileTexts.shared.sportsChoose))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .confirmationAction) { Button(.actionDone) { dismiss() } }
            }
        }
    }
}

/// The profile photo, round (72 points unless given a size): one picked and not yet saved from its bytes, the saved one from its URL, or the initial.
struct ProfilePhotoView: View {
    let avatar: (any AvatarImage)?
    let name: String
    var size: CGFloat = 72

    var body: some View {
        // The initial (or the saved photo) always lies under a picked photo, so it shows when the bytes aren't a picture, and the row's
        // separator keeps lining up with it.
        ZStack {
            Avatar(url: (avatar as? AvatarImage.Saved)?.url, name: name, size: size)
            if let picked = avatar as? AvatarImage.Picked {
                PhotoThumbnail(picked: picked.jpeg, url: nil, size: size, shape: Circle()) { Color.clear }
            }
        }
        .accessibilityHidden(true)
    }
}

/// Edit profile's country choice: every country in the device's language, searched by Kotlin's rule (`CountryNames`), with Not set
/// first and the chosen one checked. A tap chooses and closes; Cancel closes without choosing.
struct CountrySheet: View {
    let countries: CountryNames
    let chosen: String
    let choose: (String) -> Void
    @State private var search = ""
    @Environment(\.dismiss) private var dismiss

    init(countries: CountryNames, chosen: String, search: String = "", choose: @escaping (String) -> Void) {
        self.countries = countries
        self.chosen = chosen
        self.choose = choose
        _search = State(initialValue: search)
    }

    var body: some View {
        NavigationStack {
            List {
                row(code: "", name: String(localized: .editProfileNotSet))
                ForEach(countries.matches(search), id: \.code) { country in
                    row(code: country.code, name: country.name)
                }
            }
            .searchable(text: $search, placement: .navigationBarDrawer(displayMode: .always))
            .navigationTitle(Text(.editProfileCountry))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) { Button(.actionCancel) { dismiss() } }
            }
        }
    }

    private func row(code: String, name: String) -> some View {
        AppCheckRow(checked: code == chosen) {
            choose(code)
            dismiss()
        } label: {
            Text(verbatim: name).foregroundStyle(.primary)
        }
    }
}

/// The detail groups edit profile edits, in its order (Kotlin's `DetailGroup.profile`, a list of enums Swift can't read).
enum DetailGroups {
    static let edited: [DetailGroup] = [.Location, .BirthDate, .Gender, .Body]
}

#if DEBUG
    #Preview("Edit profile") {
        SamplePages(Samples.editProfile) { state in NavigationStack { EditProfileView(state: state) } }
    }

    #Preview("Edit profile, beyond loading") {
        SamplePages(Samples.editProfileVariants) { state in NavigationStack { EditProfileView(state: state) } }
    }

    #Preview("Country sheet") {
        CountrySheet(countries: CountryNames(), chosen: "US") { _ in }
    }
#endif
