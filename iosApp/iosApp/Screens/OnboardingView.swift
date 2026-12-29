import PhotosUI
import SwiftUI

/// Onboarding (profile/onboarding), a full-screen flow over the feed: Welcome, the athlete's profile started from their Bluesky one (the
/// photo, name and bio, under a notice saying so) and who sees new activities, with Continue and Skip, then People you know, their Bluesky follows who use the app,
/// each with Follow, and Done, and a back button to Welcome, which has none: Skip is its way out. The step count, limits and when Continue is offered are Kotlin's (`OnboardingState`), as the Compose
/// screen's are.
struct OnboardingView: View {
    let state: OnboardingState
    @State private var displayName: TextFieldModel
    @State private var bio: TextFieldModel
    @State private var photoItem: PhotosPickerItem?

    init(state: OnboardingState) {
        self.state = state
        _displayName = State(initialValue: TextFieldModel(state.displayName))
        _bio = State(initialValue: TextFieldModel(state.bio))
    }

    var body: some View {
        Group {
            if state.onPeople {
                people
            } else {
                welcome
            }
        }
        .navigationTitle(Text(state.onPeople ? .onboardingPeopleTitle : .onboardingWelcome))
        .navigationBarBackButtonHidden()
        .appToolbar {
            if state.onPeople {
                ToolbarItem(placement: .topBarLeading) {
                    AppIconButton(.back, label: .actionBack) { send(OnboardingEvent.Back.shared) }
                }
            }
            if let step = state.stepText {
                ToolbarItem(placement: .topBarTrailing) {
                    Text(step).font(.subheadline).foregroundStyle(.secondary)
                }
            }
        }
    }

    private var welcome: some View {
        _ = [displayName.text, bio.text]
        return Form {
            Section {
                NoticeCard(title: Text(.onboardingNoticeTitle), line: Text(.onboardingNoticeLine), framed: false) { EmptyView() }
            }
            Section {
                HStack(spacing: 16) {
                    PhotosPicker(selection: $photoItem, matching: .images, preferredItemEncoding: .compatible) {
                        [photo = ProfilePhotoView(avatar: state.avatar, name: displayName.text, size: 80)] in
                        photo
                    }
                    .buttonStyle(.borderless)
                    .accessibilityLabel(Text(.editProfilePhotoChange))
                    if state.avatar != nil {
                        AppTextButton(.editProfilePhotoRemove) { send(OnboardingEvent.RemoveAvatar.shared) }
                    }
                }
                .padding(.vertical, 4)
                AppTextField(
                    label: .editProfileDisplayName, model: displayName, state: state.displayName, layout: .row,
                    options: TextFieldOptions(capitalization: .words),
                    supportingText: state.nameCounter.map { AppStrings.string($0) }, isError: state.nameTooLong)
                AppTextField(
                    label: .editProfileDescription, model: bio, state: state.bio, layout: .multiline,
                    supportingText: state.bioCounter.map { AppStrings.string($0) }, isError: state.bioTooLong)
            } header: {
                SectionHeader(Text(.onboardingProfileBarTitle), help: Text(.onboardingProfileBarLine))
            }
            if let audience = state.audience { audienceSection(audience) }
        }
        .disabled(!state.loaded || state.continuing)
        .photoPicked($photoItem, with: AvatarPick.avatar) { send(OnboardingEvent.AvatarPicked(jpeg: $0)) }
        .safeAreaInset(edge: .bottom) {
            bar {
                AppTextButton(.onboardingSkip) { send(OnboardingEvent.Skip.shared) }
                Spacer()
                AppButton(.onboardingContinue) { send(OnboardingEvent.Continue.shared) }
                    .disabled(!state.canContinue)
            }
        }
    }

    /// Who new activities start out shown to, all four audiences in view with who each is, so Public is a choice the athlete sees; or,
    /// when it can't be chosen, why.
    private func audienceSection(_ audience: VisibilityFields) -> some View {
        let texts = OnboardingTexts.shared
        let locked = texts.audienceLocked(audience: audience)
        return Section {
            if let locked {
                Text(locked)
            } else {
                ChoiceList(
                    Text(.settingsDefaultsActivity), options: texts.audienceOptions(audience: audience), selected: audience.activity,
                    enabled: state.canChooseAudience
                ) { audience.eventSink(VisibilityEvent.ActivityChanged(visibility: $0)) }
            }
        } header: {
            SectionHeader(Text(.settingsDefaultsActivity))
        } footer: {
            if locked == nil { Explanation(texts.audienceExplanation(audience: audience), style: .primary) }
        }
    }

    private var people: some View {
        PagedList(
            state.suggestions, of: ProfileViewBasic.self, errorKind: .LoadBlueskySuggestions, id: { $0.did.value }, open: true,
            retry: { send(OnboardingEvent.Retry.shared) }, loadMore: { send(OnboardingEvent.LoadMore.shared) }
        ) {
            Text(.onboardingPeopleIntro).foregroundStyle(.secondary).listStatusRow()
            ListErrorRow(state.actionError)
        } row: { account in
            PersonRow(account, opens: { send(OnboardingEvent.Open(did: account.did)) }) {
                PersonFollowButton(account: account, follows: state.follows)
            }
        } empty: {
            EmptyView()
        }
        .safeAreaInset(edge: .bottom) {
            bar {
                Text(.onboardingPeopleBarLine).font(.footnote).foregroundStyle(.secondary)
                Spacer()
                AppButton(.actionDone) { send(OnboardingEvent.Done.shared) }
            }
        }
    }

    private func bar<Content: View>(@ViewBuilder _ content: () -> Content) -> some View {
        HStack(spacing: 12) { content() }
            .padding(.horizontal, 16).padding(.vertical, 12)
            .background(.bar)
    }

    private func send(_ event: any OnboardingEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Onboarding") {
        SamplePages(Samples.onboarding) { state in NavigationStack { OnboardingView(state: state) } }
    }
#endif
