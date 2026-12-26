import SwiftUI

/// Sign-in (auth/sign-in, DESIGN.md "Sign-in"), drawn from the states `LoginPresenter` publishes: the app's first native screen
/// (ui/ios-native-shell). The app's name and the headline in the sky (ui/phone-sky), then one
/// card, the three numbered promises or the one notice that says why the athlete is here (`LoginState.notice`); and pinned at the bottom, above the keyboard, the handle field, a failure under it,
/// Sign in (or the waiting line with Cancel, or progress) and "No account yet? Create an account". The card scrolls above the bottom part,
/// so a notice never moves the field. While the field has the keyboard, the accounts it suggests take the card's place, held down over
/// the field (auth/handle-typeahead, `HandleSuggestionsCard`). Create an account opens as a sheet (`CreateAccountView`) while the state
/// holds one.
struct LoginView: View {
    let state: LoginState
    /// The handle as typed, held here so Sign in can follow it. It starts on the state's field and the field moves it when the
    /// presenter replaces that, as it does when a session ends.
    @State private var handle: TextFieldModel
    /// The Create an account sheet's last state, which it keeps drawing while it slides away after the presenter cleared it.
    @State private var createAccount: CreateAccountState?
    /// A phone's width gives each of the headline's sentences a line (`LoginTexts.headline(compact:)`).
    @Environment(\.horizontalSizeClass) private var sizeClass
    @Environment(\.dynamicTypeSize) private var typeSize
    @Environment(\.verticalSizeClass) private var heightClass

    init(state: LoginState) {
        self.state = state
        _handle = State(initialValue: TextFieldModel(state.handle))
        _createAccount = State(initialValue: state.createAccount)
    }

    var body: some View {
        // A stack of its own for its bar: the app's name on the sky, under a status bar the bar keeps white (ui/phone-sky).
        NavigationStack {
            // The card scrolls over the bottom part, which the keyboard's safe area keeps above it.
            VStack(spacing: 0) {
                top
                controls
            }
            .background(Color(.systemGroupedBackground))
            .navigationTitle(Text(.appName))
            .navigationBarTitleDisplayMode(.inline)
            .skyBar()
        }
        .onChange(of: state.createAccount != nil, initial: true) {
            if let shown = state.createAccount { createAccount = shown }
        }
        .sheet(isPresented: .shown(state.createAccount != nil) { send(createAccountEvent: CreateAccountEvent.Close.shared) }) {
            if let shown = state.createAccount ?? createAccount {
                CreateAccountView(state: shown)
            }
        }
    }

    /// The wordmark, the headline and the one card: the promises or the notice, scrolling above the field; or, while they show, the
    /// suggestions, held down over the field. As on a phone's shared sign-in (`SuggestionsOverField`), the header stays over the
    /// suggestions only while both fit; otherwise the card has the room alone and scrolls its rows inside it, so nothing scrolls up under
    /// the status bar.
    @ViewBuilder private var top: some View {
        if state.suggestions.shown {
            ViewThatFits(in: .vertical) {
                VStack(spacing: 16) {
                    header
                    Spacer(minLength: 0)
                    HandleSuggestionsCard(suggestions: state.suggestions).readableColumn()
                }
                ScrollView {
                    HandleSuggestionsCard(suggestions: state.suggestions).readableColumn()
                }
                .defaultScrollAnchor(.bottom)
                .scrollBounceBehavior(.basedOnSize)
                .scrollDismissesKeyboard(.interactively)
                .clipped()
                .padding(.top, 16)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
            .padding(.bottom, 8)
        } else {
            ScrollView {
                VStack(spacing: 16) {
                    header
                    Group {
                        if let notice = state.notice {
                            NoticeCard(
                                title: LoginTexts.shared.noticeTitle(notice: notice), line: LoginTexts.shared.noticeLine(notice: notice))
                        } else {
                            promises
                        }
                    }
                    .readableColumn()
                }
                .padding(.bottom, 8)
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollDismissesKeyboard(.interactively)
        }
    }

    /// The headline large in the sky, over the default ranges down to the page; the violet goes on above it behind a pull. At the
    /// accessibility sizes and on a phone on its side both give way, so the notice under them stays in view.
    private var header: some View {
        let low = typeSize.isAccessibilitySize || heightClass == .compact
        return VStack(spacing: 0) {
            Text(LoginTexts.shared.headline(compact: sizeClass == .compact))
                .font(low ? .title2.weight(.bold) : .largeTitle.weight(.bold))
                .foregroundStyle(SkyColors.onSky)
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)
                .padding(.top, 12)
                .readableColumn()
            RidgeRanges().frame(height: low ? 48 : 112)
        }
        .background(alignment: .bottom) { SkyColors.sky.padding(.top, -1000) }
    }

    /// The three numbered promises, one card of rows: a grey numeral disc, a semibold title and a muted line, with More where it has
    /// more.
    private var promises: some View {
        AppCard {
            VStack(alignment: .leading, spacing: 0) {
                let rows = LoginTexts.shared.promises.elements(as: LoginPromise.self)
                ForEach(Array(rows.enumerated()), id: \.offset) { index, promise in
                    if index > 0 {
                        Divider().padding(.vertical, 12).padding(.leading, 40)
                    }
                    NumberedRow(index + 1) {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(promise.title)
                                .font(.subheadline.weight(.semibold))
                                .fixedSize(horizontal: false, vertical: true)
                            Explanation(ExplanationText(line: promise.line, more: promise.more), font: .subheadline)
                        }
                    }
                }
            }
        }
    }

