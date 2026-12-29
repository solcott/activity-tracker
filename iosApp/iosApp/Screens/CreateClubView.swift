import IosShell
import OrgJetbrainsKotlinxKotlinxIoBytestring
import PhotosUI
import SwiftUI

/// Create club (clubs/club-page, redesign-club-management D5), a grouped form over the states `CreateClubPresenter` publishes, laid out
/// as Edit profile is: the cover and avatar first, the name and its handle, the sports, whether it is a club or a trail organization, a home found by name or pinned on the native map,
/// About and, for a new club, the access choices, with the Save and publish bar at the bottom saying what pressing it does or why it
/// can't yet. A host that doesn't answer and a failed create show at the top, and nothing entered is lost. What it says is Kotlin's
/// (`CreateClubTexts`), shared with the Compose form. Edit profile (`EditClubProfilePresenter`) draws the same form without the handle
/// or the access choices, showing the saved photos, with Save in Create's place.
struct CreateClubView: View {
    let state: CreateClubState
    @State private var name: TextFieldModel
    @State private var handle: TextFieldModel
    @State private var about: TextFieldModel
    @State private var placeQuery: TextFieldModel
    @State private var pinName: TextFieldModel
    @State private var avatarItem: PhotosPickerItem?
    @State private var coverItem: PhotosPickerItem?
    /// Where the pin's map was left, so switching Search and Pin reopens it there.
    @State private var pinMap = SegmentsMapMemory()
    /// The camera the pin's map opened on, asked once, so a home chosen meanwhile doesn't move the map under the pin.
    @State private var pinCamera: MapCameraRequest?

    init(state: CreateClubState) {
        self.state = state
        _name = State(initialValue: TextFieldModel(state.name))
        _handle = State(initialValue: TextFieldModel(state.handle))
        _about = State(initialValue: TextFieldModel(state.about))
        _placeQuery = State(initialValue: TextFieldModel(state.placeSearch.query))
        _pinName = State(initialValue: TextFieldModel(state.pinName))
    }

    var body: some View {
        page
            .pageTitle(Text(CreateClubTexts.shared.title(editing: state.editing)))
    }

    /// The form once there is a profile to fill it with; until then Edit profile shows progress, why it failed or the sign-in, and no
    /// fields or save bar: an empty form would read as a club with nothing in it.
    @ViewBuilder private var page: some View {
        if state.loaded {
            form
        } else {
            unloaded
        }
    }

    private var unloaded: some View {
        Form {
            FormErrorSection(state.error)
            if state.needsClubSignIn {
                ClubSignInRows(signingIn: state.signingIn) { send(CreateClubEvent.SignInAsClub.shared) }
            }
            if state.loadError != nil || state.loadingProfile {
                FirstLoadStatus(error: state.loadError, inList: true) { send(CreateClubEvent.Retry.shared) }
            }
        }
    }

    private var form: some View {
        FormWithSaveBar(mentions: state.mentions) {
            Form {
                if state.hostUnavailable {
                    FormErrorSection(.createClubHostUnavailable)
                }
                FormErrorSection(state.error)
                if state.needsClubSignIn {
                    ClubSignInRows(signingIn: state.signingIn) { send(CreateClubEvent.SignInAsClub.shared) }
                }
                photos
                identity
                sports
                kind
                home
                Section {
                    MentionField(
                        label: Text(.createClubAbout), model: about, state: state.about, mentions: state.mentions,
                        supportingText: state.namesNote.map { AppStrings.string($0) })
                }
                if !state.editing {
                    access
                }
            }
        } bar: { inPane in
            let texts = CreateClubTexts.shared
            SaveBar(
                title: Text(texts.barTitle(editing: state.editing)), line: Text(texts.barLine(state: state)),
                saveLabel: texts.submit(editing: state.editing, inBar: true), enabled: state.canSubmit, inPane: inPane,
                busy: state.creating
            ) {
                send(CreateClubEvent.Create.shared)
            }
        }
    }

