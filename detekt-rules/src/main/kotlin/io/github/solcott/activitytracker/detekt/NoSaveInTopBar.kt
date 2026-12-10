package io.github.solcott.activitytracker.detekt

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType

/**
 * A form commits from its save bar (DESIGN.md "Save bar": `SaveBar`, `PublishBar`, `AppSaveBar`), so a top bar keeps only the way out.
 * Flags, inside an `AppTopBar` call's `actions` (named, or the trailing lambda), `LabelText.save(…)` and any `Res.string.*` whose name ends
 * in `_save`, `_submit` or `_publish`.
 *
 * A sheet's header (`AppSheetHeader`) isn't a top bar, so its Cancel and confirm action pass. Applies to files named `*Ui.kt`, the UIs'
 * naming convention. Plain analysis, without types.
 */
class NoSaveInTopBar(config: Config) :
    Rule(config, "A form commits from its save bar (SaveBar, PublishBar), so a top bar holds only the way out.") {
    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        val lambda = topBarActions(expression) ?: return
        lambda.collectDescendantsOfType<KtDotQualifiedExpression>().forEach { dot ->
            val receiver = dot.receiverExpression.text.substringAfterLast('.')
            val selector = dot.selectorExpression
            val commits =
                when {
                    receiver == "LabelText" && (selector as? KtCallExpression)?.calleeExpression?.text == "save" -> true
                    dot.receiverExpression.text.endsWith("Res.string") && COMMIT_SUFFIXES.any { selector?.text.orEmpty().endsWith(it) } ->
                        true
                    else -> false
                }
            if (commits) {
                report(
                    Finding(
                        Entity.from(dot),
                        "${dot.text} commits the form from its top bar. Put it in the form's save bar (SaveBar or PublishBar) instead.",
                    ),
                )
            }
        }
    }

    /** The `actions` lambda of an `AppTopBar` call in a UI file, named or trailing; null for anything else. */
    private fun topBarActions(expression: KtCallExpression): KtLambdaExpression? {
        val isTopBar = expression.containingKtFile.name.endsWith("Ui.kt") && expression.calleeExpression?.text == "AppTopBar"
        val actions =
            expression.valueArguments.firstOrNull { it.getArgumentName()?.asName?.asString() == "actions" }?.getArgumentExpression()
                ?: expression.lambdaArguments.firstOrNull()?.getLambdaExpression()
        return (actions as? KtLambdaExpression).takeIf { isTopBar }
    }

    private companion object {
        val COMMIT_SUFFIXES = listOf("_save", "_submit", "_publish")
    }
}
