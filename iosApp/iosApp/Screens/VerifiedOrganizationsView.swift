import SwiftUI

/// Verified organizations (clubs/delegated-verification), drawn from the states `VerifiedOrganizationsPresenter` publishes, as the
/// Compose page lays it out: what the scope covers, the search with each match allowed or dimmed with why, then, with nothing typed,
/// the organizations verified, a stale one flagged with Verify again where that mends it, each with Revoke. Picking a match or Verify
/// again opens the confirm sheet; Revoke asks first. Every word and rule is Kotlin's (`VouchTexts`, `VerifiedOrganizationsState`).
struct VerifiedOrganizationsView: View {
    let state: VerifiedOrganizationsState
    @State private var query: TextFieldModel

    init(state: VerifiedOrganizationsState) {
        self.state = state
        _query = State(initialValue: TextFieldModel(state.query))
    }

    var body: some View {
        // The search is the system's field in the bar (DESIGN.md "Settings search"), offered once Kotlin knows the scope.
        if state.scope != nil {
            page
                .searchable(text: query.binding, placement: .navigationBarDrawer(displayMode: .always), prompt: Text(state.searchLabel))
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .follows(query, state: state.query)
        } else {
            page
        }
    }

    private var page: some View {
        List {
            if let scope = state.scopeLine {
                Section {
                    Text(scope).font(.subheadline).foregroundStyle(.secondary).listStatusRow()
                }
            }
            ListErrorRow(state.error)
            if state.searching {
                results
            } else {
                vouches
            }
        }
        .listStyle(.insetGrouped)
        .pageTitle(Text(state.title))
        .sheet(item: draftBinding) { identified in
            ConfirmVouchSheet(draft: identified.draft, state: state)
        }
        .alert(
            Text(VouchTexts.shared.revokeTitle), isPresented: revokeBinding, presenting: state.revoking
        ) { _ in
            Button(role: .destructive) {
                send(VerifiedOrganizationsEvent.Revoke.shared)
            } label: {
                Text(VouchTexts.shared.revoke)
            }
            Button(role: .cancel) {
                send(VerifiedOrganizationsEvent.CancelRevoke.shared)
            } label: {
                Text(VouchTexts.shared.cancel)
            }
        } message: { _ in
            if let body = state.revokeBody { Text(body) }
        }
    }

    /// The matches for what's typed: none while the search failed, whose failure shows with Try again.
    private var results: some View {
        PagedRows(
            state.results, items: state.shownResults.elements(as: Vouchable.self), errorKind: .SearchVouchable,
            id: { $0.organization.did.value }, retry: { send(VerifiedOrganizationsEvent.RetrySearch.shared) }, loadMore: {},
            rows: true
        ) { found in
            let reason = state.reason(found: found)
            let org = found.organization
            let name = state.nameOf(found: found)
            AppItemRow(
                Text(verbatim: name), lines: [Text(reason ?? VouchTexts.shared.memberLine(org: org))],
                opens: reason == nil ? { send(VerifiedOrganizationsEvent.Pick(found: found)) } : nil
            ) {
                ClubAvatar(did: org.did.value, name: name, avatar: org.avatar)
            } trailing: {
                EmptyView()
            }
            .opacity(reason == nil ? 1 : 0.6)
        } empty: {
            EmptyMessage(VouchTexts.shared.searchEmpty)
        }
    }

    /// "You verify", then each vouch with its flag and actions, a page at a time.
    private var vouches: some View {
        PagedRows(
            state.vouches, items: state.vouches.items.compactMap { $0 as? OwnVouch }, errorKind: .LoadVouches,
            id: { $0.subject.value }, retry: { send(VerifiedOrganizationsEvent.Retry.shared) },
            loadMore: { send(VerifiedOrganizationsEvent.LoadMore.shared) }, rows: true
        ) {
            SectionHeader(VouchTexts.shared.listTitle)
        } row: { vouch in
            row(vouch)
        } empty: {
            EmptyMessage(VouchTexts.shared.listEmpty)
        }
    }