    /// The bottom of sign-in, above the keyboard: the field, its failure, Sign in or the waiting line with Cancel, then Create an
    /// account, which keeps its space while it's withdrawn so the field doesn't move.
    private var controls: some View {
        VStack(alignment: .leading, spacing: 12) {
            AppTextField(
                label: .loginHandleLabel,
                model: handle,
                state: state.handle,
                options: TextFieldOptions(
                    keyboard: .URL, capitalization: .never, autocorrection: false, contentType: .username, submitLabel: .go,
                    onFocusChange: { state.suggestions.eventSink(HandleSuggestionsEvent.Focus(focused: $0)) }
                ),
                onSubmit: submit
            )
            .disabled(state.busy)
            if let failed = state.status as? AuthStatus.Failed {
                ErrorMessage(text: AppStrings.string(LoginTexts.shared.failure(status: failed)), layout: .row)
                    .font(.subheadline)
                    .fixedSize(horizontal: false, vertical: true)
            } else if state.handleMissing {
                // A full-looking handle that names no account, checked as typing paused (design D6).
                ErrorMessage(text: AppStrings.string(HandleSuggestionTexts.shared.handleMissing), layout: .row)
                    .font(.subheadline)
                    .fixedSize(horizontal: false, vertical: true)
            }
            action
            createAccountLink
        }
        .readableColumn()
        .padding(.top, 12)
        .padding(.bottom, 16)
    }

    @ViewBuilder private var action: some View {
        switch state.status.sealedType() {
        case .waitingForBrowser:
            HStack(spacing: 8) {
                Text(.loginWaitingForBrowser)
                    .font(.subheadline)
                    .frame(maxWidth: .infinity, alignment: .leading)
                AppTextButton(.actionCancel) { state.eventSink(LoginEvent.Cancel.shared) }
            }
            .frame(minHeight: 50)
        case .starting, .completing:
            AppProgress().frame(maxWidth: .infinity, minHeight: 50)
        case .idle, .failed, .signUpPageOpened:
            AppButton(LoginTexts.shared.signIn(state: state), wide: true, action: submit)
                .disabled(!state.canSubmit(typed: handle.text))
        }
    }

    private var createAccountLink: some View {
        let offered = state.offersCreateAccount
        return ViewThatFits(in: .horizontal) {
            HStack(spacing: 4) {
                newToAtproto
                createAccountButton
            }
            VStack(spacing: 2) {
                newToAtproto
                createAccountButton
            }
        }
        .font(.subheadline)
        .frame(maxWidth: .infinity)
        .opacity(offered ? 1 : 0)
        .disabled(!offered)
        .accessibilityHidden(!offered)
    }

    private var newToAtproto: some View {
        Text(LoginTexts.shared.newToAtproto).foregroundStyle(.secondary).multilineTextAlignment(.center)
    }

    private var createAccountButton: some View {
        AppTextButton(LoginTexts.shared.createAccount) { state.eventSink(LoginEvent.CreateAccount.shared) }
    }

    private func submit() {
        state.eventSink(LoginEvent.Submit.shared)
    }

    private func send(createAccountEvent event: any CreateAccountEvent) {
        (state.createAccount ?? createAccount)?.eventSink(event)
    }
}

extension View {
    /// Sign-in's column: a phone's width at most, centred, inset from the screen's edges.
    fileprivate func readableColumn() -> some View {
        frame(maxWidth: 420, alignment: .leading)
            .padding(.horizontal, 24)
            .frame(maxWidth: .infinity)
    }
}

#if DEBUG
    #Preview("Sign in") {
        SamplePages(Samples.login) { LoginView(state: $0) }
    }
#endif
