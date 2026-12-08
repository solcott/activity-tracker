import CoreGraphics
import Foundation
import ImageIO
import Nuke
import OrgJetbrainsKotlinxKotlinxIoBytestring
import Testing
import UniformTypeIdentifiers

@testable import ActivityTracker

/// A picked photo's preview, which Nuke decodes only as large as it is drawn and caches by its bytes.
struct PickedPhotoThumbnailTests {
    private func jpeg(width: Int, height: Int) throws -> Data {
        let sRGB = try #require(CGColorSpace(name: CGColorSpace.sRGB))
        let context = try #require(
            CGContext(
                data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: 0,
                space: sRGB, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        context.setFillColor(red: 0.2, green: 0.5, blue: 0.8, alpha: 1)
        context.fill(CGRect(x: 0, y: 0, width: width, height: height))
        let image = try #require(context.makeImage())
        let data = NSMutableData()
        let destination = try #require(CGImageDestinationCreateWithData(data, UTType.jpeg.identifier as CFString, 1, nil))
        CGImageDestinationAddImage(destination, image, nil)
        #expect(CGImageDestinationFinalize(destination))
        return data as Data
    }

    private func thumbnail(_ data: Data, filling pixels: CGFloat) throws -> CGSize? {
        let options = try #require(PickedPhotoThumbnails.request(for: data.kotlinByteString, filling: pixels).thumbnail)
        return options.makeThumbnail(with: data)?.size
    }

    @Test func pickedThumbnailFillsTheSquareWithItsShorterSide() throws {
        let size = try thumbnail(try jpeg(width: 2000, height: 1000), filling: 216)
        #expect(size == CGSize(width: 432, height: 216))
    }

    @Test func pickedThumbnailNeverScalesUp() throws {
        let size = try thumbnail(try jpeg(width: 100, height: 50), filling: 216)
        #expect(size == CGSize(width: 100, height: 50))
    }

    @Test func pickedThumbnailOfBytesThatAreNotAPicture() throws {
        #expect(try thumbnail(Data("not a picture".utf8), filling: 216) == nil)
    }

    @Test func pickedThumbnailIsMadeOncePerPhotoAndSize() throws {
        let data = try jpeg(width: 320, height: 240)
        // Two Kotlin byte strings of the same bytes, as a state rebuilt by the presenter hands over.
        let made = try #require(PickedPhotoThumbnails.thumbnail(of: data.kotlinByteString, filling: 216))
        #expect(PickedPhotoThumbnails.thumbnail(of: data.kotlinByteString, filling: 216) === made)
        #expect(PickedPhotoThumbnails.thumbnail(of: data.kotlinByteString, filling: 264) !== made)
    }

    @Test func pickedThumbnailIsCachedOncePerPhotoAndSize() throws {
        let data = try jpeg(width: 640, height: 480)
        // Two Kotlin byte strings of the same bytes, as a state rebuilt by the presenter hands over.
        let first = PickedPhotoThumbnails.request(for: data.kotlinByteString, filling: 216)
        let second = PickedPhotoThumbnails.request(for: data.kotlinByteString, filling: 216)
        let larger = PickedPhotoThumbnails.request(for: data.kotlinByteString, filling: 264)
        let other = PickedPhotoThumbnails.request(for: try jpeg(width: 64, height: 48).kotlinByteString, filling: 216)
        let keys = ImagePipeline.shared.cache
        #expect(keys.makeImageCacheKey(for: first) == keys.makeImageCacheKey(for: second))
        #expect(keys.makeImageCacheKey(for: first) != keys.makeImageCacheKey(for: larger))
        #expect(keys.makeImageCacheKey(for: first) != keys.makeImageCacheKey(for: other))
    }
}
