package io.github.solcott.activitytracker.detekt

import dev.detekt.api.Config
import dev.detekt.test.TestConfig
import dev.detekt.test.lint
import dev.detekt.test.utils.compileContentForTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ShowHandlesNotDidsTest {
    private fun findings(
        body: String,
        file: String = "ClubUi.kt",
        config: Config = Config.empty,
        pkg: String = "io.github.solcott.activitytracker.app.club",
    ) = ShowHandlesNotDids(config).lint(compileContentForTest("package $pkg\n\nfun shown() {\n$body\n}\n", file))

    @Test
    fun flagsADidShownAsText() {
        listOf(
                "Text(account.did.value)",
                "Text(state.did, Modifier)",
                "Text(text = viewerDid)",
                "AppText.written(member.did.value)",
                "Text(AnnotatedString(state.did))",
                "Row(summary = state.did)",
                "ProfileViewBasic(did = did, handle = did.value)",
                "Text(\"@\${account.did.value}\")",
            )
            .forEach { assertEquals(1, findings(it).size, it) }
    }

    @Test
    fun flagsADidAsAFallback() {
        listOf(
                "Text(account.displayName ?: account.did.value)",
                "AppText.written(waiting.view?.displayName ?: waiting.club.value)",
                "Text(name.ifBlank { account.did.value })",
                "Row(title = name.ifEmpty { did })",
                "Text(if (named) name else account.did.value)",
            )
            .forEach { assertEquals(1, findings(it).size, it) }
    }

    @Test
    fun flagsAnotherIdStoredAsAHandleAnywhereInTheClient() {
        val body = "ProfileViewBasic(did = request.member, handle = Handle(request.member.value))"
        val found = findings(body, "ClubRepository.kt", pkg = "io.github.solcott.activitytracker.data.clubs")
        assertEquals(1, found.size)
        assertTrue(found.single().message.contains("LabelText.name"))
        assertEquals(0, findings(body, "ClubRepositoryTest.kt").size)
        assertEquals(0, findings(body, "Views.kt", pkg = "io.github.solcott.activitytracker.appview.api").size)
    }

    @Test
    fun allowsADidThatIsNotShown() {
        listOf(
                "items(people, key = { it.did.value }) { Text(it.name) }",
                "state.eventSink(ClubEvent.Open(account.did.value))",
                "if (account.did == state.viewerDid) Text(name)",
                "ClubAvatar(club.did.value, name, avatar)",
                "Text(name, Modifier.testTag(account.did.value))",
                "Text(nameOf(account.did))",
                "ProfileViewBasic(did = account.did, handle = Handle(account.handle.value), displayName = name)",
                "Handle(typed)",
                "Text(state.count.value)",
                "Text(account.handle.value)",
            )
            .forEach { assertEquals(0, findings(it).size, it) }
    }

    @Test
    fun looksForShownTextOnlyWhereScreensAreDrawnOrWorded() {
        val shown = "Text(account.did.value)"
        listOf("ClubTexts.kt", "ClubScreen.kt", "ClubParts.kt").forEach { assertEquals(1, findings(shown, it).size, it) }
        assertEquals(0, findings(shown, "ClubPresenter.kt").size)
    }

    @Test
    fun allowsTheConfiguredFiles() {
        val config = TestConfig("allowed" to listOf("AccountUi"))
        assertEquals(0, findings("Row(summary = state.did)", "AccountUi.kt", config).size)
        assertEquals(1, findings("Row(summary = state.did)", "ClubUi.kt", config).size)
    }
}
