package io.github.solcott.activitytracker.app

import kotlin.test.Test
import kotlin.test.assertTrue

class BuildInfoTest {
    @Test
    fun `tests run as a debug build, which links the draft privacy page`() {
        // A test or check run asks for no release task, so the generated flag says debug (NativeOAuthConventionPluginTest covers release).
        assertTrue(BuildInfo.isDebug)
        assertTrue(BuildInfo.linksPrivacyPage)
    }
}
