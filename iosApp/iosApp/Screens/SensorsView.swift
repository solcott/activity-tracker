import SwiftUI

/// Sensors (record/sensors): the phone's paired Bluetooth sensors, a group per kind with the paired one's state line and Forget, then the
/// scan (its button, Looking with a spinner, what it heard nearest first, or nothing found with Look again), and a notice with the system's
/// settings while Bluetooth is off or refused. Settings' page, or Record's sheet (`state.sheet`) with its own bar and Done. The words and
/// when each part shows are Kotlin's (`SensorsTexts`, `SensorsState`), shared with the Compose page. iOS asks for Bluetooth by itself when
/// the first scan starts.
struct SensorsView: View {
    let state: SensorsState

    var body: some View {
        if state.sheet {
            NavigationStack {
                list
                    .navigationTitle(Text(SensorsTexts.shared.title))
                    .navigationBarTitleDisplayMode(.inline)
                    .appToolbar {
                        ToolbarItem(placement: .confirmationAction) {
                            Button(.actionDone) { send(SensorsEvent.Close.shared) }
                        }
                    }
            }
        } else {
            list.pageTitle(Text(SensorsTexts.shared.title))
        }
    }

    private var list: some View {
        List {
            if let notice = state.notice {
                Section {
                    NoticeCard(
                        title: SensorsTexts.shared.noticeTitle(notice: notice), line: SensorsTexts.shared.noticeLine(notice: notice),
                        framed: false
                    ) {
                        // iOS opens only the app's own settings, where Bluetooth is allowed, never Bluetooth itself.
                        if notice == .NotAllowed {
                            AppSecondaryButton(SensorsTexts.shared.openSettings) { openSettings() }
                        }
                    }
                }
            }
            ForEach(state.groups.elements(as: SensorGroup.self), id: \.kind) { group in
                Section {
                    groupRows(group)
                } header: {
                    SectionHeader(Text(SensorsTexts.shared.kind(kind: group.kind)))
                } footer: {
                    if group == state.groups.elements(as: SensorGroup.self).last {
                        Text(SensorsTexts.shared.footer)
                    }
                }
            }
        }
    }

    @ViewBuilder private func groupRows(_ group: SensorGroup) -> some View {
        if let paired = group.paired {
            // The state line goes under the name, so it never squeezes beside Forget.
            AppItemRow(
                Text(SensorsTexts.shared.pairedName(kind: group.kind, row: paired)),
                lines: [Text(SensorsTexts.shared.pairedLine(row: paired))],
                leading: { EmptyView() }
            ) {
                AppSecondaryButton(SensorsTexts.shared.forget, small: true) { send(SensorsEvent.Forget(kind: group.kind)) }
            }
        }
        ForEach(group.found.elements(as: FoundSensorRow.self), id: \.identifier) { found in
            Button {
                send(SensorsEvent.Choose(kind: group.kind, identifier: found.identifier))
            } label: {
                Text(SensorsTexts.shared.foundName(kind: group.kind, row: found)).foregroundStyle(.primary)
            }
        }
        switch group.scan {
        case .Looking:
            ProgressLine(SensorsTexts.shared.looking(kind: group.kind))
                .accessibilityElement(children: .combine)
        case .Ended:
            if group.found.size == 0 {
                Text(SensorsTexts.shared.nothingFound(kind: group.kind)).foregroundStyle(.secondary)
            }
            Button {
                look(group)
            } label: {
                Text(SensorsTexts.shared.lookAgain)
            }.disabled(!state.canLook)
        default:
            Button {
                look(group)
            } label: {
                Text(SensorsTexts.shared.look(group: group))
            }.disabled(!state.canLook)
        }
    }

    private func look(_ group: SensorGroup) {
        send(SensorsEvent.Look(kind: group.kind))
    }

    /// The app's page in the system's Settings, where Bluetooth is allowed; iOS has no page for Bluetooth itself to open.
    private func openSettings() {
        if let url = URL(string: UIApplication.openSettingsURLString) {
            UIApplication.shared.open(url)
        }
    }

    private func send(_ event: any SensorsEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Sensors") {
        SamplePages(Samples.sensors) { state in NavigationStack { SensorsView(state: state) } }
    }
#endif