    private func row(_ vouch: OwnVouch) -> some View {
        let name = state.nameOf(vouch: vouch)
        var lines = [Text(state.rowLine(vouch: vouch))]
        if let flag = state.flag(vouch: vouch) {
            // A stale vouch is a state, not a failure: ink, as D2's paused chip (DESIGN.md "Status Is Ink").
            lines.append(Text(flag).foregroundStyle(.primary))
        }
        return AppItemRow(
            Text(verbatim: name), lines: lines,
            opens: { send(VerifiedOrganizationsEvent.Open(did: vouch.subject.value, isClub: vouch.isClub)) }
        ) {
            ClubAvatar(did: vouch.subject.value, name: name, avatar: vouch.avatar)
        } trailing: {
            Menu {
                if state.canVerifyAgain(vouch: vouch) {
                    Button {
                        send(VerifiedOrganizationsEvent.VerifyAgain(vouch: vouch))
                    } label: {
                        Text(VouchTexts.shared.verifyAgain)
                    }
                }
                Button(role: .destructive) {
                    send(VerifiedOrganizationsEvent.AskRevoke(vouch: vouch))
                } label: {
                    Text(VouchTexts.shared.revoke)
                }
            } label: {
                Image(AppIcon.more).accessibilityLabel(Text(VouchTexts.shared.more(name: name)))
            }
            .disabled(state.saving)
        }
    }

    private var draftBinding: Binding<IdentifiedDraft?> {
        Binding(
            get: { state.draft.map(IdentifiedDraft.init) },
            set: { if $0 == nil { send(VerifiedOrganizationsEvent.CancelDraft.shared) } })
    }

    private var revokeBinding: Binding<Bool> {
        Binding(get: { state.revoking != nil }, set: { if !$0 { send(VerifiedOrganizationsEvent.CancelRevoke.shared) } })
    }

    private func send(_ event: any VerifiedOrganizationsEvent) {
        state.eventSink(event)
    }
}

/// The draft the confirm sheet shows, keyed by who it verifies.
private struct IdentifiedDraft: Identifiable {
    let draft: VouchDraft
    var id: String { draft.subject }
}

/// The confirm sheet: the name, handle and kind as they'll be written, the relation, and for a root the kinds the organization may
/// verify in turn, under a note that the vouch is recorded as it is now.
private struct ConfirmVouchSheet: View {
    let draft: VouchDraft
    let state: VerifiedOrganizationsState

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Text(VouchTexts.shared.confirmNote).font(.subheadline).foregroundStyle(.secondary)
                    LabeledContent {
                        Text(verbatim: draft.name)
                    } label: {
                        Text(VouchTexts.shared.confirmName)
                    }
                    LabeledContent {
                        Text(verbatim: "@\(draft.handle)")
                    } label: {
                        Text(VouchTexts.shared.confirmHandle)
                    }
                    LabeledContent {
                        Text(draft.kindText)
                    } label: {
                        Text(VouchTexts.shared.confirmKind)
                    }
                }
                Section {
                    let relations = draft.relations.elements(as: String.self)
                    Picker(selection: relationBinding) {
                        ForEach(relations, id: \.self) { relation in
                            Text(draft.relationText(relation: relation)).tag(relation)
                        }
                    } label: {
                        Text(VouchTexts.shared.confirmRelation)
                    }
                    .pickerStyle(.segmented)
                } header: {
                    SectionHeader(VouchTexts.shared.confirmRelation)
                }
                let kinds = draft.delegateKinds.elements(as: String.self)
                if !kinds.isEmpty {
                    Section {
                        ForEach(kinds, id: \.self) { kind in
                            Toggle(isOn: mayVouchBinding(kind)) { Text(draft.mayVerifyText(kind: kind)) }
                        }
                    }
                }
            }
            .navigationTitle(Text(draft.title))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button {
                        state.eventSink(VerifiedOrganizationsEvent.CancelDraft.shared)
                    } label: {
                        Text(VouchTexts.shared.cancel)
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button {
                        state.eventSink(VerifiedOrganizationsEvent.Confirm.shared)
                    } label: {
                        Text(VouchTexts.shared.confirm)
                    }
                    .disabled(!state.canConfirm)
                }
            }
        }
        .presentationDetents([.medium, .large])
        // The presenter keeps the draft while the vouch saves, so a swipe down then would close the sheet over a draft still open.
        .interactiveDismissDisabled(state.saving)
    }

    private var relationBinding: Binding<String> {
        Binding(get: { draft.relation }, set: { state.eventSink(VerifiedOrganizationsEvent.SetRelation(relation: $0)) })
    }

    private func mayVouchBinding(_ kind: String) -> Binding<Bool> {
        Binding(
            get: { draft.mayVouches(kind: kind) },
            set: { state.eventSink(VerifiedOrganizationsEvent.SetMayVouch(kind: kind, on: $0)) })
    }
}

#if DEBUG
    #Preview("Verified organizations") {
        SamplePages(Samples.verifiedOrganizations) { state in NavigationStack { VerifiedOrganizationsView(state: state) } }
    }

    #Preview("Verified organizations, beyond loading") {
        SamplePages(Samples.verifiedOrganizationsVariants) { state in NavigationStack { VerifiedOrganizationsView(state: state) } }
    }
#endif
