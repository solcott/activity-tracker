import SwiftUI

/// Settings → Organization (clubs/organization-accounts), drawn from the states `OrganizationSettingsPresenter` publishes: what an
/// organization is, then Make this account an organization or the kind and club strips with About and Contact, the note that it's
/// public, Save, and Stop being an organization. The words and when each is offered are Kotlin's (`OrganizationSettingsTexts`,
/// `OrganizationSettingsState`), shared with the Compose page.
struct OrganizationSettingsView: View {
    let state: OrganizationSettingsState
    @State private var about: TextFieldModel
    @State private var contact: TextFieldModel
    /// The strip that's open: "kind" or "club".
    @State private var open: String?

    init(state: OrganizationSettingsState) {
        self.state = state
        _about = State(initialValue: TextFieldModel(state.about))
        _contact = State(initialValue: TextFieldModel(state.contact))
    }

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadOrganization, retry: { send(OrganizationSettingsEvent.Retry.shared) }) {
            form
        }
        .pageTitle(Text(OrganizationSettingsTexts.shared.title))
        .alert(
            Text(OrganizationSettingsTexts.shared.undeclareTitle),
            isPresented: .shown(state.confirmingUndeclare) { send(OrganizationSettingsEvent.DismissUndeclare.shared) }
        ) {
            Button(role: .destructive) {
                send(OrganizationSettingsEvent.ConfirmUndeclare.shared)
            } label: {
                Text(OrganizationSettingsTexts.shared.undeclareConfirm)
            }
            Button(.actionCancel, role: .cancel) { send(OrganizationSettingsEvent.DismissUndeclare.shared) }
        } message: {
            Text(OrganizationSettingsTexts.shared.undeclareBody)
        }
    }

    private var form: some View {
        let texts = OrganizationSettingsTexts.shared
        return Form {
            RefreshStatusView(state: state.content, errorKind: .LoadOrganization) { send(OrganizationSettingsEvent.Retry.shared) }
                .listStatusRow()
            Section {
                Text(texts.intro).font(.subheadline).foregroundStyle(.secondary)
                if !state.declared {
                    AppButton(texts.declare) { send(OrganizationSettingsEvent.Declare.shared) }
                }
            }
            FormErrorSection(state.error)
            ForEach(state.clubNotices.elements(as: OrganizationClubNotice.self), id: \.club) { notice in
                clubNotice(notice)
            }
            if state.declared {
                Section {
                    ChoiceStripRow(
                        title: Text(texts.kindLabel), summary: Text(texts.kind(kind: state.kind)),
                        options: texts.kindOptions.elements(as: ChoiceOption.self), selected: state.kind, enabled: !state.saving,
                        isOpen: .strip("kind", of: $open)
                    ) { send(OrganizationSettingsEvent.KindChanged(kind: $0)) }
                    ChoiceStripRow(
                        title: Text(texts.clubLabel), summary: Text(state.clubName),
                        options: state.clubOptions.elements(as: ChoiceOption.self), selected: state.clubKey, enabled: !state.saving,
                        isOpen: .strip("club", of: $open), help: texts.clubHelp,
                        note: state.clubs.elements(as: OrganizationClubChoice.self).isEmpty ? texts.noClubs : state.linkNote
                    ) { send(OrganizationSettingsEvent.ClubChanged(club: texts.clubOf(key: $0))) }
                }
                Section {
                    AppTextField(label: texts.about, model: about, state: state.about, layout: .multiline)
                    AppTextField(label: texts.contact, model: contact, state: state.contact, layout: .row)
                } footer: {
                    Text(texts.publicNote)
                }
                Section {
                    AppButton(texts.save) { send(OrganizationSettingsEvent.Save.shared) }
                        .disabled(!state.canSave)
                    if state.stored {
                        Button(role: .destructive) {
                            send(OrganizationSettingsEvent.Undeclare.shared)
                        } label: {
                            Text(texts.undeclare)
                        }
                        .buttonStyle(.bordered)
                        .disabled(state.saving)
                    }
                }
            }
        }
    }

    /// A club whose own profile didn't follow the save: what it still says, why, and Sign in as the club or Try again when either fixes
    /// it (clubs/organization-accounts), as the Compose page's banner.
    private func clubNotice(_ notice: OrganizationClubNotice) -> some View {
        Section {
            VStack(alignment: .leading, spacing: 4) {
                Text(notice.text)
                if let help = notice.help {
                    Text(help).font(.footnote).foregroundStyle(.secondary)
                }
            }
            if let action = notice.action {
                Button {
                    send(
                        notice.offersSignIn
                            ? OrganizationSettingsEvent.SignInAsClub(club: notice.club)
                            : OrganizationSettingsEvent.RetryClub(club: notice.club)
                    )
                } label: {
                    Text(action)
                }
                .disabled(state.signingInAsClub)
            }
        }
    }

    private func send(_ event: any OrganizationSettingsEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Organization settings") {
        SamplePages(Samples.organizationSettings) { state in NavigationStack { OrganizationSettingsView(state: state) } }
    }
#endif
