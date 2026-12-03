import IosShell
import OrgJetbrainsKotlinxKotlinxIoBytestring
import PhotosUI
import SwiftUI

/// Create club (clubs/club-page, design D9), a grouped form over the states `CreateClubPresenter` publishes: the name and its handle, the
/// sports, a home found by name or pinned on the native map (design D10), a description and the three access choices, with Create in the
/// bar, as iOS places a form's main action. A host that doesn't answer and a failed create show at the top, and nothing entered is lost.
/// What it says is Kotlin's (`CreateClubTexts`), shared with the Compose form. Edit profile (`EditClubProfilePresenter`) draws the same
/// form without the handle or the access choices, with Save in Create's place.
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
        _placeQuery = State(initialValue: TextFieldModel(state.placeQuery))
        _pinName = State(initialValue: TextFieldModel(state.pinName))
    }

    var body: some View {
        Form {
            if state.hostUnavailable {
                FormErrorSection(.createClubHostUnavailable)
            }
            FormErrorSection(state.error)
            identity
            sports
            home
            Section {
                AppTextField(label: .createClubDescription, model: about, state: state.about, layout: .multiline)
            }
            photos
            if !state.editing {
                access
            }
        }
        .pageTitle(Text(state.editing ? LocalizedStringResource.clubEditProfile : .createClubTitle)) {
            AppBarAction(
                state.editing ? LocalizedStringResource.actionSave : .createClubCreateShort, busy: state.creating, enabled: state.canSubmit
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
            AppTextField(label: .createClubName, model: name, state: state.name, layout: .row)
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

    private var home: some View {
        let places = state.places.elements(as: PlaceView.self)
        return Section {
            if !state.placeSearchUnavailable {
                Picker(selection: Binding(get: { state.homeMode }, set: { send(CreateClubEvent.HomeModeChanged(mode: $0)) })) {
                    Text(.createClubHomeSearch).tag(HomeMode.Search)
                    Text(.createClubHomePin).tag(HomeMode.Pin)
                } label: {
                    Text(.createClubHome)
                }
                .pickerStyle(.segmented)
            }
            if state.homeMode == .Search {
                AppTextField(
                    label: .createClubHomeSearchHint, model: placeQuery, state: state.placeQuery, layout: .row,
                    options: TextFieldOptions(autocorrection: false, submitLabel: .search))
                ForEach(Array(places.enumerated()), id: \.offset) { index, place in
                    AppCheckRow(checked: place == state.home, action: { send(CreateClubEvent.PlaceChosen(index: Int32(index))) }) {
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
            if state.placeSearchUnavailable {
                Text(.createClubHomeSearchUnavailable)
            } else if let attribution = state.placeAttribution, !places.isEmpty, state.homeMode == .Search {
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

    /// The avatar and the cover, each picked from the library and made small by Kotlin (`IosApp.compressClubPhoto`).
    private var photos: some View {
        Section {
            photoRow(.createClubAvatar, photo: state.avatar, kept: state.keptAvatar, item: $avatarItem) {
                send(CreateClubEvent.RemoveAvatar.shared)
            }
            photoRow(.createClubCover, photo: state.cover, kept: state.keptCover, item: $coverItem) {
                send(CreateClubEvent.RemoveCover.shared)
            }
        } header: {
            SectionHeader(.createClubPhotos)
        }
        .onChange(of: avatarItem) { _, item in pickPhoto(item, cover: false) }
        .onChange(of: coverItem) { _, item in pickPhoto(item, cover: true) }
    }

    private func photoRow(
        _ label: LocalizedStringResource, photo: KotlinByteString?, kept: Bool, item: Binding<PhotosPickerItem?>,
        remove: @escaping () -> Void
    ) -> some View {
        HStack(spacing: 12) {
            Group {
                if let photo {
                    PickedPhotoThumbnail(bytes: photo, size: 44) { Color(.secondarySystemFill) }
                } else {
                    Color(.secondarySystemFill)
                }
            }
            .frame(width: 44, height: 44)
            .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
            Text(label)
            Spacer()
            if photo != nil || kept {
                AppTextButton(.createClubPhotoRemove, action: remove)
            }
            PhotosPicker(selection: item, matching: .images, preferredItemEncoding: .compatible) {
                Text(.createClubPhotoPick)
            }
        }
    }

    private func pickPhoto(_ item: PhotosPickerItem?, cover: Bool) {
        guard let item else { return }
        if cover { coverItem = nil } else { avatarItem = nil }
        Task {
            guard let data = try? await item.loadTransferable(type: Data.self) else { return }
            nonisolated(unsafe) let bytes = data.kotlinByteString
            guard let jpeg = try? await IosApp.shared.compressClubPhoto(image: bytes, cover: cover) else { return }
            send(cover ? CreateClubEvent.CoverPicked(jpeg: jpeg) : CreateClubEvent.AvatarPicked(jpeg: jpeg))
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
            AppPickerRow(
                String(localized: .createClubMembers),
                selection: Binding(get: { state.membersPublic }, set: { send(CreateClubEvent.MembersPublicChanged(public: $0)) }),
                options: [false, true]
            ) { AppStrings.string(texts.members(public: $0)) }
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
