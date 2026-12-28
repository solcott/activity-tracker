package io.github.solcott.activitytracker.detekt

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtStringTemplateExpression
import org.jetbrains.kotlin.psi.psiUtil.getParentOfType

/**
 * An in-memory H2 database stays in the test JVM's heap until something shuts it down, so tests that leave theirs open fill the heap
 * between them. The AppView's tests take theirs from `TestH2`, held as a JUnit rule, which always does. This flags a `TestH2` that isn't a
 * rule, and a database opened any other way: a `JdbcDataSource`, or a `jdbc:h2:mem` URL. Only `TestH2.kt` itself may.
 */
class UseTestH2(config: Config) :
    Rule(config, "Tests hold their H2 database as `@get:Rule val h2 = TestH2()`, which drops it after each test.") {
    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        when (expression.calleeExpression?.text) {
            "JdbcDataSource" -> report(expression, "JdbcDataSource opens an H2 database that nothing drops.")
            "TestH2" -> if (!expression.isRule()) report(expression, "This TestH2 isn't a JUnit rule, so nothing drops its database.")
        }
    }

    override fun visitStringTemplateExpression(expression: KtStringTemplateExpression) {
        super.visitStringTemplateExpression(expression)
        if (expression.text.trim('"').startsWith("jdbc:h2:mem")) report(expression, "This URL opens an H2 database that nothing drops.")
    }

    private fun report(element: KtElement, problem: String) {
        if (element.containingKtFile.name.substringAfterLast('/') == "TestH2.kt") return
        report(Finding(Entity.from(element), "$problem Use `@get:Rule val h2 = TestH2()`, or `TestH2(migrated = false)` for an empty one."))
    }

    /** Whether this is the initializer of a property annotated `@get:Rule`. */
    private fun KtCallExpression.isRule(): Boolean {
        val property = getParentOfType<KtProperty>(strict = true)
        return property?.initializer == this && property.annotationEntries.any { it.shortName?.asString() == "Rule" }
    }
}
