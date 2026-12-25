import AppCommonApi
import Foundation
import IosShell
import Nuke
import NukeUI
import OrgJetbrainsKotlinxKotlinxIoBytestring
import SwiftUI

/// A picture from a URL, filling its frame (ui/ios-design-system): `placeholder` shows until it loads, when it fails, and when there
/// is no URL. Nuke loads and caches it. A `heldphoto:` URL, a photo this device uploaded that the session holds (a gear item that isn't
/// Public shows its photo by one), is answered from those bytes, which Kotlin keeps, as the shared UI's image loader answers it.
struct RemoteImage<Placeholder: View>: View {
    private let url: String?
    private let fits: Bool
    private let maxSize: CGSize?
    private let placeholder: Placeholder
    private let failed: (() -> Void)?
    @Environment(\.displayScale) private var displayScale

    /// `fits` shows the whole picture inside its frame (a gallery's photo) rather than filling it. `maxSize`, in points, is the largest
    /// the picture is ever drawn (an avatar's circle): Nuke then decodes and caches it at that size on this screen, not at full size.
    /// `failed` hears when the picture can't be loaded, for a view that would rather not show the placeholder in its place.
    init(
        _ url: String?, fits: Bool = false, maxSize: CGSize? = nil, failed: (() -> Void)? = nil,
        @ViewBuilder placeholder: () -> Placeholder
    ) {
        self.url = url
        self.fits = fits
        self.maxSize = maxSize
        self.failed = failed
        self.placeholder = placeholder()
    }

    var body: some View {
        if let request = RemoteImages.request(for: url, maxSize: maxSize, scale: displayScale) {
            LazyImage(request: request) { phase in
                if let image = phase.image {
                    if fits { image.resizable().scaledToFit() } else { image.resizable().scaledToFill() }
                } else {
                    placeholder
                }
            }
            .onCompletion { result in
                if case .failure = result { failed?() }
            }
        } else {
            placeholder
        }
    }
}

/// How a URL is asked for.
enum RemoteImages {
    /// The scheme of a photo the session holds (Kotlin's `HeldPhotos.SCHEME`).
    static let heldScheme = "heldphoto:"

    /// Sets up Nuke's shared pipeline, once, before any picture loads. Every picture is drawn still (`LazyImage`'s `phase.image`, a
    /// `UIImageView`) and our photos are static WebP and JPEG, so Nuke 14's animated-image parsing, which would read every animated
    /// image's frames only for a player we never show, is off; with no player, its frame pool stays empty. Pictures stay in the HTTP
    /// cache (`URLCache`, the default), so `storeEncodedImages` keeping animated originals doesn't apply.
    static func configurePipeline() {
        ImagePipeline.shared = ImagePipeline { $0.isAnimatedImageParsingEnabled = false }
    }

    /// What Nuke is asked for to show `url`: the held bytes for a held photo, the URL otherwise; nil for no URL or one that isn't one.
    /// With `maxSize` (points, drawn at `scale` pixels a point) the picture is scaled down to fill it, keeping its shape, and an
    /// AppView photo or avatar is asked for at that size (Kotlin's `PhotoSizes`, feed/photo-thumbnails), so it downloads no more than
    /// it draws. Without one (a gallery's photo) the full picture comes.
    static func request(for url: String?, maxSize: CGSize? = nil, scale: CGFloat = 1) -> ImageRequest? {
        guard let url, !url.isEmpty else { return nil }
        let processors: [any ImageProcessing] =
            maxSize.map {
                [
                    ImageProcessors.Resize(
                        size: CGSize(width: $0.width * scale, height: $0.height * scale), unit: .pixels, contentMode: .aspectFill)
                ]
            } ?? []
        if url.hasPrefix(heldScheme) {
            // Kotlin's session state is the main thread's, so the bytes are read there; the request's id keys Nuke's cache.
            return ImageRequest(id: url, data: { try await MainActor.run { try heldBytes(url) } }, processors: processors)
        }
        let sized = maxSize.map { PhotoSizes.shared.sized(url: url, pixels: Int32(max($0.width, $0.height) * scale)) } ?? url
        return URL(string: sized).map { ImageRequest(url: $0, processors: processors) }
    }

    /// The bytes of the held photo at `url`, or an error when the session doesn't hold it (or no one is signed in).
    static func heldBytes(_ url: String) throws -> Data {
        guard let bytes = IosApp.shared.heldPhoto(url: url) else { throw NotHeld() }
        return bytes.data
    }

    struct NotHeld: Error {}
}

/// An athlete's picture in a circle, with their initial on a neutral fill under it until it loads and when they have none, as on the other platforms.
/// The initial is Kotlin's (`avatarInitial`).
struct Avatar: View {
    let url: String?
    let name: String
    var size: CGFloat = 40
    /// Blurred under the account's media label (`ModerationTexts.avatarBlurred`), the same everywhere it shows.
    var blurred = false

    var body: some View {
        ZStack {
            Circle().fill(Color(.secondarySystemFill))
            Text(AppPackage.avatarInitial(name: name))
                .font(.system(size: size * 0.42, weight: .semibold))
                .foregroundStyle(.secondary)
            RemoteImage(url, maxSize: CGSize(width: size, height: size)) { Color.clear }
        }
        .frame(width: size, height: size)
        .clipShape(Circle())
        .blur(radius: blurred ? 6 : 0)
        .accessibilityHidden(true)
    }
}

extension Avatar {
    /// The picture of `account`, named `name`, blurred when a media label on the account says so (moderation/labels): how every athlete's
    /// picture is drawn where the account is known, so no place forgets the blur. Without an account it is `name`'s initial.
    init(account: ProfileViewBasic?, name: String, size: CGFloat = 40) {
        self.init(
            url: account?.avatar, name: name, size: size,
            blurred: account.map { ModerationTexts.shared.avatarBlurred(account: $0) } ?? false)
    }
}

/// A thing's photo in a small rounded square, such as a gear item's, on the system's fill until it loads and when there is none.
struct Thumbnail: View {
    let url: String?
    var size: CGFloat = 48

    var body: some View {
        RemoteImage(url, maxSize: CGSize(width: size, height: size)) { Color.clear }
            .frame(width: size, height: size)
            .background(Color(.secondarySystemFill))
            .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
            .accessibilityHidden(true)
    }
}
