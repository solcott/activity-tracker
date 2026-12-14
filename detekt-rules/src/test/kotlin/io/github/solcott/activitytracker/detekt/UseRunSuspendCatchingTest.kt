package io.github.solcott.activitytracker.detekt

import dev.detekt.api.Config
import dev.detekt.test.lint
import dev.detekt.test.utils.compileContentForTest
import kotlin.test.Test
import kotlin.test.assertEquals

class UseRunSuspendCatchingTest {
    private val rule = UseRunSuspendCatching(Config.empty)

    @Test
    fun flagsDirectCancellationCatchAndRethrow() {
        val code =
            """
            import kotlin.coroutines.cancellation.CancellationException

            suspend fun work(block: suspend () -> Unit) {
                try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    println(e)
                }
            }
            """
                .trimIndent()
        assertEquals(1, rule.lint(compileContentForTest(code, "Work.kt")).size)
    }

    @Test
    fun flagsFullyQualifiedCancellationCatch() {
        val code =
            """
            suspend fun work(block: suspend () -> Unit) {
                try {
                    block()
                } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }
            """
                .trimIndent()
        assertEquals(1, rule.lint(compileContentForTest(code, "Work.kt")).size)
    }

    @Test
    fun flagsIfRethrowInsideCatchOrRunCatching() {
        val code =
            """
            import kotlin.coroutines.cancellation.CancellationException

            suspend fun work(block: suspend () -> Unit) {
                try {
                    block()
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    println(e)
                }
                runCatching { block() }.getOrElse { e ->
                    if (e is CancellationException) {
                        throw e
                    }
                }
            }
            """
                .trimIndent()
        assertEquals(2, rule.lint(compileContentForTest(code, "Work.kt")).size)
    }

    @Test
    fun flagsWhenBranchOnCancellationInsideCatch() {
        val code =
            """
            import kotlin.coroutines.cancellation.CancellationException

            suspend fun work(block: suspend () -> Unit) {
                try {
                    block()
                } catch (e: Exception) {
                    throw when (e) {
                        is CancellationException -> e
                        else -> IllegalStateException(e)
                    }
                }
            }
            """
                .trimIndent()
        assertEquals(1, rule.lint(compileContentForTest(code, "Work.kt")).size)
    }

    @Test
    fun allowsSpecializedCancellationHandlersAndRunSuspendCatching() {
        val code =
            """
            import kotlin.coroutines.cancellation.CancellationException

            fun <R> runSuspendCatching(block: () -> R): Result<R> =
                runCatching(block).throwIf { it is CancellationException }

            fun skippable(e: Throwable): Boolean = e !is CancellationException

            suspend fun supervisor(isActive: Boolean, block: suspend () -> Unit) {
                try {
                    block()
                } catch (e: CancellationException) {
                    println("stopped")
                    throw e
                }
                try {
                    block()
                } catch (e: CancellationException) {
                    if (!isActive) throw e
                }
                try {
                    block()
                } catch (e: TimeoutCancellationException) {
                    throw e
                }
            }
            """
                .trimIndent()
        assertEquals(emptyList(), rule.lint(compileContentForTest(code, "Supervisor.kt")))
    }
}
