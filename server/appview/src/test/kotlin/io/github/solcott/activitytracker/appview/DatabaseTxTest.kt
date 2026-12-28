package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.tx
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Rule

/** `db.tx` runs its blocking JDBC work off the caller's dispatcher, so callers on a few threads never block each other. */
class DatabaseTxTest {
    @get:Rule val h2 = TestH2()
    private val single = Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    @AfterTest
    fun close() {
        single.close()
    }

    @Test
    fun twoTransactionsFromOneThreadRunAtOnce() =
        runBlocking(single) {
            // Each transaction waits for the other to start: on the caller's single thread the first would wait forever.
            val bothStarted = CountDownLatch(2)
            val results =
                List(2) {
                        async {
                            h2.db.tx {
                                bothStarted.countDown()
                                bothStarted.await(WAIT_SECONDS, TimeUnit.SECONDS)
                            }
                        }
                    }
                    .awaitAll()
            assertEquals(listOf(true, true), results)
        }

    private companion object {
        const val WAIT_SECONDS = 10L
    }
}