    private var identity: some View {
        let wrong = state.handleWrong
        let help: String? =
            if state.handleTaken, let handle = state.fullHandle {
                String(localized: .createClubHandleTaken(handle))
            } else if wrong { String(localized: .createClubHandleInvalid) } else {
                state.fullHandle.map { String(localized: .createClubHandleHelp($0)) }
            }
        return Section {
            // A reserved name only warns (identity/reserved-names): Create and Save stay enabled.
            AppTextField(
                label: .createClubName, model: name, state: state.name, layout: .row,
                warning: state.nameWarning.map { AppStrings.string($0) })
            // A club's handle is its account's, which Edit profile doesn't change.
            if !state.editing {
                AppTextField(
                    label: .createClubHandle, model: handle, state: state.handle, layout: .row,
                    options: TextFieldOptions(capitalization: .never, autocorrection: false), supportingText: help, isError: wrong)
            }
        }
    }

    private var sports: some View {
        Section {
            ForEach(state.sportOptions.elements(as: String.self), id: \.self) { sport in
                AppCheckRow(checked: state.isChosen(sport: sport), action: { send(CreateClubEvent.ToggleSport(sport: sport)) }) {
                    Text(ClubSearchTexts.shared.sport(sport: sport))
                }
            }
        } header: {
            SectionHeader(.createClubSports)
        }
    }

    /// Club or Trail organization, with what the chosen one is under it.
    private var kind: some View {
        let texts = CreateClubTexts.shared
        return Section {
            AppPickerRow(
                String(localized: .createClubKind),
                selection: Binding(get: { state.kind }, set: { send(CreateClubEvent.KindChanged(kind: $0)) }),
                options: texts.kinds.elements(as: String.self)
            ) { AppStrings.string(texts.kind(kind: $0)) }
        } footer: {
            Text(texts.kindHelp(kind: state.kind))
        }
    }

    private var home: some View {
        let places = state.placeSearch.places.elements(as: PlaceView.self)
        return Section {
            if !state.placeSearch.unavailable {
                Picker(selection: Binding(get: { state.homeMode }, set: { send(CreateClubEvent.HomeModeChanged(mode: $0)) })) {
                    Text(.createClubHomeSearch).tag(HomeMode.Search)
                    Text(.createClubHomePin).tag(HomeMode.Pin)
                } label: {
                    Text(.createClubHome)
                }
                .segmentedChoice()
            }
            if state.homeMode == .Search {
                AppTextField(
                    label: .createClubHomeSearchHint, model: placeQuery, state: state.placeSearch.query, layout: .row,
                    options: TextFieldOptions(autocorrection: false, submitLabel: .search))
                ForEach(Array(places.enumerated()), id: \.offset) { index, place in
                    AppCheckRow(
                        checked: place == state.home, action: { state.placeSearch.eventSink(PlaceSearchEvent.Choose(index: Int32(index))) }
                    ) {
                        Text(verbatim: place.name)
                    }
                }
            } else {
                pin
            }
            if let place = state.home {
                HStack {
                    Text(verbatim: place.name)
                    Spacer()
                    AppTextButton(.createClubHomeClear) { send(CreateClubEvent.ClearHome.shared) }
                }
            }
        } header: {
            SectionHeader(.createClubHome)
        } footer: {
            if state.placeSearch.unavailable {
                Text(.createClubHomeSearchUnavailable)
            } else if let attribution = state.placeSearch.shownAttribution, state.homeMode == .Search {
                Text(verbatim: attribution)
            }
        }
    }

