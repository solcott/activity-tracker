import SwiftUI

/// The upload queue (data/upload-queue), drawn from the states `UploadsPresenter` publishes: Clear in the bar; the last action's
/// failure; the athlete's and the server's pauses and the time left; the item uploading now, the athlete's own items, each import's
/// group, the finished items and the other refused changes, each item with Send again and Cancel where it has them; and the system's
/// alert before cancelling. Each is a group on the open page (`openPage`). What it says and when each control shows or can be used are
/// Kotlin's (`UploadsTexts`, `UploadImportTexts`, `UploadsState`), shared with the Compose page; the day words are read on the
/// environment's `clock`.
struct UploadsView: View {
    let state: UploadsState
    @Environment(\.clock) private var clock

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadUploads, retry: { send(UploadsEvent.Retry.shared) }) {
            if let queue = state.queue { list(queue) }
        }
        .pageTitle(Text(.uploadsTitle)) { clear }
        .alert(
            Text(.uploadsCancelTitle),
            isPresented: .shown(state.confirmingCancel != nil) { send(UploadsEvent.Dismiss.shared) },
            presenting: state.confirmingCancel
        ) { rkey in
            Button(.uploadsCancelConfirm, role: .destructive) { send(UploadsEvent.ConfirmCancel(rkey: rkey)) }
            Button(.uploadsKeep, role: .cancel) {}
        } message: { _ in
            Text(.uploadsCancelMessage)
        }
        .alert(
            Text(.uploadsCancelRestTitle),
            isPresented: .shown(state.confirmingCancelRest != nil) { send(UploadsEvent.Dismiss.shared) },
            presenting: state.confirmingCancelRest
        ) { batchId in
            Button(.uploadsCancelRest, role: .destructive) { send(UploadsEvent.ConfirmCancelRest(batchId: batchId)) }
            Button(.uploadsKeep, role: .cancel) {}
        } message: { _ in
            Text(UploadsTexts.shared.cancelRestMessage(state: state))
        }
    }

    private func list(_ queue: UploadQueueView) -> some View {
        List {
            RefreshStatusView(state: state.content, errorKind: .LoadUploads) { send(UploadsEvent.Retry.shared) }
                .listStatusRow()
            ListErrorRow(state.error)
            banners(queue)
            if let current = queue.current {
                group {
                    itemRow(current)
                } heading: {
                    SectionHeader(Text(.uploadsUploadingNow))
                }
            }
            if !queue.own.isEmpty {
                group {
                    ForEach(queue.own, id: \.id) { itemRow($0) }
                } heading: {
                    SectionHeader(Text(.uploadsYours))
                }
            }
            ForEach(queue.imports, id: \.id) { group in importSection(group) }
            if !queue.finished.isEmpty {
                group {
                    ForEach(queue.finished, id: \.id) { itemRow($0) }
                } heading: {
                    SectionHeader(Text(.uploadsFinished))
                }
            }
            if !queue.refusedOther.isEmpty {
                group {
                    ForEach(queue.refusedOther, id: \.holdKey) { changeRow($0) }
                } heading: {
                    SectionHeader(Text(.uploadsRefusedOther))
                }
            }
            if queue.isEmpty {
                EmptyMessage(.uploadsEmpty)
                    .listStatusRow()
            }
        }
        .openPage()
    }

    private func group(@ViewBuilder _ content: () -> some View, @ViewBuilder heading: () -> some View) -> some View {
        OpenGroup(top: PageRhythm.groupGap, content: content, heading: heading)
    }

    /// The pauses, the time left, the changes counted but not listed, and where uploads go on, as one section when any shows.
    @ViewBuilder private func banners(_ queue: UploadQueueView) -> some View {
        let serverPaused = UploadsTexts.shared.serverPaused(state: state, now: clock.now, zone: clock.kotlinZone)
        let timeLeft = UploadsTexts.shared.timeLeft(state: state)
        let routeCopies = UploadsTexts.shared.routeCopies(queue: queue)
        let otherChanges = UploadsTexts.shared.otherChanges(queue: queue)
        let counts = routeCopies != nil || otherChanges != nil
        if state.importsPaused || state.showsPauseImports || serverPaused != nil || timeLeft != nil || counts || state.isOpenOnly {
            OpenGroup(top: 8) {
                if state.importsPaused {
                    HStack {
                        Text(.uploadsImportsPaused).frame(maxWidth: .infinity, alignment: .leading)
                        AppSecondaryButton(.uploadsResumeImports, small: true) { send(UploadsEvent.ResumeImports.shared) }
                            .disabled(state.changingPause)
                    }
                    .openQuiet()
                } else if state.showsPauseImports {
                    AppSecondaryButton(.uploadsPauseImports, small: true) { send(UploadsEvent.PauseImports.shared) }
                        .disabled(state.changingPause)
                        .openQuiet()
                }
                if let serverPaused { note(clock.text(serverPaused)) }
                if let timeLeft { note(Text(timeLeft)) }
                if let routeCopies { note(Text(routeCopies)) }
                if let otherChanges { note(Text(otherChanges)) }
                if state.isOpenOnly { note(Text(.uploadsOpenOnly)) }
            }
        }
    }

    /// An import (data/upload-queue, An import leads with its count): its name and when it was saved, how many are uploaded with a bar,
    /// what needs the athlete (refused rides with Send again, skipped ones and why), its progress by month, its activities (the first
    /// 20 until Show all, then its finished ones), and Cancel the rest last.
    @ViewBuilder private func importSection(_ group: UploadImport) -> some View {
        let texts = UploadImportTexts.shared
        self.group {
            importHeader(group).openQuiet()
            if texts.showsNeedsYou(group: group) {
                subheading(.uploadsNeedsYou)
                if let skipped = texts.skipped(group: group) {
                    Text(skipped).font(.footnote).foregroundStyle(.secondary).openQuiet()
                }
                ForEach(texts.needsYou(group: group), id: \.id) { itemRow($0) }
            }
            if texts.showsByMonth(group: group) {
                subheading(.uploadsByMonth)
                ForEach(texts.months(group: group), id: \.month) { month in
                    VStack(alignment: .leading, spacing: 4) {
                        HStack {
                            Text(texts.monthName(month: month)).font(.subheadline)
                            Spacer()
                            Text(texts.monthState(month: month)).font(.subheadline)
                                .foregroundStyle(month.hasRefused ? AnyShapeStyle(.error) : AnyShapeStyle(.secondary))
                        }
                        ProgressView(value: Double(month.fraction)).tint(.primary)
                    }
                    .openQuiet()
                }
            }
            if state.showsActivitiesHeading(group: group) {
                subheading(.uploadsImportActivities)
            }
            ForEach(state.listedLive(group: group), id: \.id) { itemRow($0) }
            if state.showsShowAll(group: group) {
                ActionRow(texts.showAll(group: group)) { send(UploadsEvent.ShowAll(batchId: group.id)) }
            }
            ForEach(group.finished, id: \.id) { itemRow($0) }
            if state.offersCancelRest(group: group) {
                ActionRow(Text(.uploadsCancelRest), role: .destructive) { send(UploadsEvent.CancelRest(batchId: group.id)) }
                    .disabled(state.isBusy(key: group.id))
                    .accessibilityLabel(Text(texts.cancelRest(group: group)))
            }
        } heading: {
            SectionHeader(Text(texts.source(source: group.source)))
        }
    }

    private func importHeader(_ group: UploadImport) -> some View {
        let texts = UploadImportTexts.shared
        return VStack(alignment: .leading, spacing: 4) {
            clock.text(texts.saved(group: group, now: clock.now, zone: clock.kotlinZone)).font(.subheadline).foregroundStyle(.secondary)
            if let save = texts.saveStatus(group: group) {
                Text(save).font(.subheadline).foregroundStyle(
                    group.save is ImportSaveStopped ? AnyShapeStyle(.error) : AnyShapeStyle(.primary))
            }
            // The count leads, larger than its label, over a bar in ink: a status, never the accent.
            HStack(alignment: .firstTextBaseline, spacing: 6) {
                Text(texts.uploadedCount(group: group)).font(.title2.weight(.semibold)).monospacedDigit()
                Text(texts.uploadedOf(group: group)).font(.subheadline).foregroundStyle(.secondary)
            }
            .accessibilityElement(children: .combine)
            ProgressView(value: Double(texts.fraction(group: group))).tint(.primary)
        }
    }

    private func itemRow(_ item: UploadItem) -> some View {
        let name = UploadsTexts.shared.itemName(item: item, zone: clock.kotlinZone)
        let busy = item.uri?.rkey.map { state.isBusy(key: $0) } ?? false
        return UploadRow(
            name: clock.string(name), detail: Text(UploadsTexts.shared.state(item: item)), refused: item.state == .Refused,
            opens: state.opens(item: item) ? item.uri.map { uri in { send(UploadsEvent.OpenActivity(uri: uri.value)) } } : nil
        ) {
            if let rkey = item.uri?.rkey {
                if state.offersSendAgain(item: item) { sendAgain(name, rkey: rkey, busy: busy) }
                if state.offersSignInAgain(item: item) { signInAgain(name) }
                if state.offersCancel(item: item) { cancel(name, rkey: rkey, busy: busy) }
            }
        }
    }

    private func changeRow(_ change: RejectedChange) -> some View {
        let name = UploadsTexts.shared.changeName(change: change, zone: clock.kotlinZone)
        let busy = state.isBusy(key: change.holdKey)
        return UploadRow(
            name: clock.string(name), detail: Text(UploadsTexts.shared.changeState(change: change)), refused: true, opens: nil
        ) {
            // Held until a new session sends it: nothing to retry or discard here (auth/permission-sets).
            if change.needsSignIn {
                signInAgain(name)
            } else {
                sendAgain(name, rkey: change.holdKey, busy: busy)
                cancel(name, rkey: change.holdKey, busy: busy)
            }
        }
    }

    private func sendAgain(_ name: any AppText, rkey: String, busy: Bool) -> some View {
        AppTextButton(.uploadsSendAgain) { send(UploadsEvent.SendAgain(rkey: rkey)) }
            .disabled(busy)
            .accessibilityLabel(clock.text(UploadsTexts.shared.sendAgain(name: name)))
    }

    private func signInAgain(_ name: any AppText) -> some View {
        AppTextButton(.actionSignInAgain) { send(UploadsEvent.SignInAgain.shared) }
            .accessibilityLabel(clock.text(UploadsTexts.shared.signInAgain(name: name)))
    }

    private func cancel(_ name: any AppText, rkey: String, busy: Bool) -> some View {
        AppTextButton(.uploadsCancel) { send(UploadsEvent.Cancel(rkey: rkey)) }
            .disabled(busy)
            .accessibilityLabel(clock.text(UploadsTexts.shared.cancel(name: name)))
    }

    private func note(_ text: Text) -> some View {
        text.font(.subheadline).foregroundStyle(.secondary).fixedSize(horizontal: false, vertical: true).openInsets(vertical: 4).openQuiet()
    }

    /// What names some of an import's rows.
    private func subheading(_ text: LocalizedStringResource) -> some View {
        Text(text).font(.subheadline.weight(.semibold)).accessibilityAddTraits(.isHeader).openInsets(top: 20, bottom: 4).openQuiet()
    }

    /// Clear, once the queue has loaded: unavailable with nothing finished and while clearing.
    @ViewBuilder private var clear: some View {
        if state.showsClear {
            AppTextButton(.uploadsClear) { send(UploadsEvent.ClearFinished.shared) }
                .disabled(!state.canClear)
                .accessibilityLabel(Text(.uploadsClearDescription))
        }
    }

    private func send(_ event: any UploadsEvent) {
        state.eventSink(event)
    }
}

/// One item of the queue: its name, and its state under it (red when refused), opening its activity when it can, with its actions at the
/// trailing end outside the row's own button, as `AppItemRow` keeps them.
private struct UploadRow<Actions: View>: View {
    let name: String
    let detail: Text
    let refused: Bool
    let opens: (() -> Void)?
    @ViewBuilder let actions: Actions

    var body: some View {
        HStack(spacing: 12) {
            if let opens {
                Button(action: opens) { labels.contentShape(Rectangle()) }.buttonStyle(.plain)
            } else {
                labels
            }
            actions
        }
    }

    private var labels: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(verbatim: name).foregroundStyle(.primary)
            detail.font(.subheadline).foregroundStyle(refused ? AnyShapeStyle(.error) : AnyShapeStyle(.secondary))
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
    }
}

#if DEBUG
    #Preview("Uploads") {
        SamplePages(Samples.uploads) { state in NavigationStack { UploadsView(state: state) } }
            .environment(\.clock, Samples.clock)
    }
#endif
