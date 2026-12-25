package io.github.solcott.activitytracker.appview.loadtest

/**
 * What the load harness seeds and how it measures, from `LOADTEST_*` environment variables, each with the default the report was run at
 * (docs/perf/appview-read-path.md).
 */
data class LoadTestConfig(
    val jdbcUrl: String,
    val user: String,
    val password: String,
    /** Reuse a database an earlier run seeded instead of dropping and seeding it again. */
    val skipSeed: Boolean,
    val athletes: Int,
    val activities: Int,
    val likes: Int,
    val comments: Int,
    val segments: Int,
    val efforts: Int,
    val posts: Int,
    val blocks: Int,
    val mutes: Int,
    /** Timed runs per read after [warmup] untimed ones. */
    val runs: Int,
    val warmup: Int,
    /** Where results, statements and plans are written. */
    val outDir: String,
    /** Only the reads whose name starts with this (`LOADTEST_ONLY`, such as `getTimeline`); every read when null. */
    val only: String? = null,
    /** Only these viewers' reads (`LOADTEST_VIEWERS`, such as `liked,average`); every viewer's when null. */
    val viewers: Set<String>? = null,
) {
    companion object {
        fun fromEnv(env: Map<String, String> = System.getenv()): LoadTestConfig {
            fun int(name: String, default: Int) = env["LOADTEST_$name"]?.toInt() ?: default
            val url = env["LOADTEST_JDBC_URL"]
            require(url != null && url.startsWith("jdbc:postgresql:")) {
                "LOADTEST_JDBC_URL must name a throwaway PostgreSQL (jdbc:postgresql://localhost:5440/appview)"
            }
            return LoadTestConfig(
                jdbcUrl = url,
                user = env["LOADTEST_DB_USER"] ?: "appview",
                password = env["LOADTEST_DB_PASSWORD"] ?: "appview",
                skipSeed = env["LOADTEST_SKIP_SEED"] == "true",
                athletes = int("ATHLETES", DEFAULT_ATHLETES),
                activities = int("ACTIVITIES", DEFAULT_ACTIVITIES),
                likes = int("LIKES", DEFAULT_LIKES),
                comments = int("COMMENTS", DEFAULT_COMMENTS),
                segments = int("SEGMENTS", DEFAULT_SEGMENTS),
                efforts = int("EFFORTS", DEFAULT_EFFORTS),
                posts = int("POSTS", DEFAULT_POSTS),
                blocks = int("BLOCKS", DEFAULT_BLOCKS),
                mutes = int("MUTES", DEFAULT_MUTES),
                runs = int("RUNS", DEFAULT_RUNS),
                warmup = int("WARMUP", DEFAULT_WARMUP),
                outDir = env["LOADTEST_OUT"] ?: "server/appview/build/loadtest",
                only = env["LOADTEST_ONLY"],
                viewers = env["LOADTEST_VIEWERS"]?.split(',')?.toSet(),
            )
        }

        private const val DEFAULT_ATHLETES = 10_000
        private const val DEFAULT_ACTIVITIES = 300_000
        private const val DEFAULT_LIKES = 1_500_000
        private const val DEFAULT_COMMENTS = 300_000
        private const val DEFAULT_SEGMENTS = 5_000
        private const val DEFAULT_EFFORTS = 500_000
        private const val DEFAULT_POSTS = 3_000
        private const val DEFAULT_BLOCKS = 5_000
        private const val DEFAULT_MUTES = 3_000
        private const val DEFAULT_RUNS = 30
        private const val DEFAULT_WARMUP = 5
    }
}
