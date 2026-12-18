import CoreGraphics
import Nuke
import Testing

@testable import ActivityTracker

/// Remote pictures asked of Nuke at the size they're drawn.
struct RemoteImageTests {
    @Test func remoteRequestResizesToTheDrawnPixels() throws {
        let request = try #require(
            RemoteImages.request(for: "https://example.test/a.jpg", maxSize: CGSize(width: 40, height: 40), scale: 3))
        let resize = try #require(request.processors.first as? ImageProcessors.Resize)
        #expect(request.processors.count == 1)
        #expect(resize == ImageProcessors.Resize(size: CGSize(width: 120, height: 120), unit: .pixels, contentMode: .aspectFill))
    }

    @Test func heldPhotoRequestResizesToo() throws {
        let request = try #require(RemoteImages.request(for: "heldphoto:abc", maxSize: CGSize(width: 48, height: 48), scale: 2))
        #expect(request.processors.count == 1)
        #expect(request.imageID == "heldphoto:abc")
    }

    @Test func appViewPhotoIsAskedForAtTheDrawnSize() throws {
        let photo = "https://appview.test/img/media/did:plc:alice/bafyphoto?viewer=did:plc:bob&exp=1&sig=abc"
        let request = try #require(RemoteImages.request(for: photo, maxSize: CGSize(width: 140, height: 100), scale: 3))
        #expect(request.url?.absoluteString == photo + "&size=480")
    }

    @Test func appViewAvatarIsAskedForAtTheDrawnSize() throws {
        let avatar = "https://appview.test/img/avatar/did:plc:alice/bafyavatar"
        let request = try #require(RemoteImages.request(for: avatar, maxSize: CGSize(width: 40, height: 40), scale: 3))
        #expect(request.url?.absoluteString == avatar + "?size=160")
    }

    @Test func appViewPhotoWithoutSizeKeepsFullSize() throws {
        let photo = "https://appview.test/img/media/did:plc:alice/bafyphoto"
        let request = try #require(RemoteImages.request(for: photo))
        #expect(request.url?.absoluteString == photo)
    }

    @Test func remoteRequestWithoutSizeKeepsFullSize() throws {
        let request = try #require(RemoteImages.request(for: "https://example.test/a.jpg"))
        #expect(request.processors.isEmpty)
    }
}
