package io.github.solcott.activitytracker.detekt

import dev.detekt.api.Config
import dev.detekt.api.Configuration
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import dev.detekt.api.config
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.psiUtil.getParentOfType
import org.jetbrains.kotlin.psi.psiUtil.parents

/**
 * The client writes to the athlete's PDS only through the outbox (data/outbox, unify-client-writes design §8): a call that writes a record
 * or uploads a blob (`putRecord`, `deleteRecord`, `createRecord`, `applyWrites`, `uploadBlob`, and the `writeOwn`, `deleteOwn` and
 * `writeSelfRecord` helpers over them) in `core/data` is allowed only where an outbox operation makes its writes ([executors]) and in the
 * writes that are immediate on purpose ([allowed]).
 *
 * An entry names a class or object, a function as `Class.function` (or a top-level function), or a file by its name without `.kt`, so every
 * exception is a line in `config/detekt/detekt.yml`. Applies to code in the `data` package (`core/data`) outside tests, and only to
 * qualified calls (`clients.pds.putRecord(…)`), so a class's own helper of the same name isn't taken for one. Plain analysis, without
 * types.
 */
class NoDirectPdsWrites(config: Config) :
    Rule(config, "Writes to the athlete's PDS go through the outbox, outside the outbox executors and the configured exceptions.") {
    @Configuration("Where outbox operations make their writes: the processor, each operation's executor and the helpers they call.")
    private val executors: List<String> by config(emptyList())

    @Configuration("Writes that are immediate on purpose (privacy zones, the grouping choice, club accounts, photos…).")
    private val allowed: List<String> by config(emptyList())

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        val name = expression.calleeExpression?.text
        if (name !in WRITES || !isCheckedWrite(expression)) return
        val where = placesOf(expression)
        if (where.any { it in executors || it in allowed }) return
        report(
            Finding(
                Entity.from(expression),
                "$name writes to the PDS directly. Queue it through the outbox (an OutboxOperation or OutboxWriter), or add " +
                    "${where.first()} to NoDirectPdsWrites' allowed list in config/detekt/detekt.yml if it must be immediate.",
            ),
        )
    }

    /** Whether [expression] is a qualified call (`clients.pds.putRecord(…)`) in the data package, outside a test. */
    private fun isCheckedWrite(expression: KtCallExpression): Boolean {
        val qualified = expression.parent as? KtQualifiedExpression
        val file = expression.containingKtFile
        return qualified?.selectorExpression == expression &&
            file.packageFqName.asString().startsWith(DATA_PACKAGE) &&
            !file.name.endsWith("Test.kt")
    }

    /** The names [expression] is in, narrowest first: `Class.function` (or a top-level function), each enclosing class, and the file. */
    private fun placesOf(expression: KtCallExpression): List<String> {
        val function = expression.parents.filterIsInstance<KtNamedFunction>().lastOrNull { it.name != null }
        val classes = expression.parents.filterIsInstance<KtClassOrObject>().mapNotNull { it.name }.toList()
        val owner = function?.getParentOfType<KtClassOrObject>(true)?.name
        val functionName = function?.name?.let { if (owner != null) "$owner.$it" else it }
        return listOfNotNull(functionName) + classes + expression.containingKtFile.name.removeSuffix(".kt")
    }

    private companion object {
        const val DATA_PACKAGE = "io.github.solcott.activitytracker.data"

        val WRITES =
            setOf(
                "putRecord",
                "deleteRecord",
                "createRecord",
                "applyWrites",
                "uploadBlob",
                "writeOwn",
                "deleteOwn",
                "writeSelfRecord",
            )
    }
}
