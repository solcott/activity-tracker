import Nuke
import OrgJetbrainsKotlinxKotlinxIoBytestring
import SwiftUI
import UIKit

/// A picked photo's bytes drawn filling a `size`-point square (a form's photo before it is saved), on `placeholder` when the bytes
/// aren't a picture. Nuke's `ThumbnailOptions` make a thumbnail just big enough for this screen the first time a photo is drawn at a
/// size, kept in Nuke's memory cache, so a redraw never bridges or decodes the whole photo again. Made in place rather than through the
/// pipeline's async load: a picked photo is already in memory, and the tile then never flashes its placeholder.
struct PickedPhotoThumbnail<Placeholder: View>: View {
    let bytes: KotlinByteString
    let size: CGFloat
    private let placeholder: Placeholder
    @Environment(\.displayScale) private var displayScale

    init(bytes: KotlinByteString, size: CGFloat, @ViewBuilder placeholder: () -> Placeholder) {
        self.bytes = bytes
        self.size = size
        self.placeholder = placeholder()
    }

    var body: some View {
        if let image = PickedPhotoThumbnails.thumbnail(of: bytes, filling: size * displayScale) {
            Image(uiImage: image).resizable().scaledToFill()
        } else {
            placeholder
        }
    }
}

/// A form's photo tile (ui/ios-design-system): the photo just picked from its bytes, else the saved one from `url`, else `placeholder`,
/// filling `size` points high (and `width` wide, `size` unless given) cut to `shape`. Create club, Edit profile, the gear form and the
/// activity form draw their photos with it.
struct PhotoThumbnail<Placeholder: View, Cut: Shape>: View {
    let picked: KotlinByteString?
    let url: String?
    let size: CGFloat
    let width: CGFloat?
    let shape: Cut
    private let placeholder: Placeholder

    init(
        picked: KotlinByteString?, url: String?, size: CGFloat, width: CGFloat? = nil, shape: Cut,
        @ViewBuilder placeholder: () -> Placeholder
    ) {
        self.picked = picked
        self.url = url
        self.size = size
        self.width = width
        self.shape = shape
        self.placeholder = placeholder()
    }

    var body: some View {
        Group {
            if let picked {
                PickedPhotoThumbnail(bytes: picked, size: size) { placeholder }
            } else if let url {
                RemoteImage(url, maxSize: CGSize(width: width ?? size, height: size)) { placeholder }
            } else {
                placeholder
            }
        }
        .frame(width: width ?? size, height: size)
        .clipShape(shape)
    }
}

enum PickedPhotoThumbnails {
    /// What Nuke is asked for to draw `bytes` filling a square of `pixels`: their picture, upright, scaled down (never up) so its shorter
    /// side fills it. Keyed by the bytes' content hash and length (Kotlin's ByteString compares by content and keeps its hash), so a
    /// state rebuilt with the same photo finds it in the cache.
    static func request(for bytes: KotlinByteString, filling pixels: CGFloat) -> ImageRequest {
        // Kotlin's ByteString is immutable, so reading it off the main thread is safe.
        nonisolated(unsafe) let bytes = bytes
        var request = ImageRequest(id: "picked:\(bytes.hash)-\(bytes.size)", data: { bytes.data })
        request.thumbnail = ImageRequest.ThumbnailOptions(
            size: CGSize(width: pixels, height: pixels), unit: .pixels, contentMode: .aspectFill)
        return request
    }

    /// `bytes`' thumbnail filling `pixels`, from Nuke's memory cache or made now and kept there; nil when they aren't a picture.
    static func thumbnail(of bytes: KotlinByteString, filling pixels: CGFloat) -> UIImage? {
        let request = request(for: bytes, filling: pixels)
        let cache = ImagePipeline.shared.cache
        if let cached = cache[request] { return cached.image }
        guard let image = request.thumbnail?.makeThumbnail(with: bytes.data) else { return nil }
        cache[request] = ImageContainer(image: image)
        return image
    }
}
