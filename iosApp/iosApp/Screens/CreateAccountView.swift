import SwiftUI

/// Create an account (auth/create-account), the sheet over sign-in, drawn natively from the `CreateAccountState` the login presenter
/// runs: the system's list with the intro and, under it, the sign-up's status (in view when the athlete comes back from the browser);
/// the listed hosts (each with what its live check found, how sign-up works there, and Sign up, offered whatever the check found); and
/// Another host by address with Check, the refused address or the typed host's row. Cancel, or a swipe down, sends `Close`. Sign up runs
/// through the coordinator, whose browser is the same web authentication session sign-in uses. Every word is Kotlin's
/// (`CreateAccountTexts`), shared with the Compose sheet.
struct CreateAccountView: View {
    let state: CreateAccountState
    /// The address as typed. It starts on the state's field and the field moves it when the presenter replaces that.
    @State private var address: TextFieldModel

    init(state: CreateAccountState) {
        self.state = state
        _address = State(initialValue: TextFieldModel(state.address))
    }

    private var texts: CreateAccountTexts { CreateAccountTexts.shared }

    var body: some View {
        NavigationStack {
            List {
                Section {
                    Text(texts.intro)
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .listStatusRow()
                }
                // The sign-up's status under the intro, in view when the athlete comes back from the browser.
                if let line = texts.status(status: state.status) {
                    Section {
                        if state.status is AuthStatus.Failed {
                            ErrorMessage(line, layout: .row)
                        } else {
                            Text(line)
                        }
                    }
                }
                let hosts = state.hosts.elements(as: HostRow.self)
                if !hosts.isEmpty {
                    Section {
                        ForEach(Array(hosts.enumerated()), id: \.offset) { _, row in hostRow(row) }
                    } header: {
                        SectionHeader(texts.hostsHeading)
                    }
                }
                Section {
                    HStack(alignment: .bottom, spacing: 8) {
                        AppTextField(
                            label: texts.addressLabel, model: address, state: state.address,
                            options: TextFieldOptions(keyboard: .URL, capitalization: .never, autocorrection: false, submitLabel: .go),
                            onSubmit: check)
                        AppSecondaryButton(texts.check, action: check)
                    }
                    .disabled(state.busy)
                    if state.addressRefused {
                        ErrorMessage(texts.addressRefused, layout: .row)
                    }
                    if let typed = state.typed {
                        hostRow(typed)
                    }
                } header: {
                    SectionHeader(texts.anotherHost)
                }
            }
            .listStyle(.insetGrouped)
            .navigationTitle(Text(texts.title))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(.actionCancel) { state.eventSink(CreateAccountEvent.Close.shared) }
                }
            }
        }
    }

    /// One host: its name, what its check found and how sign-up works there, and Sign up.
    private func hostRow(_ row: HostRow) -> some View {
        HStack(spacing: 12) {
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
        .padding(.vertical, 4)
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
