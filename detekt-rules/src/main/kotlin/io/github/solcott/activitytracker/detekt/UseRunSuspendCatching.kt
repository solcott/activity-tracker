package io.github.solcott.activitytracker.detekt

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtCatchClause
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtIfExpression
import org.jetbrains.kotlin.psi.KtIsExpression
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtThrowExpression
import org.jetbrains.kotlin.psi.KtTypeReference
import org.jetbrains.kotlin.psi.KtWhenConditionIsPattern
import org.jetbrains.kotlin.psi.KtWhenEntry
import org.jetbrains.kotlin.psi.KtWhenExpression
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType

/**
 * Manual `catch (e: CancellationException) { throw e }`, `if (e is CancellationException) throw e`, and `is CancellationException -> ...`
 * rethrow guards in a `catch` duplicate `runSuspendCatching` (`:core-coroutines`) and `Result.throwIf`.
 *
 * Specialized cancellation handlers that do more than unconditionally rethrow (such as `WorkerSupervisor` recording shutdown state or
 * checking `currentCoroutineContext().isActive`, or `SpaceCredentials` inspecting a sibling `Deferred`) are allowed. Plain analysis,
 * without types.
 */
class UseRunSuspendCatching(config: Config) :
    Rule(
        config,
        "Use runSuspendCatching (and Result.throwIf) from :core-coroutines instead of manually rethrowing CancellationException.",
    ) {
    override fun visitCatchSection(catchClause: KtCatchClause) {
        super.visitCatchSection(catchClause)
        val parameter = catchClause.catchParameter ?: return
        val paramName = parameter.name ?: return
        if (parameter.typeReference.isCancellationException()) {
            if (catchClause.catchBody.isOnlyRethrowOf(paramName)) report(catchClause)
        } else {
            catchClause.catchBody
                ?.collectDescendantsOfType<KtWhenExpression> {
                    (it.subjectExpression as? KtNameReferenceExpression)?.getReferencedName() == paramName
                }
                ?.forEach { whenExpr -> whenExpr.entries.filter(::matchesCancellationException).forEach(::report) }
        }
    }

    override fun visitIfExpression(expression: KtIfExpression) {
        super.visitIfExpression(expression)
        val isExpr = (expression.condition as? KtIsExpression)?.takeIf { expression.`else` == null }
        val checkedName =
            isExpr
                ?.takeIf { !it.isNegated && it.typeReference.isCancellationException() }
                ?.let { (it.leftHandSide as? KtNameReferenceExpression)?.getReferencedName() }
        if (checkedName != null && expression.then.isOnlyRethrowOf(checkedName)) report(expression)
    }

    private fun report(element: KtElement) {
        report(
            Finding(
                Entity.from(element),
                "Use runSuspendCatching (and Result.throwIf) from :core-coroutines instead of manually catching and rethrowing " +
                    "CancellationException.",
            ),
        )
    }

    private fun KtTypeReference?.isCancellationException(): Boolean =
        this?.typeElement?.text?.substringAfterLast('.') == CANCELLATION_EXCEPTION

    private fun KtExpression?.isOnlyRethrowOf(name: String): Boolean {
        val single =
            when (this) {
                is KtBlockExpression -> statements.singleOrNull()
                else -> this
            }
        val thrown = (single as? KtThrowExpression)?.thrownExpression as? KtNameReferenceExpression
        return thrown?.getReferencedName() == name
    }

    private fun matchesCancellationException(entry: KtWhenEntry): Boolean =
        entry.conditions.any { condition ->
            condition is KtWhenConditionIsPattern && !condition.isNegated && condition.typeReference.isCancellationException()
        }

    private companion object {
        const val CANCELLATION_EXCEPTION = "CancellationException"
    }
}
