import SwiftUI

extension View {
    /// The theme's like colour (`LikeColor`, the shared theme's amber) while `on`, a liked or reposted state, else `off`.
    func likeTint(_ on: Bool, off: Color = .secondary) -> some View {
        foregroundStyle(on ? Color(.like) : off)
    }
}
