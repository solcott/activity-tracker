import SwiftUI

extension Binding where Value == Int {
    /// A picker's selection as the index of the option Kotlin says is chosen (`isChosen`; the first when none is), and a pick handed
    /// the option at the index picked, so a picker of Kotlin's options tags each by its index.
    static func chosenIndex<Option>(
        in options: [Option], isChosen: @escaping (Option) -> Bool, pick: @escaping (Option) -> Void
    ) -> Binding<Int> {
        Binding(get: { options.firstIndex(where: isChosen) ?? 0 }, set: { pick(options[$0]) })
    }
}
