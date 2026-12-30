import SwiftUI
import UIKit

/// Runs `body` with `animation`, or with none when the viewer has turned on Reduce Motion: the map's camera, a scroll to a section or a
/// sheet's detent then moves at once instead of gliding there. Every animated state change in a screen goes through this rather than
/// `withAnimation`, as `Strip` does for a strip's body.
@MainActor
func withMotion<Result>(_ animation: Animation? = .default, _ body: () throws -> Result) rethrows -> Result {
    try withAnimation(UIAccessibility.isReduceMotionEnabled ? nil : animation, body)
}

/// `withMotion`, running `completion` once the change has settled, or at once with Reduce Motion on.
@MainActor
func withMotion(_ animation: Animation, _ body: () -> Void, completion: @escaping () -> Void) {
    guard !UIAccessibility.isReduceMotionEnabled else {
        body()
        completion()
        return
    }
    withAnimation(animation, completionCriteria: .logicallyComplete, body, completion: completion)
}

extension View {
    /// `animation(_:value:)`, with no animation while Reduce Motion is on.
    func motionAnimation<Value: Equatable>(_ animation: Animation?, value: Value) -> some View {
        modifier(MotionAnimation(animation: animation, value: value))
    }
}

private struct MotionAnimation<Value: Equatable>: ViewModifier {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let animation: Animation?
    let value: Value

    func body(content: Content) -> some View {
        content.animation(reduceMotion ? nil : animation, value: value)
    }
}
