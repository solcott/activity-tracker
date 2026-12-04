import SwiftUI

/// Manage club (clubs/club-page, design D9), drawn from the states `ClubSettingsPresenter` publishes: Profile, Access, Join requests,
/// Members & roles, Rules, Activity Tracker access and, for owners, Hand over the club, each shown only to the roles that can change
/// it (`ClubSettingsState`'s gates). Profile and Access are strips, one open at a time on the page, the access choices each with what
/// it means; each join request is a decision card, as the Inbox's. Each change is saved at once; a failure shows at the top with the
/// earlier value back in place.
struct ClubSettingsView: View {
    let state: ClubSettingsState
    @State private var open: String?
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
        .pageTitle(Text(.clubManage))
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
        .shown(state.confirmingAppAccessOff) { send(ClubSettingsEvent.CancelAppAccessOff.shared) }
    }

    private var deleting: Binding<Bool> {
        .shown(state.confirmingDelete) { send(ClubSettingsEvent.CancelDelete.shared) }
    }

    private var deleteTitle: Text {
        guard let club = state.view?.basic.displayName else { return Text(verbatim: "") }
        return Text(ClubSettingsTexts.shared.deleteTitle(club: club))
    }

    private var handingOver: Binding<Bool> {
        .shown(state.handOverTo != nil) { send(ClubSettingsEvent.CancelHandOver.shared) }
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
            if state.onlyOwner {
                Section {
                    NoticeCard(title: texts.oneOwnerTitle, line: texts.oneOwnerLine, framed: false)
                }
            }
            if state.canEditClub {
                Section {
                    DisclosureGroup(isExpanded: .strip("profile", of: $open)) {
                        AppTextField(label: .clubSettingsName, model: name, state: state.name, layout: .row)
                        AppTextField(label: .clubSettingsAbout, model: about, state: state.about, layout: .multiline)
                        AppButton(.clubSettingsSave, small: true) { send(ClubSettingsEvent.SaveProfile.shared) }
                            .disabled(!state.canSaveProfile || !state.canAct)
                    } label: {
                        StripLabel(Text(texts.nameAndDescription), summary: Text(verbatim: name.text))
                    }
                    .stripMotion(open)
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
                    ChoiceStripRow(
                        title: Text(.clubSettingsVisibility),
                        summary: Text(CreateClubTexts.shared.visibility(visibility: state.visibility)),
                        options: state.visibilityOptions.elements(as: ChoiceOption.self), selected: state.visibility, enabled: !busy,
                        isOpen: .strip("visibility", of: $open)
                    ) { send(ClubSettingsEvent.VisibilityChanged(visibility: $0)) }
                    ChoiceStripRow(
                        title: Text(.clubSettingsJoin), summary: Text(texts.joinPolicy(policy: state.joinPolicy)),
                        options: texts.joinOptions.elements(as: ChoiceOption.self), selected: state.joinPolicy, enabled: !busy,
                        isOpen: .strip("join", of: $open)
                    ) { send(ClubSettingsEvent.JoinPolicyChanged(policy: $0)) }
                    // For a Public or Unlisted club only, saved at once.
                    if state.offersMembersShown {
                        Toggle(
                            isOn: Binding(get: { state.membersShown }, set: { send(ClubSettingsEvent.MembersShownChanged(shown: $0)) })
                        ) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(CreateClubTexts.shared.membersShown)
                                Text(CreateClubTexts.shared.membersShownLine).font(.footnote).foregroundStyle(.secondary)
                            }
                        }
                        .tint(.accentColor)
                        .disabled(busy)
                    }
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
                    // The outlined destructive pill on its own, not a row (DESIGN.md "Buttons").
                    AppDestructiveButton(.clubDelete, small: true) { send(ClubSettingsEvent.AskDelete.shared) }
                        .disabled(state.saving)
                        .listRowBackground(Color.clear)
                        .listRowInsets(EdgeInsets())
                } footer: {
                    Text(.clubDeleteHelp)
                }
            }
        }
    }

    /// The heading over each request as its own decision card, as the Inbox's: the person, their message (or "Wants to join"), then
    /// Deny bordered and Approve, the card's one prominent action, at the trailing end.
    @ViewBuilder private var requests: some View {
        let requests = state.requests.elements(as: ClubJoinRequest.self)
        if requests.isEmpty {
            Section {
                Text(.clubSettingsRequestsNone).foregroundStyle(.secondary)
            } header: {
                SectionHeader(.clubSettingsRequests)
            }
        }
        ForEach(Array(requests.enumerated()), id: \.element.requester.did.value) { index, request in
            let did = request.requester.did.value
            Section {
                PersonRow(request.requester)
                Text(ClubSettingsTexts.shared.asks(request: request))
                HStack(spacing: 8) {
                    Spacer()
                    AppSecondaryButton(.clubSettingsDeny, small: true) { send(ClubSettingsEvent.Deny(did: did)) }
                    AppButton(.clubSettingsApprove, small: true) { send(ClubSettingsEvent.Approve(did: did)) }
                }
                .disabled(!state.canAct)
            } header: {
                if index == 0 { SectionHeader(.clubSettingsRequests) }
            }
        }
    }

    private var members: some View {
        let members = state.members.elements(as: ClubMemberView.self)
        return Section {
            ForEach(members, id: \.actor.did.value) { member in
                let changes = state.roleOptions(member: member).elements(as: ClubRoleOption.self).map(\.change)
                PersonRow(member.actor, badge: ClubTexts.shared.role(roles: member.roles)) {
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
                        Text(ClubPageTexts.shared.ruleHeading(index: Int32(index), title: rule.title)).font(.subheadline.weight(.semibold))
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
                AppButton(ClubSettingsTexts.shared.ruleAction(editing: state.editingRule != nil), small: true) {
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
                    PersonRow(member.actor, opens: { send(ClubSettingsEvent.HandOverTo(did: member.actor.did.value)) })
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
