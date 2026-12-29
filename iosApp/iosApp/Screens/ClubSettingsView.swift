import SwiftUI

/// Manage club (clubs/club-page, redesign-club-management), drawn from the states `ClubSettingsPresenter` publishes. Owners and admins
/// choose between People and Club with a segmented control; a moderator sees People alone. People: the lilac banner of how many wait,
/// each join request as a decision card (as the Inbox's), the invites waiting with Revoke and Invite people, and the members with their
/// role and a menu of only the changes the viewer may make, filtered once there are 20. Club: the profile row opening Edit club profile,
/// Access (owners), Rules in a strip whose rules open a sheet, Features, and Ownership (owners). Each change is saved at once; a failed
/// one shows under its area with the earlier value back in place.
struct ClubSettingsView: View {
    let state: ClubSettingsState
    @State private var open: String?
    @State private var memberFilter: TextFieldModel
    @State private var ruleTitle: TextFieldModel
    @State private var ruleText: TextFieldModel

    init(state: ClubSettingsState) {
        self.state = state
        _memberFilter = State(initialValue: TextFieldModel(state.memberFilter))
        _ruleTitle = State(initialValue: TextFieldModel(state.ruleTitle))
        _ruleText = State(initialValue: TextFieldModel(state.ruleText))
    }

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadClub, retry: { send(ClubSettingsEvent.Retry.shared) }) {
            form
        }
        .pageTitle(Text(ClubSettingsTexts.shared.title(club: state.view)))
        .sheet(isPresented: ruleSheet) { ruleSheetContent }
        .sheet(isPresented: choosingHandOver) { handOverSheet }
        .domainSetupSheet(state.stewardship?.setup, send: send)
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

    private var ruleSheet: Binding<Bool> {
        .shown(state.ruleSheetOpen) { send(ClubSettingsEvent.CancelRuleEdit.shared) }
    }

    private var choosingHandOver: Binding<Bool> {
        .shown(state.choosingHandOver) { send(ClubSettingsEvent.CancelHandOver.shared) }
    }

    private var turningAppAccessOff: Binding<Bool> {
        .shown(state.confirmingAppAccessOff) { send(ClubSettingsEvent.CancelAppAccessOff.shared) }
    }

    private var deleting: Binding<Bool> {
        .shown(state.confirmingDelete) { send(ClubSettingsEvent.CancelDelete.shared) }
    }

    private var deleteTitle: Text {
        guard let club = state.view else { return Text(verbatim: "") }
        return Text(ClubSettingsTexts.shared.deleteTitle(club: club))
    }

    private var handingOver: Binding<Bool> {
        .shown(state.handOverTo != nil) { send(ClubSettingsEvent.CancelHandOver.shared) }
    }

    private var handOverTitle: Text {
        guard let to = state.handOverTo, let club = state.view else { return Text(verbatim: "") }
        return Text(ClubSettingsTexts.shared.handOverTitle(club: club, member: to))
    }

    private var form: some View {
        let texts = ClubSettingsTexts.shared
        return Form {
            RefreshStatusView(state: state.content, errorKind: .LoadClub) { send(ClubSettingsEvent.Retry.shared) }
                .listStatusRow()
            if state.offersParts {
                Picker(selection: partBinding) {
                    ForEach(state.parts.elements(as: ClubSettingsPartOption.self), id: \.part) { option in
                        Text(texts.part(part: option.part)).tag(option.part)
                    }
                } label: {
                    EmptyView()
                }
                .segmentedChoice()
                .listRowBackground(Color.clear)
                .listRowInsets(EdgeInsets())
            }
            if !state.canAct {
                ClubSignInRows(signingIn: state.signingIn) { send(ClubSettingsEvent.SignInAsClub.shared) }
            }
            if let error = state.pageError {
                ErrorMessage(error).listStatusRow()
            }
            if state.onlyOwner {
                Section {
                    NoticeCard(title: texts.oneOwnerTitle, line: texts.oneOwnerLine, framed: false)
                }
            }
            switch state.shownPart {
            case .Club:
                if state.canEditClub { profile }
                if state.offersVerifiedOrganizations { verifiedOrganizations }
                if state.canEditAccess { access }
                if state.canEditClub {
                    rules
                    features
                }
                if let stewardship = state.stewardship {
                    ClubStewardshipSection(section: stewardship, send: send)
                }
                if state.isOwner { ownership }
            default:
                requests
                invites
                members
            }
        }
    }

    private var partBinding: Binding<ClubSettingsPart> {
        Binding(get: { state.shownPart }, set: { send(ClubSettingsEvent.ViewChosen(part: $0)) })
    }

    /// What failed in `area`, under it (design D4).
    @ViewBuilder private func areaError(_ area: ClubSettingsArea) -> some View {
        if let error = state.errorIn(area: area) {
            ErrorMessage(error, layout: .row)
        }
    }

    // MARK: People

    /// The banner of how many wait, then each request as its own decision card under one heading, as the Inbox's: the person, their
    /// message (or "Wants to join"), then Decline bordered and Approve at the trailing end.
    @ViewBuilder private var requests: some View {
        let texts = ClubSettingsTexts.shared
        let requests = state.requests.elements(as: ClubJoinRequest.self)
        let count = Int32(requests.count)
        // Reports waiting lead, over the join requests' banner (clubs/club-moderation), Review opening the club's review.
        if state.showsReportsBanner {
            let moderation = ClubModerationTexts.shared
            let reports = state.reportsWaiting
            Section {
                WaitingBannerRow(
                    number: moderation.toReviewNumber(count: reports), label: moderation.toReviewLabel(count: reports),
                    spoken: moderation.toReview(count: reports), action: moderation.review
                ) { send(ClubSettingsEvent.Review.shared) }
            }
        }
        if state.showsNoRequests {
            Section {
                Text(texts.noRequests).foregroundStyle(.secondary)
            } header: {
                SectionHeader(texts.requestsTitle(count: 0))
            }
        } else if !requests.isEmpty {
            Section {
                WaitingBannerRow(
                    number: texts.waitingNumber(count: count), label: texts.waitingLabel(count: count), spoken: texts.waiting(count: count))
            }
        }
        ForEach(Array(requests.enumerated()), id: \.element.requester.did.value) { index, request in
            let did = request.requester.did.value
            Section {
                DecisionCard(
                    enabled: state.canAct, decline: texts.decline, primary: texts.approve, asks: texts.asks(request: request),
                    onDecline: { send(ClubSettingsEvent.Deny(did: did)) }, onPrimary: { send(ClubSettingsEvent.Approve(did: did)) }
                ) {
                    PersonRow(request.requester, status: state.isBanned(request: request) ? ClubModerationTexts.shared.bannedBadge : nil)
                }
            } header: {
                if index == 0 { SectionHeader(texts.requestsTitle(count: count)) }
            }
        }
        if let error = state.requestsError {
            Section {
                ErrorMessage(error, layout: .row, retry: retry)
            }
        }
    }

    /// The invites sent as the club that wait for an answer, each with Revoke, under a heading whose trailing link opens Invite people.
    private var invites: some View {
        let texts = ClubSettingsTexts.shared
        let invites = state.invites.elements(as: SentClubInvite.self)
        return Section {
            if invites.isEmpty {
                Text(texts.noInvites).foregroundStyle(.secondary)
            }
            ForEach(invites, id: \.invitee.did.value) { invite in
                PersonRow(invite.invitee) {
                    AppSecondaryButton(texts.revoke, small: true) { send(ClubSettingsEvent.Revoke(did: invite.invitee.did.value)) }
                        .disabled(!state.canRevoke(invite: invite))
                }
            }
        } header: {
            SectionHeader(
                texts.invitesTitle(count: Int32(invites.count)),
                trailing: {
                    AppTextButton(texts.invitePeople) { send(ClubSettingsEvent.InvitePeople.shared) }
                        .disabled(!state.canAct)
                })
        }
    }

    /// The members, the viewer first, each with their role and a menu of only the changes the viewer may make, under a filter once there
    /// are 20.
    @ViewBuilder private var members: some View {
        let all = state.members.elements(as: ClubMemberView.self)
        let shown = state.shownMembers.elements(as: ClubMemberView.self)
        if let error = state.membersError {
            Section {
                ErrorMessage(error, layout: .row, retry: retry)
            }
        }
        // Until the members are read there is no count to head them with.
        if state.membersRead {
            memberRows(all: all, shown: shown)
        }
    }

    private func memberRows(all: [ClubMemberView], shown: [ClubMemberView]) -> some View {
        let texts = ClubSettingsTexts.shared
        return Section {
            if state.offersMemberFilter {
                AppTextField(
                    label: texts.memberFilterHint, model: memberFilter, state: state.memberFilter, hint: Text(texts.memberFilterHint))
            }
            if shown.isEmpty && !all.isEmpty {
                Text(texts.noMembersMatch).foregroundStyle(.secondary)
            }
            ForEach(shown, id: \.actor.did.value) { member in
                let changes = state.roleOptions(member: member).elements(as: ClubRoleOption.self).map(\.change)
                PersonRow(member.actor, badge: texts.memberBadge(member: member, viewer: state.viewer)) {
                    if !changes.isEmpty {
                        Menu {
                            ForEach(changes, id: \.self) { change in
                                Button(role: change == .Remove ? .destructive : nil) {
                                    send(ClubSettingsEvent.ChangeRole(did: member.actor.did.value, change: change))
                                } label: {
                                    Text(texts.roleChange(change: change))
                                }
                            }
                        } label: {
                            Image(.more)
                        }
                        .accessibilityLabel(Text(texts.memberActions(member: member)))
                        .disabled(!state.canAct)
                    }
                }
            }
        } header: {
            SectionHeader(texts.membersTitle(count: Int32(all.count)))
        }
    }

    // MARK: Club

    /// One row naming the club, its sports and home, opening Edit club profile (design D3, D5).
    @ViewBuilder private var profile: some View {
        if let club = state.view {
            Section {
                AppListRow(
                    Text(verbatim: club.basic.displayName),
                    summary: ClubSettingsTexts.shared.profileLine(club: club).map { Text($0) }
                ) {
                    send(ClubSettingsEvent.EditProfile.shared)
                }
                .disabled(!state.canAct)
            } header: {
                SectionHeader(.clubSettingsProfile)
            }
        }
    }

    /// The organizations the club verifies (clubs/delegated-verification): one row saying what its scope covers.
    private var verifiedOrganizations: some View {
        Section {
            // The heading names the page, so the row says what the club verifies rather than repeating it.
            AppListRow(Text(state.verifiedOrganizationsLine ?? VouchTexts.shared.title), summary: nil) {
                send(ClubSettingsEvent.OpenVerifiedOrganizations.shared)
            }
        } header: {
            SectionHeader(VouchTexts.shared.title)
        }
    }

    /// Who can find it and who can join, as choice strips, then Show members to anyone and Show this club in Activity Tracker. Owners only.
    private var access: some View {
        let texts = ClubSettingsTexts.shared
        let busy = state.saving || !state.canAct
        return Section {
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
                SettingSwitchRow(
                    title: Text(CreateClubTexts.shared.membersShown), isOn: state.membersShown, enabled: !busy,
                    note: Text(CreateClubTexts.shared.membersShownLine)
                ) { send(ClubSettingsEvent.MembersShownChanged(shown: $0)) }
            }
            SettingSwitchRow(
                title: Text(.clubSettingsAppAccess), isOn: state.appAccess, enabled: !busy, note: Text(.clubSettingsAppAccessHelp)
            ) { send(ClubSettingsEvent.AppAccessChanged(on: $0)) }
            areaError(.Access)
        } header: {
            SectionHeader(.clubSettingsAccess)
        }
    }

    /// A strip saying how many rules and where they show, opening to the rules, each opening its sheet, and Add rule (design D3).
    private var rules: some View {
        let texts = ClubSettingsTexts.shared
        let rules = state.rules.elements(as: ClubRuleView.self)
        let busy = state.saving || !state.canAct
        return Section {
            DisclosureGroup(isExpanded: .strip("rules", of: $open)) {
                ForEach(Array(rules.enumerated()), id: \.element.uri) { index, rule in
                    HStack(alignment: .top) {
                        Button {
                            send(ClubSettingsEvent.EditRule(uri: rule.uri))
                        } label: {
                            ClubRuleLines(rule: rule, index: index)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        ClubRuleMenu(
                            rule: rule, index: index, canMoveUp: state.canMoveUp(index: Int32(index)),
                            canMoveDown: state.canMoveDown(index: Int32(index)), send: send)
                    }
                    .disabled(busy)
                }
                AppTextButton(.clubSettingsAddRule) { send(ClubSettingsEvent.NewRule.shared) }
                    .disabled(busy)
            } label: {
                StripLabel(Text(texts.rulesTitle(count: Int32(rules.count))), summary: Text(texts.rulesLine))
            }
            .stripMotion(open)
            areaError(.Rules)
        } header: {
            SectionHeader(.clubSettingsRules)
        }
    }

    /// Discussions as a switch saying whether it's on; it only turns on, for a club made before it (design D3).
    @ViewBuilder private var features: some View {
        if let on = state.discussionsOn {
            Section {
                SettingSwitchRow(
                    title: Text(.clubSettingsDiscussions), isOn: on, enabled: state.canTurnOnDiscussions,
                    note: ClubSettingsTexts.shared.discussionsLine(on: state.discussionsOn).map { Text($0) }
                ) { if $0 { send(ClubSettingsEvent.TurnOnDiscussions.shared) } }
                areaError(.Features)
            } header: {
                SectionHeader(.clubSettingsFeatures)
            }
        } else if let error = state.discussionsError {
            Section {
                ErrorMessage(error, layout: .row, retry: retry)
                areaError(.Features)
            } header: {
                SectionHeader(.clubSettingsFeatures)
            }
        }
    }

    /// Hand over, opening its picker, and Delete club in the error colour, opening its confirmation. Owners only.
    private var ownership: some View {
        let texts = ClubSettingsTexts.shared
        return Section {
            AppListRow(Text(texts.handOver), summary: Text(texts.handOverLine)) {
                send(ClubSettingsEvent.AskHandOver.shared)
            }
            .disabled(!state.canHandOver)
            if state.canDelete {
                Button(role: .destructive) {
                    send(ClubSettingsEvent.AskDelete.shared)
                } label: {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(.clubDelete)
                        Text(texts.deleteLine).font(.footnote).foregroundStyle(.secondary)
                    }
                }
                .disabled(state.saving)
            }
            areaError(.Ownership)
        } header: {
            SectionHeader(.clubSettingsOwnership)
        }
    }

    // MARK: Sheets

    /// Adding or editing a rule: its title and text, with Cancel and Save in the bar.
    private var ruleSheetContent: some View {
        NavigationStack {
            Form {
                AppTextField(label: .clubSettingsRuleTitle, model: ruleTitle, state: state.ruleTitle, layout: .row)
                AppTextField(label: .clubSettingsRuleText, model: ruleText, state: state.ruleText, layout: .multiline)
            }
            .navigationTitle(Text(ClubSettingsTexts.shared.ruleSheetTitle(editing: state.editingRule != nil)))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button {
                        send(ClubSettingsEvent.CancelRuleEdit.shared)
                    } label: {
                        Text(.actionCancel)
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button {
                        send(ClubSettingsEvent.SaveRule.shared)
                    } label: {
                        Text(.actionSave)
                    }
                    .disabled(!state.canSaveRule)
                }
            }
        }
    }

    /// Who the club can go to: its other members, each opening the confirmation.
    private var handOverSheet: some View {
        NavigationStack {
            List {
                Section {
                    ForEach(state.handOverCandidates.elements(as: ClubMemberView.self), id: \.actor.did.value) { member in
                        PersonRow(member.actor, opens: { send(ClubSettingsEvent.HandOverTo(did: member.actor.did.value)) })
                    }
                } footer: {
                    Text(.clubSettingsHandOverHelp)
                }
            }
            .navigationTitle(Text(.clubSettingsHandOver))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button {
                        send(ClubSettingsEvent.CancelHandOver.shared)
                    } label: {
                        Text(.actionCancel)
                    }
                }
            }
        }
    }

    private func retry() {
        send(ClubSettingsEvent.Retry.shared)
    }

    private func send(_ event: any ClubSettingsEvent) {
        state.eventSink(event)
    }
}

/// A rule's "…" menu: move it up or down where it can go, or delete it. Named to VoiceOver by the rule ("Actions for 1. Be kind").
struct ClubRuleMenu: View {
    let rule: ClubRuleView
    let index: Int
    let canMoveUp: Bool
    let canMoveDown: Bool
    let send: (any ClubSettingsEvent) -> Void

    var body: some View {
        Menu {
            if canMoveUp {
                Button {
                    send(ClubSettingsEvent.MoveRule(uri: rule.uri, up: true))
                } label: {
                    Text(.clubSettingsMoveUp)
                }
            }
            if canMoveDown {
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
            AppIconLabel(.more)
        }
        .accessibilityLabel(Text(ClubSettingsTexts.shared.ruleActions(rule: rule, index: Int32(index))))
    }
}

#if DEBUG
    #Preview("Manage club") {
        SamplePages(Samples.clubSettings) { state in NavigationStack { ClubSettingsView(state: state) } }
    }

    #Preview("By role and part") {
        SamplePages(Samples.clubSettingsVariants) { state in NavigationStack { ClubSettingsView(state: state) } }
    }
#endif
