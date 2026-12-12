import Nuke
import SwiftUI

/// You's tab as the athlete's photo (ui/app-shell, DESIGN.md "App shells"): round, and ringed in Ridgeline Violet with a 1-point gap
/// when the tab is chosen. A tab's label takes only an image, which the bar tints as a template, so the photo is drawn into a `UIImage`
/// first and kept in its own colours (`.alwaysOriginal`), at the screen's scale and redrawn when the appearance or the choice changes.
/// With no photo, or until it loads, the tab keeps the person icon.
enum YouTabImage {
    /// The tab bar's icon size, in points.
    static let size: CGFloat = 26

    @MainActor static func render(_ photo: UIImage, selected: Bool, scale: CGFloat) -> UIImage? {
        let renderer = ImageRenderer(content: YouTabAvatar(photo: photo, selected: selected))
        renderer.scale = scale
        return renderer.uiImage?.withRenderingMode(.alwaysOriginal)
    }

    /// The athlete's photo at tab size, from Nuke's pipeline (and its cache), or nil for no photo or one that won't load.
    static func load(_ url: String?, scale: CGFloat) async -> UIImage? {
        guard let request = RemoteImages.request(for: url, maxSize: CGSize(width: size, height: size), scale: scale) else { return nil }
        return try? await ImagePipeline.shared.image(for: request)
    }
}

/// The drawn avatar: the photo filling a circle, or, chosen, a smaller circle inside a 2-point ring.
struct YouTabAvatar: View {
    let photo: UIImage
    let selected: Bool

    var body: some View {
        let size = YouTabImage.size
        ZStack {
            Image(uiImage: photo)
                .resizable()
                .scaledToFill()
                .frame(width: selected ? size - 6 : size, height: selected ? size - 6 : size)
                .clipShape(Circle())
            if selected {
                Circle().strokeBorder(ShellColors.selected, lineWidth: 2)
            }
        }
        .frame(width: size, height: size)
    }
}

/// You's tab label: "You" over the athlete's photo, drawn by `YouTabImage`, or the person icon while there is none.
struct YouTabLabel: View {
    let title: any AppText
    let photo: UIImage?
    let selected: Bool
    @Environment(\.displayScale) private var scale
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        Label {
            Text(title)
        } icon: {
            if let photo, let image = YouTabImage.render(photo, selected: selected, scale: scale) {
                // Keyed by the appearance too, so a change of it draws the image again.
                Image(uiImage: image).id(scheme)
            } else {
                Image(AppIcon.you)
            }
        }
    }
}
