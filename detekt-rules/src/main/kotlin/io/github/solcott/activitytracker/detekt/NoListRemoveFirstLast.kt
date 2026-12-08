package io.github.solcott.activitytracker.detekt

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType

/**
 * `removeFirst()` and `removeLast()` on a `MutableList` compile, against JDK 21, to `java.util.List`'s own methods, which Android has only
 * from API 35: below it the call throws `NoSuchMethodError` at run time, while the JVM tests pass. Android lint would flag it, but lint
 * doesn't analyse a multiplatform library's common code. A list takes `removeAt(0)` or `removeAt(lastIndex)` instead.
 *
 * Kotlin's `ArrayDeque` has the two as members of its own, so a call is allowed on a name declared in the same file as an `ArrayDeque` (its
 * type or its initializer mentions one). Plain analysis, without types.
 */
class NoListRemoveFirstLast(config: Config) :
    Rule(config, "removeFirst() and removeLast() on a list call JDK 21 methods Android lacks below API 35; use removeAt.") {
    override fun visitDotQualifiedExpression(expression: KtDotQualifiedExpression) {
        super.visitDotQualifiedExpression(expression)
        val name = listEndRemoval(expression) ?: return
        val index = if (name == "removeFirst") "0" else "lastIndex"
        report(
            Finding(
                Entity.from(expression),
                "${expression.text} on a list throws NoSuchMethodError on Android below API 35 (it compiles to JDK 21's List.$name). " +
                    "Use removeAt($index), or declare the receiver as an ArrayDeque.",
            ),
        )
    }

    /** `removeFirst` or `removeLast` when [expression] calls one, with no arguments, on a receiver not known to be an `ArrayDeque`. */
    private fun listEndRemoval(expression: KtDotQualifiedExpression): String? {
        val call = expression.selectorExpression as? KtCallExpression
        val name = call?.calleeExpression?.text?.takeIf { it == "removeFirst" || it == "removeLast" }
        val receiver = (expression.receiverExpression as? KtNameReferenceExpression)?.getReferencedName()
        val noArguments = call != null && call.valueArguments.isEmpty() && call.lambdaArguments.isEmpty()
        return name?.takeIf { noArguments && (receiver == null || receiver !in arrayDequesIn(expression)) }
    }

    /** Names declared in [expression]'s file as an `ArrayDeque`. */
    private fun arrayDequesIn(expression: KtDotQualifiedExpression): Set<String> {
        val file = expression.containingKtFile
        val properties =
            file.collectDescendantsOfType<KtProperty> { property ->
                listOfNotNull(property.typeReference, property.initializer, property.delegateExpression).any { "ArrayDeque" in it.text }
            }
        val parameters = file.collectDescendantsOfType<KtParameter> { "ArrayDeque" in it.typeReference?.text.orEmpty() }
        return (properties.mapNotNull { it.name } + parameters.mapNotNull { it.name }).toSet()
    }
}
