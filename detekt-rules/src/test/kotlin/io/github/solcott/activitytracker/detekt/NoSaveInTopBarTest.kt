package io.github.solcott.activitytracker.detekt

import dev.detekt.api.Config
import dev.detekt.test.lint
import dev.detekt.test.utils.compileContentForTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NoSaveInTopBarTest {
    private val rule = NoSaveInTopBar(Config.empty)

    @Test
    fun flagsSaveSubmitAndPublishInATopBarsActions() {
        val code =
            """
            package io.github.solcott.activitytracker.app.profile

            fun EditProfileUi() {
                AppTopBar(
                    title = "Edit profile",
                    onBack = {},
                    actions = {
                        AppTextButton(onClick = {}) { Text(LabelText.save(false).string()) }
                        AppTextButton(onClick = {}) { Text(stringResource(Res.string.steward_apply_submit)) }
                    },
                )
                AppTopBar(title = "Event", onBack = {}) {
                    AppTextButton(onClick = {}) { Text(stringResource(Res.string.club_event_publish)) }
                }
            }
            """
                .trimIndent()
        val findings = rule.lint(compileContentForTest(code, "EditProfileUi.kt"))
        assertEquals(3, findings.size)
        assertTrue(findings.first().message.contains("save bar"))
    }

    @Test
    fun allowsASheetHeadersConfirmAction() {
        val code =
            """
            package io.github.solcott.activitytracker.app.report

            fun ReportUi() {
                AppSheetHeader(
                    title = "Report",
                    onCancel = {},
                    action = { AppTextButton(onClick = {}) { Text(stringResource(Res.string.report_submit)) } },
                )
            }
            """
                .trimIndent()
        assertEquals(emptyList(), rule.lint(compileContentForTest(code, "ReportUi.kt")))
    }

    @Test
    fun allowsSaveInTheBarAndOtherTopBarActions() {
        val code =
            """
            package io.github.solcott.activitytracker.app.profile

            fun EditProfileUi() {
                AppScaffold(
                    topBar = {
                        AppTopBar(title = "Edit profile", onBack = {}, actions = {
                            AppIconButton(AppIcon.Share, stringResource(Res.string.action_share)) {}
                        })
                    },
                    bottomBar = { AppSaveBar(title = "1 change", line = "Bio", saveLabel = LabelText.save(false).string(), onSave = {}) },
                ) {}
            }
            """
                .trimIndent()
        assertEquals(emptyList(), rule.lint(compileContentForTest(code, "EditProfileUi.kt")))
    }

    @Test
    fun ignoresFilesThatArentUis() {
        val code =
            """
            package io.github.solcott.activitytracker.app.ui

            fun Sample() {
                AppTopBar(title = "", actions = { Text(LabelText.save(false).string()) })
            }
            """
                .trimIndent()
        assertEquals(emptyList(), rule.lint(compileContentForTest(code, "Samples.kt")))
    }
}
