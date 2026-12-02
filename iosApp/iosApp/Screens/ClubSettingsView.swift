import SwiftUI

/// Manage club (clubs/club-page, design D9), drawn from the states `ClubSettingsPresenter` publishes: Profile, Access, Join requests,
/// Members & roles, Rules, Activity Tracker access and, for owners, Hand over the club, each shown only to the roles that can change
/// it (`ClubSettingsState`'s gates). Each change is saved at once; a failure shows at the top with the earlier value back in place.
struct ClubSettingsView: View {
    let state: ClubSettingsState
    @State private var name: TextFieldModel
    @State private var about: TextFieldModel
    @State private var ruleTitle: TextFieldModel
    @State private var ruleText: TextFieldModel

    init(state: ClubSettingsState) {
        self.state = state
        _name = State(initialValue: TextFieldModel(state.name))
        _about = State(initialValue: TextFieldModel(state.about))
        _ruleTitle = State(initialValue: TextFieldModel(state.ruleTitle))
        _ruleText = State(initialValue: TextFieldModel(state.ruleText))
    }

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadClub, retry: { send(ClubSettingsEvent.Retry.shared) }) {
            form
        }
        .navigationTitle(Text(.clubManage))
        .navigationBarTitleDisplayMode(.inline)
        .confirmationDialog(handOverTitle, isPresented: handingOver, titleVisibility: .visible) {
            Button {
                send(ClubSettingsEvent.ConfirmHandOver(stayAdmin: true))
            } label: {
                Text(.clubHandOverStay)
            }
            Button(role: .destructive) {
                send(ClubSettingsEvent.ConfirmHandOver(stayAdmin: false))
            } label: {
                Text(.clubHandOverLeave)
            }
            Button(role: .cancel) {
                send(ClubSettingsEvent.CancelHandOver.shared)
            } label: {
                Text(.actionCancel)
            }
        } message: {
            Text(.clubHandOverBody)
        }
        .alert(deleteTitle, isPresented: deleting) {
            Button(role: .destructive) {
                send(ClubSettingsEvent.ConfirmDelete.shared)
            } label: {
                Text(.clubDelete)
            }
            Button(role: .cancel) {
                send(ClubSettingsEvent.CancelDelete.shared)
            } label: {
                Text(.actionCancel)
            }
        } message: {
            Text(.clubDeleteBody)
        }
        .alert(Text(.clubAppAccessOffTitle), isPresented: turningAppAccessOff) {
            Button(role: .destructive) {
                send(ClubSettingsEvent.ConfirmAppAccessOff.shared)
            } label: {
                Text(.clubAppAccessOff)
            }
            Button(role: .cancel) {
                send(ClubSettingsEvent.CancelAppAccessOff.shared)
            } label: {
                Text(.actionCancel)
            }
        } message: {
            Text(.clubAppAccessOffBody)
        }
    }

    private var turningAppAccessOff: Binding<Bool> {
        Binding(get: { state.confirmingAppAccessOff }, set: { if !$0 { send(ClubSettingsEvent.CancelAppAccessOff.shared) } })
    }

    private var deleting: Binding<Bool> {
        Binding(get: { state.confirmingDelete }, set: { if !$0 { send(ClubSettingsEvent.CancelDelete.shared) } })
    }

    private var deleteTitle: Text {
        guard let club = state.view?.basic.displayName else { return Text(verbatim: "") }
        return Text(ClubSettingsTexts.shared.deleteTitle(club: club))
    }

    private var handingOver: Binding<Bool> {
        Binding(get: { state.handOverTo != nil }, set: { if !$0 { send(ClubSettingsEvent.CancelHandOver.shared) } })
    }

    private var handOverTitle: Text {
        guard let to = state.handOverTo, let club = state.view?.basic.displayName else { return Text(verbatim: "") }
        return Text(ClubSettingsTexts.shared.handOverTitle(club: club, member: to))
    }

    private var form: some View {
        let texts = ClubSettingsTexts.shared
        let busy = state.saving || !state.canAct
        return Form {
            RefreshStatusView(state: state.content, errorKind: .LoadClub) { send(ClubSettingsEvent.Retry.shared) }
                .listStatusRow()
            if !state.canAct {
                ClubSignInRows(signingIn: state.signingIn) { send(ClubSettingsEvent.SignInAsClub.shared) }
            }
            if let error = state.error {
                ErrorMessage(error).listStatusRow()
            }
            if let note = state.oneOwnerNote {
                Text(note).font(.footnote).foregroundStyle(.secondary).listStatusRow()
            }
            if state.canEditClub {
                Section {
                    AppTextField(label: .clubSettingsName, model: name, state: state.name, layout: .row)
                    AppTextField(label: .clubSettingsAbout, model: about, state: state.about, layout: .multiline)
                    AppButton(.clubSettingsSave, small: true) { send(ClubSettingsEvent.SaveProfile.shared) }
                        .disabled(!state.canSaveProfile || !state.canAct)
                    // Sports, home and photos, on Create club's strips.
                    AppListRow(Text(.clubEditProfile), summary: Text(.clubEditProfileSummary)) {
                        send(ClubSettingsEvent.EditProfile.shared)
                    }
                    .disabled(!state.canAct)
                } header: {
                    SectionHeader(.clubSettingsProfile)
                }
            }
            if state.canEditAccess {
                Section {
                    AppPickerRow(
                        String(localized: .clubSettingsVisibility),
                        selection: Binding(get: { state.visibility }, set: { send(ClubSettingsEvent.VisibilityChanged(visibility: $0)) }),
                        options: state.visibilities.elements(as: String.self)
                    ) { AppStrings.string(CreateClubTexts.shared.visibility(visibility: $0)) }
                    .disabled(busy)
                    AppPickerRow(
                        String(localized: .clubSettingsJoin),
                        selection: Binding(get: { state.joinPolicy }, set: { send(ClubSettingsEvent.JoinPolicyChanged(policy: $0)) }),
                        options: state.joinPolicies.elements(as: String.self)
                    ) { AppStrings.string(texts.joinPolicy(policy: $0)) }
                    .disabled(busy)
                    AppPickerRow(
                        String(localized: .createClubMembers),
                        selection: Binding(get: { state.membersPublic }, set: { send(ClubSettingsEvent.MembersPublicChanged(public: $0)) }),
                        options: [true, false]
                    ) { AppStrings.string(texts.membersVisibility(public: $0)) }
                    .disabled(busy)
                } header: {
                    SectionHeader(.clubSettingsAccess)
                }
            }
            requests
            members
            if state.canEditClub {
                rules(busy: busy)
            }
            if state.canEditAccess {
                Section {
                    Toggle(isOn: Binding(get: { state.appAccess }, set: { send(ClubSettingsEvent.AppAccessChanged(on: $0)) })) {
                        Text(.clubSettingsAppAccess)
                        Text(.clubSettingsAppAccessHelp)
                    }
                    .disabled(busy)
                }
            }
            if state.isOwner {
                handOver
            }
            if state.canDelete {
                Section {
                    Button(role: .destructive) {
                        send(ClubSettingsEvent.AskDelete.shared)
                    } label: {
                        Text(.clubDelete)
                    }
                    .disabled(state.saving)
                } footer: {
                    Text(.clubDeleteHelp)
                }
            }
        }
    }

    private var requests: some View {
        let requests = state.requests.elements(as: ClubJoinRequest.self)
        return Section {
            if requests.isEmpty {
                Text(.clubSettingsRequestsNone).foregroundStyle(.secondary)
            }
            ForEach(requests, id: \.requester.did.value) { request in
                AccountRow(request.requester, lines: state.message(request: request).map { [Text(verbatim: $0)] } ?? []) {
                    HStack(spacing: 8) {
                        AppTextButton(.clubSettingsDeny) { send(ClubSettingsEvent.Deny(did: request.requester.did.value)) }
                        AppButton(.clubSettingsApprove, small: true) { send(ClubSettingsEvent.Approve(did: request.requester.did.value)) }
                    }
                    .disabled(!state.canAct)
                }
            }
        } header: {
            SectionHeader(.clubSettingsRequests)
        }
    }

    private var members: some View {
        let members = state.members.elements(as: ClubMemberView.self)
        return Section {
            ForEach(members, id: \.actor.did.value) { member in
                let changes = state.roleOptions(member: member).elements(as: ClubRoleOption.self).map(\.change)
                AccountRow(member.actor) {
                    HStack(spacing: 8) {
                        if let role = ClubTexts.shared.role(roles: member.roles) {
                            MarkBadge(text: role)
                        }
                        if !changes.isEmpty {
                            Menu {
                                ForEach(changes, id: \.self) { change in
                                    Button(role: change == .Remove ? .destructive : nil) {
                                        send(ClubSettingsEvent.ChangeRole(did: member.actor.did.value, change: change))
                                    } label: {
                                        Text(ClubSettingsTexts.shared.roleChange(change: change))
                                    }
                                }
                            } label: {
                                Image(.more)
                            }
                        }
                    }
                }
            }
        } header: {
            SectionHeader(.clubSettingsMembers)
        }
    }

    private func rules(busy: Bool) -> some View {
        let rules = state.rules.elements(as: ClubRuleView.self)
        return Section {
            ForEach(Array(rules.enumerated()), id: \.element.uri) { index, rule in
                HStack(alignment: .top) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(verbatim: "\(index + 1). \(rule.title)").font(.subheadline.weight(.semibold))
                        Text(rule.text).foregroundStyle(.secondary)
                    }
                    Spacer()
                    Menu {
                        Button {
                            send(ClubSettingsEvent.EditRule(uri: rule.uri))
                        } label: {
                            Text(.clubSettingsEditRule)
                        }
                        if index > 0 {
                            Button {
                                send(ClubSettingsEvent.MoveRule(uri: rule.uri, up: true))
                            } label: {
                                Text(.clubSettingsMoveUp)
                            }
                        }
                        if index < rules.count - 1 {
                            Button {
                                send(ClubSettingsEvent.MoveRule(uri: rule.uri, up: false))
                            } label: {
                                Text(.clubSettingsMoveDown)
                            }
                        }
                        Button(role: .destructive) {
                            send(ClubSettingsEvent.DeleteRule(uri: rule.uri))
                        } label: {
                            Text(.clubSettingsDeleteRule)
                        }
                    } label: {
                        Image(.more)
                    }
                    .disabled(busy)
                }
            }
            AppTextField(label: .clubSettingsRuleTitle, model: ruleTitle, state: state.ruleTitle, layout: .row)
            AppTextField(label: .clubSettingsRuleText, model: ruleText, state: state.ruleText, layout: .multiline)
            HStack(spacing: 8) {
                if state.editingRule != nil {
                    AppTextButton(.actionCancel) { send(ClubSettingsEvent.CancelRuleEdit.shared) }
                }
                AppButton(state.editingRule != nil ? LocalizedStringResource.clubSettingsSaveRule : .clubSettingsAddRule, small: true) {
                    send(ClubSettingsEvent.AddRule.shared)
                }
                .disabled(!state.canAddRule || !state.canAct)
            }
        } header: {
            SectionHeader(.clubSettingsRules)
        }
    }

    @ViewBuilder
    private var handOver: some View {
        let candidates = state.handOverCandidates.elements(as: ClubMemberView.self)
        if !candidates.isEmpty {
            Section {
                ForEach(candidates, id: \.actor.did.value) { member in
                    AccountRow(member.actor, opens: { send(ClubSettingsEvent.HandOverTo(did: member.actor.did.value)) })
                }
            } header: {
                SectionHeader(.clubSettingsHandOver)
            } footer: {
                Text(.clubSettingsHandOverHelp)
            }
        }
    }

    private func send(_ event: any ClubSettingsEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Manage club") {
        SamplePages(Samples.clubSettings) { state in NavigationStack { ClubSettingsView(state: state) } }
    }

    #Preview("By role") {
        SamplePages(Samples.clubSettingsVariants) { state in NavigationStack { ClubSettingsView(state: state) } }
    }
#endif
