import SwiftUI
import UIKit

/// Hours, minutes and seconds as one system wheel picker. SwiftUI's `Picker` holds one wheel, and three of them lose a pick: the second to
/// stop would build the time from the others as last drawn. This reads all three as they stand, and VoiceOver reads each by its name.
struct DurationWheels: UIViewRepresentable {
    static let maxHours = Int(EntryFields.Companion.shared.MAX_HOURS)

    /// The space the system leaves beside its wheels.
    static let inset: CGFloat = 16

    let seconds: Int64
    /// The hours', minutes' and seconds' wheels, to VoiceOver.
    let names: [String]
    let onPick: (Int64) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    func makeUIView(context: Context) -> UIPickerView {
        let picker = UIPickerView()
        picker.dataSource = context.coordinator
        picker.delegate = context.coordinator
        // Its wheels are drawn, and take touches, past its own edges otherwise.
        picker.clipsToBounds = true
        context.coordinator.show(seconds, in: picker, animated: false)
        return picker
    }

    func updateUIView(_ picker: UIPickerView, context: Context) {
        context.coordinator.wheels = self
        picker.isUserInteractionEnabled = context.environment.isEnabled
        context.coordinator.follow(seconds, in: picker)
    }

    func sizeThatFits(_ proposal: ProposedViewSize, uiView: UIPickerView, context: Context) -> CGSize? {
        proposal.replacingUnspecifiedDimensions(by: uiView.intrinsicContentSize)
    }

    /// A time as the rows of its three wheels, and back.
    static func rows(_ seconds: Int64) -> [Int] { [Int(seconds / 3600), Int(seconds % 3600 / 60), Int(seconds % 60)] }

    static func seconds(_ rows: [Int]) -> Int64 { rows.reduce(0) { $0 * 60 + Int64($1) } }

    final class Coordinator: NSObject, UIPickerViewDataSource, UIPickerViewDelegate, UIPickerViewAccessibilityDelegate {
        var wheels: DurationWheels
        private var echo: PickEcho

        init(_ wheels: DurationWheels) {
            self.wheels = wheels
            echo = PickEcho(shown: wheels.seconds)
        }

        func show(_ seconds: Int64, in picker: UIPickerView, animated: Bool) {
            for (wheel, row) in DurationWheels.rows(seconds).enumerated() { picker.selectRow(row, inComponent: wheel, animated: animated) }
        }

        func follow(_ seconds: Int64, in picker: UIPickerView) {
            if echo.isNews(seconds) { show(seconds, in: picker, animated: true) }
        }

        func numberOfComponents(in pickerView: UIPickerView) -> Int { wheels.names.count }

        func pickerView(_ pickerView: UIPickerView, numberOfRowsInComponent component: Int) -> Int {
            component == 0 ? DurationWheels.maxHours + 1 : 60
        }

        func pickerView(_ pickerView: UIPickerView, titleForRow row: Int, forComponent component: Int) -> String? {
            row.formatted(.number.grouping(.never))
        }

        func pickerView(_ pickerView: UIPickerView, didSelectRow row: Int, inComponent component: Int) {
            let read = DurationWheels.seconds(wheels.names.indices.map(pickerView.selectedRow(inComponent:)))
            // 720 hours is the most, so its minutes and seconds go back to 0.
            let picked = min(read, EntryFields.Companion.shared.MAX_SECONDS)
            if picked != read { show(picked, in: pickerView, animated: true) }
            echo.sent(picked)
            wheels.onPick(picked)
        }

        func pickerView(_ pickerView: UIPickerView, accessibilityLabelForComponent component: Int) -> String? { wheels.names[component] }
    }
}

/// Tells a time set elsewhere from the picker's own picks coming back, which mustn't pull a wheel that has moved on since.
struct PickEcho {
    private var shown: Int64
    private var pending: [Int64] = []

    init(shown: Int64) { self.shown = shown }

    mutating func sent(_ value: Int64) { pending.append(value) }

    /// Whether `value`, as the state has it now, is one the wheels don't show yet.
    mutating func isNews(_ value: Int64) -> Bool {
        if let index = pending.lastIndex(of: value) {
            pending.removeSubrange(...index)
            shown = value
            return false
        }
        // Still the state from before the picks.
        guard value != shown else { return false }
        pending = []
        shown = value
        return true
    }
}
