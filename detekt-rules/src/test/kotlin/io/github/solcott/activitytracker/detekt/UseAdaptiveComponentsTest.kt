package io.github.solcott.activitytracker.detekt

import dev.detekt.api.Config
import dev.detekt.test.lint
import dev.detekt.test.utils.compileContentForTest
import kotlin.test.Test
import kotlin.test.assertEquals

class UseAdaptiveComponentsTest {
    private val rule = UseAdaptiveComponents(Config.empty)

    @Test
    fun flagsMaterialWidgetsInAScreen() {
        val code =
            """
            package io.github.solcott.activitytracker.app.feed

            fun FeedUi() {
                Scaffold(topBar = {}) {}
                TopAppBar(title = { Text("Feed") })
                Button(onClick = {}) { Text("Save") }
                OutlinedTextField(state)
                CircularProgressIndicator()
                Switch(checked = true, onCheckedChange = {})
                TimePickerDialog(onDismissRequest = {}) { TimePicker(time) }
            }
            """
                .trimIndent()
        assertEquals(8, rule.lint(compileContentForTest(code)).size)
    }

    @Test
    fun allowsTheAdaptiveComponents() {
        val code =
            """
            package io.github.solcott.activitytracker.app.feed

            fun FeedUi() {
                AppScaffold(topBar = {}) {}
                AppTopBar(title = "Feed")
                AppButton(onClick = {}) { Text("Save") }
                AppTextField(state)
                AppSwitch(checked = true, onCheckedChange = {})
                ExtendedFloatingActionButton(onClick = {}, icon = {}, text = {})
            }
            """
                .trimIndent()
        assertEquals(emptyList(), rule.lint(compileContentForTest(code)))
    }

    @Test
    fun allowsMaterialInsideTheAdaptivePackage() {
        val code =
            """
            package io.github.solcott.activitytracker.app.ui.adaptive

            fun AppButton() {
                Button(onClick = {}) {}
            }
            """
                .trimIndent()
        assertEquals(emptyList(), rule.lint(compileContentForTest(code)))
    }
}
