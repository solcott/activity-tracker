import SwiftUI

/// Choosing one of the athlete's items to mount on the page's item from today, or to replace a component with (gear/gear-components):
/// each by its name and kind, or that none can be mounted; New item adds one first. Titled by Kotlin (`GearPageTexts.pickerTitle`), as
/// the shared sheet is, with Cancel and New item in its own bar.
struct MountSheet: View {
    let picker: GearMountPicker
    let send: (any GearEvent) -> Void

    var body: some View {
        NavigationStack {
            list
                .navigationTitle(Text(GearPageTexts.shared.pickerTitle(picker: picker)))
                .navigationBarTitleDisplayMode(.inline)
                .appToolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button(.actionCancel) { send(GearEvent.DismissMount.shared) }
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        Button(.gearMountNew) { send(GearEvent.MountNew.shared) }
                    }
                }
        }
    }

    @ViewBuilder private var list: some View {
        let candidates = picker.candidates.elements(as: GearMountCandidate.self)
        // None to mount is said only once the athlete's items are read.
        if case .content = ContentShown.Companion.shared.of(state: picker.items, errorKind: .LoadGear).sealedType(), candidates.isEmpty {
            EmptyMessage(.gearMountNone, fillsPage: true, lines: .leading)
        } else {
            List {
                ContentStateRows(picker.items, errorKind: .LoadGear) {
                    send(GearEvent.RetryMount.shared)
                } content: {
                    EmptyView()
                }
                OpenGroup(top: 0) {
                    ForEach(candidates, id: \.rkey) { candidate in
                        AppItemRow(
                            Text(verbatim: candidate.name), lines: [Text(GearPageTexts.shared.candidateLine(candidate: candidate))],
                            opens: { send(GearEvent.ChooseMount(rkey: candidate.rkey)) }
                        ) {
                            EmptyView()
                        }
                    }
                }
            }
            .openPage()
        }
    }
}

/// The day a component's mount ends (gear/gear-components): a calendar from `firstDay`, the day after it went on, showing `initialDay`
/// (today, or the first day when that is later), both Kotlin's (`GearState.unmountFirstDay`, `unmountInitialDay`). The pick is kept here
/// until Unmount sends it, as the shared dialog confirms; Cancel sends nothing but the dismissal.
struct UnmountSheet: View {
    let firstDay: KotlinLocalDate
    let initialDay: KotlinLocalDate
    let send: (any GearEvent) -> Void
    /// The day chosen so far; `initialDay` until the athlete picks one.
    @State private var picked: KotlinLocalDate?
    @Environment(\.calendar) private var calendar

    var body: some View {
        NavigationStack {
            DatePicker(
                selection: .day(picked ?? initialDay, in: calendar) { picked = $0 }, in: .days(from: firstDay, in: calendar),
                displayedComponents: .date
            ) {
                Text(.gearComponentUnmount)
            }
            .datePickerStyle(.graphical)
            .padding()
            .frame(maxHeight: .infinity, alignment: .top)
            .navigationTitle(Text(.gearComponentUnmount))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(.actionCancel) { send(GearEvent.DismissUnmount.shared) }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(.gearComponentUnmount) {
                        send(GearEvent.ConfirmUnmount(date: picked ?? initialDay))
                    }
                }
            }
        }
        .presentationDetents([.medium, .large])
    }
}

#if DEBUG
    #Preview("Mount sheet") {
        SamplePages(Samples.gearVariants.compactMapValues(\.picker)) { picker in
            MountSheet(picker: picker, send: { _ in })
        }
    }

    #Preview("Unmount date") {
        UnmountSheet(
            firstDay: KotlinLocalDate(year: 2026, month: 7, day: 2), initialDay: KotlinLocalDate(year: 2026, month: 11, day: 11),
            send: { _ in })
    }
#endif
