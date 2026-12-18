import SwiftUI

extension View {
    /// The ground of a control floating over a map (Back, Recenter, the camera, the sport over Record's map): iOS 26's Liquid Glass, as the
    /// system's own map controls are, and the regular material before it, so every floating control reads the same over any map. Snapshots
    /// draw the material (`\.liveGlass` off), since glass blurs a backdrop drawn apart from the view.
    func floatingControl<S: Shape>(in shape: S) -> some View {
        modifier(FloatingControl(shape: shape))
    }
}

private struct FloatingControl<S: Shape>: ViewModifier {
    let shape: S
    @Environment(\.liveGlass) private var liveGlass

    func body(content: Content) -> some View {
        if #available(iOS 26, *), liveGlass {
            content.glassEffect(.regular.interactive(), in: shape)
        } else {
            content.background(.regularMaterial, in: shape).shadow(color: .black.opacity(0.12), radius: 3, y: 1)
        }
    }
}
