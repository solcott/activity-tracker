package io.github.solcott.activitytracker.detekt

import dev.detekt.api.Config
import dev.detekt.api.Configuration
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import dev.detekt.api.config
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtIfExpression
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtStringTemplateExpression
import org.jetbrains.kotlin.psi.KtValueArgument

/**
 * People and clubs are shown by name or handle, never by DID (dev/atproto-guidelines): `LabelText.name` and `LabelText.handle` say "Unknown
 * account" when there is neither.
 *
 * Plain analysis, without types, so a DID is known by its name: `did`, a name ending in `Did`, or the `.value` of one or of an [ACCOUNTS]
 * name. Reports one shown as text (`Text`, `AppText.written`, or an argument in [TEXT_PARAMETERS]), directly or as a fallback, in the files
 * that draw or word a screen ([SHOWING]); and a `Handle(x.value)` whose `x` isn't a handle, anywhere in the client. A key, an event's
 * argument, a comparison or an avatar's seed passes. [allowed] names the files, without `.kt`, that show one on purpose.
 */
class ShowHandlesNotDids(config: Config) : Rule(config, "People are shown by name or handle, never by DID.") {
    @Configuration("Files, by name without .kt, that show a DID on purpose.") private val allowed: List<String> by config(emptyList())

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        val file = expression.containingKtFile
        val name = file.name.removeSuffix(".kt")
        if (name in allowed || name.endsWith("Test") || file.packageFqName.asString().startsWith(SERVER_PACKAGE)) return
        val callee = expression.calleeExpression?.text
        val arguments = expression.valueArguments.filterIsInstance<KtValueArgument>()
        if (callee == "Handle") {
            arguments.singleOrNull()?.getArgumentExpression()?.takeIf(::isValueOfAnotherId)?.let {
                report(Finding(Entity.from(expression), "${expression.text} stores something else as a handle. $ADVICE"))
            }
        } else if (SHOWING.any(name::endsWith)) {
            arguments
                .filterIndexed { index, argument -> isShown(callee, index, argument) }
                .flatMap { shownBy(it.getArgumentExpression()) }
                .filter(::isDid)
                .forEach { report(Finding(Entity.from(it), "${it.text} shows a DID as text. $ADVICE")) }
        }
    }

    private fun isShown(callee: String?, index: Int, argument: KtValueArgument): Boolean {
        val named = argument.getArgumentName()?.asName?.asString()
        return if (named != null) named in TEXT_PARAMETERS else index == 0 && callee in TEXT_CALLS
    }

    /** The expressions whose value [expression] may show: itself, its fallbacks and branches, and what a string or styled text holds. */
    private fun shownBy(expression: KtExpression?): List<KtExpression> =
        when (expression) {
            null -> emptyList()
            is KtParenthesizedExpression -> shownBy(expression.expression)
            is KtBlockExpression -> shownBy(expression.statements.lastOrNull())
            is KtIfExpression -> shownBy(expression.then) + shownBy(expression.`else`)
            is KtBinaryExpression ->
                if (expression.operationToken == KtTokens.ELVIS) shownBy(expression.left) + shownBy(expression.right) else emptyList()
            is KtStringTemplateExpression -> expression.entries.flatMap { shownBy(it.expression) }
            is KtCallExpression ->
                if (expression.calleeExpression?.text == "AnnotatedString") {
                    shownBy(expression.valueArguments.firstOrNull()?.getArgumentExpression())
                } else {
                    emptyList()
                }
            is KtQualifiedExpression -> {
                val call = expression.selectorExpression as? KtCallExpression
                if (call?.calleeExpression?.text in FALLBACKS) {
                    val fallback = call?.lambdaArguments?.firstOrNull()?.getLambdaExpression()?.bodyExpression
                    shownBy(expression.receiverExpression) + shownBy(fallback)
                } else {
                    listOf(expression)
                }
            }
            else -> listOf(expression)
        }

    private fun isDid(expression: KtExpression): Boolean {
        val name = lastName(expression)
        if (name != "value") return name != null && isDidName(name)
        val owner = (expression as? KtQualifiedExpression)?.receiverExpression?.let(::lastName)
        return owner != null && (isDidName(owner) || owner in ACCOUNTS)
    }

    /** Whether [expression] is `x.value` where `x` isn't a handle by name. */
    private fun isValueOfAnotherId(expression: KtExpression): Boolean {
        if (expression !is KtQualifiedExpression || lastName(expression) != "value") return false
        return lastName(expression.receiverExpression)?.endsWith("handle", ignoreCase = true) == false
    }

    private fun lastName(expression: KtExpression): String? =
        when (expression) {
            is KtNameReferenceExpression -> expression.getReferencedName()
            is KtQualifiedExpression -> (expression.selectorExpression as? KtNameReferenceExpression)?.getReferencedName()
            else -> null
        }

    private fun isDidName(name: String) = name == "did" || name.endsWith("Did")

    private companion object {
        const val SERVER_PACKAGE = "io.github.solcott.activitytracker.appview"
        const val ADVICE =
            "Show the account's name or handle (LabelText.name or LabelText.handle), which say \"Unknown account\" without one."

        val SHOWING = listOf("Ui", "Texts", "Screen", "Parts")
        val TEXT_CALLS = setOf("Text", "written")
        val TEXT_PARAMETERS = setOf("text", "title", "summary", "label", "subtitle", "displayName", "handle")
        val FALLBACKS = setOf("ifEmpty", "ifBlank", "orEmpty")

        /** Names our code gives a DID that don't say so: whose `.value` is one. */
        val ACCOUNTS = setOf("account", "actor", "athlete", "author", "club", "member", "requester", "subject", "viewer")
    }
}
