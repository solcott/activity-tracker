package io.github.solcott.activitytracker.app.media

import kotlin.test.Test
import kotlin.test.assertEquals

class PhotoSizesTest {
    private val photo = "https://appview.test/img/media/did:plc:alice/bafyphoto"

    @Test
    fun aPhotoAsksForTheBucketItsDrawnAt() {
        assertEquals("$photo?size=480", PhotoSizes.sized(photo, 420))
        assertEquals("$photo?size=1080", PhotoSizes.sized(photo, 3000))
    }

    @Test
    fun aSignedPhotoKeepsItsSignature() {
        assertEquals("$photo?viewer=did:plc:bob&exp=1&sig=abc&size=160", PhotoSizes.sized("$photo?viewer=did:plc:bob&exp=1&sig=abc", 100))
    }

    @Test
    fun anAvatarAsksToo() {
        assertEquals(
            "https://appview.test/img/avatar/did:plc:alice/bafyav?size=160",
            PhotoSizes.sized("https://appview.test/img/avatar/did:plc:alice/bafyav", 96),
        )
    }

    @Test
    fun otherUrlsAndUnknownSizesAreLeftAlone() {
        val pds = "https://pds.test/xrpc/com.atproto.sync.getBlob?did=did:plc:alice&cid=bafyphoto"
        assertEquals(pds, PhotoSizes.sized(pds, 160))
        assertEquals("heldphoto:bafyphoto", PhotoSizes.sized("heldphoto:bafyphoto", 160))
        assertEquals(photo, PhotoSizes.sized(photo, 0))
        assertEquals("$photo?size=320", PhotoSizes.sized("$photo?size=320", 160), "a size already asked for stays")
    }
}
