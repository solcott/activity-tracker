package io.github.solcott.activitytracker.appview.loadtest

import io.github.solcott.activitytracker.appview.api.TimelineWalk
import io.github.solcott.activitytracker.appview.db.DatabaseFactory

/**
 * The read-path load harness (docs/perf/appview-read-path.md): seeds the throwaway PostgreSQL at `LOADTEST_JDBC_URL` (dropping its schema
 * first) unless `LOADTEST_SKIP_SEED=true`, then times the AppView's read routes against it. Run with `:server-appview:loadTest`; neither
 * `test` nor `check` runs it. `LOADTEST_PER_AUTHOR=true` (or `false`) makes every timeline read per author (or walk every activity) in
 * place of the measured choice (timeline-at-scale D5), and `LOADTEST_SCOPED_ADMITS=false` checks its tiers with `visibleTo` (D3).
 */
fun main() {
    val config = LoadTestConfig.fromEnv()
    System.getenv("LOADTEST_PER_AUTHOR")?.let { TimelineWalk.forced = it.toBooleanStrict() }
    System.getenv("LOADTEST_SCOPED_ADMITS")?.let { TimelineWalk.scopedAdmits = it.toBooleanStrict() }
    require(":5433/" !in config.jdbcUrl) { "Port 5433 is the local stack's database; point LOADTEST_JDBC_URL at a throwaway one" }
    DatabaseFactory.dataSource(config.jdbcUrl, config.user, config.password).use { dataSource ->
        if (!config.skipSeed) Seeder(config, dataSource).seed()
        Harness(config, dataSource).run()
    }
}
