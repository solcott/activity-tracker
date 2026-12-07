import SwiftUI

/// A day the athlete may leave unset, as a grouped form's row (a birthdate, the day gear was got, when a closed trail reopens): `label`,
/// then the day written out (Kotlin's `shown`), which opens a calendar in a popover, and Clear; or, while it's unset, a calendar button
/// that opens it. The calendar offers past days up to today, or with `future` today and later. It is the system's `DatePicker`; picking a
/// day closes it.
struct OptionalDayRow: View {
    let label: LocalizedStringResource
    /// The day, written out; nil while it's unset.
    let shown: (any AppText)?
    let day: KotlinLocalDate?
    let chooseLabel: LocalizedStringResource
    let clearLabel: LocalizedStringResource
    let pick: (KotlinLocalDate) -> Void
    let clear: () -> Void
    var future = false

    @State private var picking = false
    @Environment(\.clock) private var clock
    @Environment(\.calendar) private var calendar

    var body: some View {
        HStack(spacing: 12) {
            Text(label).frame(maxWidth: .infinity, alignment: .leading)
            if let shown {
                Button {
                    picking = true
                } label: {
                    Text(shown)
                }
                .accessibilityHint(Text(chooseLabel))
                AppIconButton(.clear, label: clearLabel, action: clear).foregroundStyle(.secondary)
            } else {
                AppIconButton(.calendar, label: chooseLabel) { picking = true }
            }
        }
        // Each button takes only its own taps, not the whole row's.
        .buttonStyle(.borderless)
        .popover(isPresented: $picking) {
            calendarPicker
                .datePickerStyle(.graphical)
                .padding()
                .frame(minWidth: 320)
                .presentationCompactAdaptation(.popover)
        }
    }

    @ViewBuilder private var calendarPicker: some View {
        let selection = Binding<Date>.day(day, otherwise: clock.date, in: calendar) { picked in
            picking = false
            pick(picked)
        }
        if future {
            DatePicker(selection: selection, in: calendar.startOfDay(for: clock.date)..., displayedComponents: .date) { Text(label) }
        } else {
            DatePicker(selection: selection, in: ...clock.date, displayedComponents: .date) { Text(label) }
        }
    }
}
