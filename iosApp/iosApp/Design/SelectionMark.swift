import SwiftUI

/// Whether something is picked, as a circle: filled with a check when it is, with a dash when part of it is (a category with some of its
/// types), or empty. It is tinted, the empty circle muted in `emptyStyle`; `onPhoto` draws it white on the app's colour with a shadow, to
/// read over a picture.
struct SelectionMark: View {
    enum Selection {
        case none, partial, all
    }

    private let selection: Selection
    private let emptyStyle: HierarchicalShapeStyle
    private let onPhoto: Bool

    init(_ selection: Selection, emptyStyle: HierarchicalShapeStyle = .tertiary) {
        self.selection = selection
        self.emptyStyle = emptyStyle
        onPhoto = false
    }

    /// A photo's mark, picked or not (a trail report's photos to keep).
    init(onPhoto selected: Bool) {
        selection = selected ? .all : .none
        emptyStyle = .tertiary
        onPhoto = true
    }

    var body: some View {
        let image = Image(systemName: symbol)
        if onPhoto {
            image.symbolRenderingMode(.palette).foregroundStyle(.white, Color.accentColor).shadow(radius: 1)
        } else {
            image.foregroundStyle(selection == .none ? AnyShapeStyle(emptyStyle) : AnyShapeStyle(.tint))
        }
    }

    private var symbol: String {
        switch selection {
        case .all: "checkmark.circle.fill"
        case .partial: "minus.circle.fill"
        case .none: "circle"
        }
    }
}
