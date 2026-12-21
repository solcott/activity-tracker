package io.github.solcott.activitytracker.appview.preview

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PreviewPathsTest {
    @Test
    fun `the five shareable shapes`() {
        assertEquals(PreviewPath.Profile("alice.test"), PreviewPath.parse("/profile/alice.test"))
        assertEquals(PreviewPath.Profile("did:plc:abc"), PreviewPath.parse("/profile/did:plc:abc/"))
        assertEquals(PreviewPath.Activity("did:plc:abc", "3kx"), PreviewPath.parse("/profile/did:plc:abc/activity/3kx"))
        assertEquals(PreviewPath.Post("alice.test", "3ky"), PreviewPath.parse("/profile/alice.test/post/3ky"))
        assertEquals(PreviewPath.Segment("did:plc:imp", "osm-123"), PreviewPath.parse("/segment/did:plc:imp/osm-123"))
        assertEquals(PreviewPath.Segment("did:web:localhost%3A2583", "3k"), PreviewPath.parse("/segment/did:web:localhost%3A2583/3k"))
        assertEquals(PreviewPath.Trail("did:plc:imp", "osm-9"), PreviewPath.parse("/trail/did:plc:imp/osm-9"))
        assertEquals(PreviewPath.Trail("importer.test", "osm-9"), PreviewPath.parse("/trail/importer.test/osm-9/"))
    }

    @Test
    fun `other paths are not shareable`() {
        listOf(
                "/",
                "/club/did:plc:abc",
                "/profile/did:plc:abc/gear/3k",
                "/profile/did:plc:abc/activity",
                "/segment/alice.test/3k",
                "/segment/did:plc:abc",
                "/trail/did:plc:abc",
                "/trail/did:plc:abc/osm-9/photos",
                "/profile/a b",
                "/profile/did:plc:abc/activity/3k/x",
            )
            .forEach { assertNull(PreviewPath.parse(it), it) }
    }
}
