package io.github.solcott.activitytracker.appview

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import java.util.UUID
import javax.sql.DataSource
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.jdbc.Database
import org.junit.rules.ExternalResource
import org.postgresql.ds.PGSimpleDataSource

/**
 * A fresh in-memory H2 database in PostgreSQL mode, [migrated] unless a test runs the migrations itself. Hold it as a rule, which drops the
 * database after the test and its `@AfterTest` functions, whether or not it passed:
 * ```
 * @get:Rule val h2 = TestH2()
 * private val db = h2.db
 * ```
 *
 * `DB_CLOSE_DELAY=-1` keeps the database while no connection is open, so one that nothing drops stays in the test JVM's heap, some 2 MB of
 * schema, until the run ends: about a thousand of them filled 2 GB. Detekt's `UseTestH2` keeps every test on this rule.
 *
 * With `TEST_POSTGRES_URL` set (`:server-appview:postgresTest`, which CI runs), the database is a real PostgreSQL one instead: what
 * production runs, `db/vendor/postgresql` included. [isPostgres] is for the few tests whose own SQL differs between the two.
 */
class TestH2(migrated: Boolean = true) : ExternalResource() {
    private val postgres: TestPostgres.Created? = if (isPostgres) TestPostgres.create(migrated) else null

    val dataSource: DataSource =
        postgres?.pool
            ?: JdbcDataSource().apply {
                setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
                if (migrated) DatabaseFactory.migrate(this)
            }
    val db: Database = Database.connect(dataSource)

    override fun after() {
        if (postgres != null) postgres.drop() else dataSource.connection.use { it.createStatement().execute("SHUTDOWN") }
    }

    companion object {
        /** Whether this run's databases are PostgreSQL ones. */
        val isPostgres: Boolean = TestPostgres.url != null
    }
}

/**
 * The PostgreSQL server at `TEST_POSTGRES_URL`, whose user may create databases. The migrations run once per test JVM, into a template
 * every test's database is copied from, rather than once per test.
 */
private object TestPostgres {
    val url: String? = System.getenv("TEST_POSTGRES_URL")?.takeIf { it.isNotBlank() }

    private val template: String by lazy {
        "template_${suffix()}"
            .also { name ->
                execute("CREATE DATABASE $name")
                DatabaseFactory.migrate(unpooled(name))
                Runtime.getRuntime().addShutdownHook(Thread { drop(name) })
            }
    }

    /**
     * One test's database, read through a [pool] as the AppView's is: a connection for each transaction came faster than Docker's port
     * forwarding takes them, which then drops them.
     */
    class Created(private val name: String) {
        val pool =
            HikariDataSource(
                HikariConfig().apply {
                    dataSource = unpooled(name)
                    maximumPoolSize = 10
                    minimumIdle = 0
                },
            )

        fun drop() {
            pool.close()
            drop(name)
        }
    }

    /** A new database, [migrated] or empty. */
    fun create(migrated: Boolean): Created {
        val name = "test_${suffix()}"
        execute(if (migrated) "CREATE DATABASE $name TEMPLATE $template" else "CREATE DATABASE $name")
        return Created(name)
    }

    private fun drop(name: String) = execute("DROP DATABASE IF EXISTS $name WITH (FORCE)")

    private fun unpooled(name: String): DataSource =
        server().apply {
            databaseName = name
            // As the AppView's own pool sets it (DatabaseFactory.dataSource).
            options = "-c jit=off"
        }

    private fun execute(sql: String) {
        server().connection.use { it.createStatement().execute(sql) }
    }

    private fun server(): PGSimpleDataSource {
        val source = PGSimpleDataSource()
        source.setURL(requireNotNull(url))
        return source
    }

    private fun suffix() = UUID.randomUUID().toString().replace("-", "")
}
