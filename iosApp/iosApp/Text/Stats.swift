import SwiftUI

/// How stats read for one athlete: their unit system, which a view passes to Kotlin's `StatText` (dev/shared-display-text,
/// ui/number-format) and reads through `AppStrings`. A view takes it from the environment, where the signed-in session puts the
/// athlete's.
struct Stats: @unchecked Sendable {
    // Unchecked because Kotlin's enum isn't declared Sendable in Swift; it is a plain value.
    let units: UnitSystem
}

extension EnvironmentValues {
    /// The signed-in athlete's stats formatting. Metric until a session provides theirs, as in the shared UI.
    @Entry var stats = Stats(units: .Metric)
}

/// The names of things the app shows by a token, each with what it shows for one the app has no string for. Kotlin's `LabelText`
/// chooses; this reads the strings.
enum Labels {
    static func sport(_ sport: String) -> String { AppStrings.string(LabelText.shared.sport(sport: sport)) }
}