    /// The native map with a fixed centre mark the athlete pans under, and the spot's name typed by hand.
    @ViewBuilder private var pin: some View {
        SegmentsMapView(
            map: state.pinMap, camera: pinCamera ?? state.pinCamera, memory: pinMap,
            onViewport: { send(CreateClubEvent.PinMoved(lat: $0.centerLat, lng: $0.centerLng)) },
            onSelect: { _ in }
        )
        .frame(height: 240)
        .overlay { Circle().stroke(Color.accentColor, lineWidth: 3).frame(width: 20, height: 20).allowsHitTesting(false) }
        .listRowInsets(EdgeInsets())
        .onAppear { if pinCamera == nil { pinCamera = state.pinCamera } }
        AppTextField(label: .createClubHomePinName, model: pinName, state: state.pinName, layout: .row)
        AppSecondaryButton(.createClubHomeUsePin) { send(CreateClubEvent.UsePin.shared) }
            .disabled(!state.canUsePin)
    }

    /// The cover and the avatar, each picked from the library and made small by Kotlin (`IosApp.compressClubPhoto`): a new pick shows
    /// itself, a saved one (Edit profile) its served image.
    private var photos: some View {
        Section {
            photoRow(
                .createClubCover, photo: state.cover, saved: state.shownSavedCover, has: state.hasCover, item: $coverItem, wide: true
            ) {
                send(CreateClubEvent.RemoveCover.shared)
            }
            photoRow(
                .createClubAvatar, photo: state.avatar, saved: state.shownSavedAvatar, has: state.hasAvatar, item: $avatarItem,
                wide: false
            ) {
                send(CreateClubEvent.RemoveAvatar.shared)
            }
        }
        .photoPicked($avatarItem, with: .clubPhoto(cover: false)) { send(CreateClubEvent.AvatarPicked(jpeg: $0)) }
        .photoPicked($coverItem, with: .clubPhoto(cover: true)) { send(CreateClubEvent.CoverPicked(jpeg: $0)) }
    }

    // swiftlint:disable:next function_parameter_count
    private func photoRow(
        _ label: LocalizedStringResource, photo: KotlinByteString?, saved: String?, has: Bool, item: Binding<PhotosPickerItem?>,
        wide: Bool, remove: @escaping () -> Void
    ) -> some View {
        HStack(spacing: 12) {
            PhotoThumbnail(
                picked: photo, url: saved, size: 44, width: wide ? 72 : 44,
                shape: RoundedRectangle(cornerRadius: wide ? 8 : 13, style: .continuous)
            ) { Color(.secondarySystemFill) }
            Text(label)
            Spacer()
            if has {
                AppTextButton(.createClubPhotoRemove, action: remove)
            }
            PhotosPicker(selection: item, matching: .images, preferredItemEncoding: .compatible) {
                [action = Text(CreateClubTexts.shared.photoAction(has: has))] in
                action
            }
        }
    }

    private var access: some View {
        let texts = CreateClubTexts.shared
        return Section {
            AppPickerRow(
                String(localized: .createClubFind),
                selection: Binding(get: { state.visibility }, set: { send(CreateClubEvent.VisibilityChanged(visibility: $0)) }),
                options: texts.visibilities.elements(as: String.self)
            ) { AppStrings.string(texts.visibility(visibility: $0)) }
            AppPickerRow(
                String(localized: .createClubJoin),
                selection: Binding(get: { state.joinPolicy }, set: { send(CreateClubEvent.JoinPolicyChanged(joinPolicy: $0)) }),
                options: texts.joinPolicies.elements(as: String.self)
            ) { AppStrings.string(texts.joinPolicy(joinPolicy: $0)) }
            // For a Public or Unlisted club only: a Private one never shows its members.
            if state.offersMembersShown {
                SettingSwitchRow(
                    title: Text(texts.membersShown), isOn: state.membersShown, note: Text(texts.membersShownLine)
                ) { send(CreateClubEvent.MembersShownChanged(shown: $0)) }
            }
        } header: {
            SectionHeader(.createClubAccess)
        } footer: {
            Text(texts.visibilityHelp(visibility: state.visibility))
        }
    }

    private func send(_ event: any CreateClubEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Create club") {
        SamplePages(Samples.createClub) { state in NavigationStack { CreateClubView(state: state) } }
    }
#endif
