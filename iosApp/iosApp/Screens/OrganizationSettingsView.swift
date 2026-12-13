import SwiftUI

/// Settings → Organization (clubs/organization-accounts), drawn from the states `OrganizationSettingsPresenter` publishes: what an
/// organization is, then Make this account an organization or the kind and club strips (a brand has no club strip, and its review notice
/// under the kind), any club notices beside them, About and Contact
/// with the note that it's public, and Stop being an organization in a section of its own. Save is in a bottom `SaveBar` naming what
/// changed, and leaving with changes asks first (`unsavedEditor`). The words and when each is offered are Kotlin's (`OrganizationSettingsTexts`,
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
        // Read so that each keystroke redraws the save bar, whose lines and condition read the Kotlin fields SwiftUI doesn't observe.
        let _ = (about.text, contact.text)
        ContentStateView(state.content, errorKind: .LoadOrganization, retry: { send(OrganizationSettingsEvent.Retry.shared) }) {
            form.saveBar(changes: state, shown: state.showsSaveBar) { send(OrganizationSettingsEvent.Save.shared) }
        }
        .unsavedEditor(title: Text(OrganizationSettingsTexts.shared.title), form: state)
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
                // "Your name is reserved" (identity/reserved-names) takes the intro's place (DESIGN.md "Notices"): the account's name
                // will show as its handle, with Edit profile.
                if let load = state.content.data as? OrganizationSettingsLoad, let title = load.noticeTitle, let body = load.noticeBody {
                    NoticeCard(title: title, line: body, framed: false) {
                        AppSecondaryButton(load.noticeAction) { send(OrganizationSettingsEvent.EditProfile.shared) }
                    }
                } else {
                    Text(state.intro).font(.subheadline).foregroundStyle(.secondary)
                }
                if !state.declared {
                    AppButton(texts.declare) { send(OrganizationSettingsEvent.Declare.shared) }
                }
            }
            FormErrorSection(state.error)
            if state.declared {
                Section {
                    ChoiceStripRow(
                        title: Text(texts.kindLabel), summary: Text(texts.kind(kind: state.kind)),
                        options: texts.kindOptions.elements(as: ChoiceOption.self), selected: state.kind, enabled: !state.saving,
                        isOpen: .strip("kind", of: $open)
                    ) { send(OrganizationSettingsEvent.KindChanged(kind: $0)) }
                    // A brand names no club and applies for nothing (clubs/organization-accounts): no club strip or link note.
                    if state.showsClub {
                        ChoiceStripRow(
                            title: Text(texts.clubLabel), summary: Text(state.clubName),
                            options: state.clubOptions.elements(as: ChoiceOption.self), selected: state.clubKey, enabled: !state.saving,
                            isOpen: .strip("club", of: $open), help: texts.clubHelp,
                            note: state.clubs.elements(as: OrganizationClubChoice.self).isEmpty ? texts.noClubs : state.linkNote
                        ) { send(OrganizationSettingsEvent.ClubChanged(club: texts.clubOf(key: $0))) }
                    }
                }
                if let notice = state.brandNotice {
                    brandNotice(notice)
                }
                ForEach(state.clubNotices.elements(as: OrganizationClubNotice.self), id: \.club) { notice in
                    clubNotice(notice)
                }
                Section {
                    AppTextField(label: texts.about, model: about, state: state.about, layout: .multiline)
                    AppTextField(label: texts.contact, model: contact, state: state.contact, layout: .row)
                } footer: {
                    Text(texts.publicNote)
                }
                // The organizations this one verifies (clubs/delegated-verification), offered only while a trust lets it vouch.
                if state.offersVerifiedOrganizations {
                    Section {
                        AppListRow(Text(VouchTexts.shared.title), summary: state.verifiedOrganizationsLine.map { Text($0) }) {
                            send(OrganizationSettingsEvent.OpenVerifiedOrganizations.shared)
                        }
                    }
                }
                if state.stored {
                    Section {
                        Button(role: .destructive) {
                            send(OrganizationSettingsEvent.Undeclare.shared)
                        } label: {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(texts.undeclare)
                                Text(texts.undeclareLine).font(.footnote).foregroundStyle(Color.secondary)
                            }
                        }
                        .disabled(state.saving)
                    }
                }
            }
        }
    }

    /// A brand's review notice (clubs/organization-accounts): where its review stands and what comes next, as the Compose page's banner.
    private func brandNotice(_ notice: BrandNotice) -> some View {
        Section {
            VStack(alignment: .leading, spacing: 4) {
                Text(notice.title).font(.subheadline.weight(.semibold))
                Text(notice.body).font(.footnote).foregroundStyle(.secondary)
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
