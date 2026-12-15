import Nuke
import SwiftUI

/// You's tab as the athlete's photo (ui/app-shell, DESIGN.md "App shells"): round, and ringed in Ridgeline Violet with a 1-point gap
/// when the tab is chosen. A tab's label takes only an image, which the bar tints as a template, so the photo is drawn into a `UIImage`
/// first and kept in its own colours (`.alwaysOriginal`), at the screen's scale: both ways once per photo (`YouTabImages`), so choosing a
/// tab only picks one. Its ring is Ridgeline Violet in either appearance. With no photo, or until it loads, the tab keeps the person icon.
enum YouTabImage {
    /// The tab bar's icon size, in points.
    static let size: CGFloat = 26

    @MainActor static func render(_ photo: UIImage, selected: Bool, scale: CGFloat) -> UIImage? {
        render(YouTabAvatar(photo: photo, selected: selected), scale: scale)
    }

    /// `content` drawn into an image at `scale`, kept in its own colours so a tab bar or sidebar doesn't tint it (a sidebar club's logo).
    @MainActor static func render(_ content: some View, scale: CGFloat) -> UIImage? {
        let renderer = ImageRenderer(content: content)
        renderer.scale = scale
        return renderer.uiImage?.withRenderingMode(.alwaysOriginal)
    }

    /// The athlete's photo at tab size, from Nuke's pipeline (and its cache), or nil for no photo or one that won't load.
    static func load(_ url: String?, scale: CGFloat) async -> UIImage? {
        guard let request = RemoteImages.request(for: url, maxSize: CGSize(width: size, height: size), scale: scale) else { return nil }
        return try? await ImagePipeline.shared.image(for: request)
    }
}

/// The athlete's photo drawn for You's tab both ways, plain and ringed, made once when the photo loads.
struct YouTabImages {
    let plain: UIImage
    let ringed: UIImage

    /// Nil with no photo, or when it can't be drawn.
    @MainActor init?(_ photo: UIImage?, scale: CGFloat) {
        guard let photo, let plain = YouTabImage.render(photo, selected: false, scale: scale),
            let ringed = YouTabImage.render(photo, selected: true, scale: scale)
        else { return nil }
        self.plain = plain
        self.ringed = ringed
    }

    func image(selected: Bool) -> UIImage { selected ? ringed : plain }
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

/// You's tab label: "You" over the athlete's photo, drawn once by `YouTabImages`, or the person icon while there is none.
struct YouTabLabel: View {
    let title: any AppText
    let images: YouTabImages?
    let selected: Bool

    var body: some View {
        Label {
            Text(title)
        } icon: {
            if let images {
                Image(uiImage: images.image(selected: selected))
            } else {
                Image(AppIcon.you)
            }
        }
    }
}
