import Testing
import UIKit

@testable import ActivityTracker

/// The duration's three wheels: each pick reads them all, and a pick coming back from the state never pulls one that has moved on.
@MainActor
struct DurationWheelsTests {
    @Test func aTimeIsItsThreeWheels() {
        #expect(DurationWheels.rows(3 * 3600 + 7 * 60 + 9) == [3, 7, 9])
        #expect(DurationWheels.seconds([0, 52, 30]) == 3150)
    }

    @Test func aPickReadsEveryWheelAsItStands() {
        var picked: [Int64] = []
        let coordinator = DurationWheels(seconds: 0, names: ["Hours", "Minutes", "Seconds"]) { picked.append($0) }.makeCoordinator()
        let picker = UIPickerView()
        picker.dataSource = coordinator
        picker.delegate = coordinator
        // Both have stopped before the state answers the first.
        picker.selectRow(52, inComponent: 1, animated: false)
        coordinator.pickerView(picker, didSelectRow: 52, inComponent: 1)
        picker.selectRow(30, inComponent: 2, animated: false)
        coordinator.pickerView(picker, didSelectRow: 30, inComponent: 2)
        #expect(picked == [3120, 3150])
        coordinator.follow(3120, in: picker)
        #expect(picker.selectedRow(inComponent: 2) == 30)
        coordinator.follow(3150, in: picker)
        #expect(picker.selectedRow(inComponent: 1) == 52)
    }

    @Test func theLongestIsWhole() {
        var picked: [Int64] = []
        let coordinator = DurationWheels(seconds: 0, names: ["Hours", "Minutes", "Seconds"]) { picked.append($0) }.makeCoordinator()
        let picker = UIPickerView()
        picker.dataSource = coordinator
        picker.delegate = coordinator
        picker.selectRow(720, inComponent: 0, animated: false)
        picker.selectRow(5, inComponent: 1, animated: false)
        coordinator.pickerView(picker, didSelectRow: 5, inComponent: 1)
        #expect(picked == [2_592_000])
    }

    @Test func aTimeSetElsewhereIsNews() {
        var echo = PickEcho(shown: 60)
        let unchanged = echo.isNews(60)
        #expect(!unchanged)
        echo.sent(120)
        let own = echo.isNews(120)
        #expect(!own)
        let other = echo.isNews(300)
        #expect(other)
    }
}
