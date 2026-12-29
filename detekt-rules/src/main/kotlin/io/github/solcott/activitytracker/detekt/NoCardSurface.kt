package io.github.solcott.activitytracker.detekt

import dev.detekt.api.Config
import dev.detekt.api.Configuration
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import dev.detekt.api.config
import org.jetbrains.kotlin.psi.KtCallExpression

/**
 * Content sits on the page, not in outlined cards (ui/card-pages): a screen groups it with `AppGroup` or `AppRowGroup`, and the few things
 * that keep a surface take `AppTile`, filled and never outlined.
 *
 * Plain analysis, without types: a call to `AppCard` or `AppStripCard`, or a `Surface` given a `border`, is flagged anywhere outside the
 * `ui.adaptive` package. [allowed] names the files, without `.kt`, that haven't moved over yet; it only shrinks.
 */
class NoCardSurface(config: Config) : Rule(config, "Content sits on the page in AppGroup, not in an outlined card.") {
    @Configuration("Files, by name without .kt, still to move to the open page.") private val allowed: List<String> by config(emptyList())

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        val file = expression.containingKtFile
        if (file.name.removeSuffix(".kt") in allowed || file.packageFqName.asString().endsWith(ADAPTIVE_PACKAGE)) return
        val name = expression.calleeExpression?.text
        val bordered = name == "Surface" && expression.valueArguments.any { it.getArgumentName()?.asName?.asString() == "border" }
        if (name !in CARDS && !bordered) return
        report(
            Finding(
                Entity.from(expression),
                "$name draws a box round its content. Use AppGroup or AppRowGroup, or AppTile for a quoted item.",
            ),
        )
    }

    private companion object {
        const val ADAPTIVE_PACKAGE = ".ui.adaptive"
        val CARDS = setOf("AppCard", "AppStripCard")
    }
}
