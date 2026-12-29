import SwiftUI

/// Create an account (auth/create-account), the sheet over sign-in, drawn natively from the `CreateAccountState` the login presenter
/// runs: an open page (`openPage`) with the intro and, under it, the sign-up's status (in view when the athlete comes back from the browser);
/// the listed hosts (each with what its live check found, how sign-up works there, and Sign up, offered whatever the check found); and
/// Another host by address with Check, the refused address or the typed host's row. Cancel, or a swipe down, sends `Close`. Sign up runs
/// through the coordinator, whose browser is the same web authentication session sign-in uses. Every word is Kotlin's
/// (`CreateAccountTexts`), shared with the Compose sheet.
struct CreateAccountView: View {
    let state: CreateAccountState
    /// The address as typed. It starts on the state's field and the field moves it when the presenter replaces that.
    @State private var address: TextFieldModel
    @Environment(\.dynamicTypeSize) private var typeSize

    init(state: CreateAccountState) {
        self.state = state
        _address = State(initialValue: TextFieldModel(state.address))
    }

    private var texts: CreateAccountTexts { CreateAccountTexts.shared }

    var body: some View {
        NavigationStack {
            List {
                Text(texts.intro)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .fixedSize(horizontal: false, vertical: true)
                    .openRow(top: 12)
                // The sign-up's status under the intro, in view when the athlete comes back from the browser.
                if let line = texts.status(status: state.status) {
                    Group {
                        if state.status is AuthStatus.Failed {
                            ErrorMessage(line, layout: .row)
                        } else {
                            Text(line)
                        }
                    }
                    .fixedSize(horizontal: false, vertical: true)
                    .openRow(top: 12)
                }
                let hosts = state.hosts.elements(as: HostRow.self)
                if !hosts.isEmpty {
                    OpenGroup(top: PageRhythm.groupGap) {
                        ForEach(Array(hosts.enumerated()), id: \.offset) { _, row in hostRow(row) }
                    } heading: {
                        SectionHeader(texts.hostsHeading)
                    }
                }
                OpenGroup {
                    beside(alignment: .bottom, spacing: 8) {
                        AppTextField(
                            label: texts.addressLabel, model: address, state: state.address,
                            options: TextFieldOptions(keyboard: .URL, capitalization: .never, autocorrection: false, submitLabel: .go),
                            onSubmit: check)
                        AppSecondaryButton(texts.check, action: check)
                    }
                    .disabled(state.busy)
                    .openQuiet()
                    if state.addressRefused {
                        ErrorMessage(texts.addressRefused, layout: .row).openQuiet()
                    }
                    if let typed = state.typed {
                        hostRow(typed)
                    }
                } heading: {
                    SectionHeader(texts.anotherHost)
                }
            }
            .openPage()
            .navigationTitle(Text(texts.title))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(.actionCancel) { state.eventSink(CreateAccountEvent.Close.shared) }
                }
            }
        }
    }

    /// A row's words or field with its button beside it, or under it at accessibility sizes, so a host's address has the whole width.
    private func beside<Content: View>(
        alignment: VerticalAlignment, spacing: CGFloat, @ViewBuilder content: () -> Content
    ) -> some View {
        let layout =
            typeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 8)) : AnyLayout(HStackLayout(alignment: alignment, spacing: spacing))
        return layout { content() }
    }

    /// One host: its name, what its check found and how sign-up works there, and Sign up.
    private func hostRow(_ row: HostRow) -> some View {
        beside(alignment: .center, spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(verbatim: row.host.name).font(.headline)
                Text(texts.privateData(row: row)).font(.subheadline)
                if let method = texts.method(row: row) {
                    Text(method).font(.footnote).foregroundStyle(.secondary)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityElement(children: .combine)
            AppSecondaryButton(texts.signUp, small: true) { state.eventSink(CreateAccountEvent.SignUp(host: row.host)) }
                .disabled(state.busy)
        }
    }

    private func check() {
        state.eventSink(CreateAccountEvent.CheckAddress.shared)
    }
}

#if DEBUG
    #Preview("Create an account") {
        SamplePages(Samples.createAccount) { CreateAccountView(state: $0) }
    }
#endif
