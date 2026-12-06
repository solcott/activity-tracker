package io.github.solcott.activitytracker.detekt

import dev.detekt.api.Config
import dev.detekt.api.Configuration
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import dev.detekt.api.config
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtLambdaArgument
import org.jetbrains.kotlin.psi.KtNameReferenceExpression

/**
 * A call to a constructor or method object of a generated lexicon namespace names every argument after the first. The generator
 * (dev/lexicon-mirror) orders a class's parameters required first, then optional, each in the lexicon's order, so a lexicon bump that adds
 * or moves a field can shift them. A positional argument of the same type as the one now in its place would still compile, with the value
 * in the wrong field.
 *
 * Plain analysis, without types: a call counts when its callee, or the head of a qualified callee (`UpdateSubject.Input(…)`), is one of
 * [types], imported or written in a file of its package without an import naming it elsewhere. The generator writes [types] to
 * `config/detekt/generated-lexicon.yml`, so the rule follows the generated namespaces, including those that share a package with
 * hand-written types.
 */
class NameGeneratedLexiconArguments(config: Config) :
    Rule(
        config,
        "Calls into the generated lexicon namespaces name every argument after the first, so a reordered field can't swap values.",
    ) {
    @Configuration("Every top-level type the lexicon generator writes, by qualified name (config/detekt/generated-lexicon.yml).")
    private val types: List<String> by config(emptyList())

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        val name = (expression.calleeExpression as? KtNameReferenceExpression)?.getReferencedName()?.takeIf { it.isTypeName() } ?: return
        val positional = expression.valueArguments.filter { it !is KtLambdaArgument && !it.isNamed() }
        if (positional.size > 1 && isGenerated(expression, headOf(expression) ?: name)) {
            report(
                Finding(
                    Entity.from(positional[1]),
                    "$name is generated from a lexicon, whose fields may be reordered: name every argument after the first.",
                ),
            )
        }
    }

    /** `A` in `A.B(…)` or `A.B.C(…)`, when every part is a type name. */
    private fun headOf(call: KtCallExpression): String? {
        var receiver =
            (call.parent as? KtDotQualifiedExpression)?.takeIf { it.selectorExpression == call }?.receiverExpression ?: return null
        while (receiver is KtDotQualifiedExpression) receiver = receiver.receiverExpression
        return (receiver as? KtNameReferenceExpression)?.getReferencedName()?.takeIf { it.isTypeName() }
    }

    private fun isGenerated(call: KtCallExpression, name: String): Boolean {
        val file = call.containingKtFile
        val import = file.importDirectives.firstOrNull { it.importedName?.asString() == name }
        val pkg = if (import != null) import.importedFqName?.parent()?.asString() else file.packageFqName.asString()
        return "$pkg.$name" in types
    }
}

private fun String.isTypeName(): Boolean = firstOrNull()?.isUpperCase() == true
