import java.io.File
import java.io.Serializable
import java.io.StringReader
import java.util.Properties
import org.gradle.api.DefaultTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

/**
 * Single source for the AppView's public URL, which native OAuth uses as its client-metadata host (it must be HTTPS, e.g. a cloudflared
 * tunnel in dev). Set `activitytracker.appviewPublicUrl` as a Gradle property or in the root `local.properties` (read so Xcode's build
 * phase sees it too). `activitytracker.deviceHost` (device mode, `scripts/dev.sh`) moves PLC, the handle resolver and the AppView to public
 * hosts for every client. Set it once in the Gradle user home's `gradle.properties` and it applies to every checkout and worktree.
 * `activitytracker.productionHost` builds clients for a deployed AppView and the public network instead, whatever the other two say.
 */
class NativeOAuthConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        // `isolated` is incubating (Isolated Projects); it reads the root dir without touching the root Project. Re-check on upgrades.
        @Suppress("UnstableApiUsage")
        val localProperties =
            target.providers.fileContents(target.isolated.rootProject.projectDirectory.file("local.properties")).asText.map { text ->
                Properties().apply { load(StringReader(text)) }
            }
        fun property(name: String): Provider<String> =
            target.providers
                .gradleProperty(name)
                .orElse(localProperties.map { it.getProperty(name).orEmpty() })
                .map { it.trim().trimEnd('/') }
                .filter { it.isNotEmpty() }
        // Asked for on the command line, never left behind in a checkout's local.properties.
        val productionHost =
            target.providers
                .gradleProperty(PRODUCTION_HOST_PROPERTY)
                .map { it.trim().removePrefix("https://").trimEnd('/') }
                .filter { it.isNotEmpty() }
        // local.properties holds the local Ozone's labeler (scripts/dev.sh), which a production build must never report to.
        val productionLabeler = target.providers.gradleProperty(LABELER_PROPERTY).orElse("").map { it.trim() }
        target.extensions.create(
            "nativeOAuth",
            NativeOAuthExtension::class.java,
            productionHost,
            property(PROPERTY),
            productionHost.flatMap { productionLabeler }.orElse(property(LABELER_PROPERTY)),
            property(DEVICE_HOST_PROPERTY),
            property(GROUP_HOST_PROPERTY),
            property(PERMISSION_SETS_PROPERTY).map { it.toBoolean() },
            DockerEnv(target.isolated.rootProject.projectDirectory.file("docker/.env").asFile),
            target.providers
                .gradleProperty(DEBUG_PROPERTY)
                .map { it.trim().toBoolean() }
                .orElse(target.provider { target.gradle.startParameter.taskNames.none(::isReleaseTask) }),
        )
    }

    private companion object {
        const val PROPERTY = "activitytracker.appviewPublicUrl"

        /** The app's labeler DID, which `scripts/dev.sh` writes for the local Ozone. Every client reads it, not only native ones. */
        const val LABELER_PROPERTY = "activitytracker.labelerDid"

        /** The local PDS's public host in device mode, e.g. `dev.example.com`; unset means the localhost stack. */
        const val DEVICE_HOST_PROPERTY = "activitytracker.deviceHost"

        /**
         * The deployed AppView's public host, e.g. `appview.example.com`, for a build athletes will use: every client calls it, PLC is
         * `plc.directory` and handles resolve through Bluesky's public API. A Gradle property only (`-P`); unset for development.
         */
        const val PRODUCTION_HOST_PROPERTY = "activitytracker.productionHost"

        /** The club group host clients create clubs on, such as a deployed one; unset means the local stack's (`docker/compose.yaml`). */
        const val GROUP_HOST_PROPERTY = "activitytracker.groupHostUrl"

        /** Overrides whether a build is a debug build (`BuildInfo.isDebug`); unset, the tasks asked for decide ([isReleaseTask]). */
        const val DEBUG_PROPERTY = "activitytracker.debug"

        /**
         * Whether clients ask for the app's OAuth permission sets in place of `transition:generic` (auth/permission-sets): only where the
         * PDSes athletes sign in on resolve the app's lexicons. Unset, debug builds (the local stack publishes them) do and release builds
         * don't.
         */
        const val PERMISSION_SETS_PROPERTY = "activitytracker.permissionSets"
    }
}

/**
 * Whether [taskName] builds something to release, so the build's clients aren't debug builds: a release variant (`assembleRelease`,
 * `bundleRelease`), the web's distribution or any production web task (`wasmJsBrowserDistribution`, `wasmJsBrowserProductionWebpack`), or a
 * packaged desktop app (`packageDmg`, `packageReleaseDistributionForCurrentOS`). Debug and development tasks (`installDebug`, `run`,
 * `hotRun`, `wasmJsBrowserDevelopmentRun`), tests and `check` are debug builds.
 *
 * It reads only the task names given on the command line, as typed: an abbreviated name (`aR`), a release task another one pulls in
 * (`build` assembles release variants too) and Xcode's iOS build (its configuration isn't a task name) all read as debug. Those builds set
 * [NativeOAuthConventionPlugin]'s `activitytracker.debug` instead.
 */
internal fun isReleaseTask(taskName: String): Boolean {
    val name = taskName.substringAfterLast(':').lowercase()
    return "release" in name || "distribution" in name || "production" in name || (name.startsWith("package") && "debug" !in name)
}

open class NativeOAuthExtension(
    productionHost: Provider<String>,
    /** The URL as configured; absent when unset. */
    val configuredAppviewPublicUrl: Provider<String>,
    configuredLabelerDid: Provider<String>,
    configuredDeviceHost: Provider<String>,
    configuredGroupHostUrl: Provider<String>,
    configuredPermissionSets: Provider<Boolean>,
    /** The local stack's `docker/.env`, which `scripts/dev.sh` writes: the servers' run tasks fill unset variables from it. */
    val dockerEnv: DockerEnv,
    /**
     * Whether the clients built are debug builds (`BuildInfo.isDebug`): `activitytracker.debug` when set, else false when a release,
     * distribution or packaging task was asked for ([isReleaseTask]).
     */
    val debug: Provider<Boolean>,
) {
    /**
     * Whether the clients and the AppView's client metadata ask for the app's permission sets in place of `transition:generic`
     * (auth/permission-sets): as configured, else in debug builds.
     */
    val permissionSets: Provider<Boolean> = configuredPermissionSets.orElse(debug)

    /** The group host clubs are created on: as configured, else the local stack's. */
    val groupHostUrl: Provider<String> = configuredGroupHostUrl.orElse(LOCAL_GROUP_HOST_URL)

    /** The labeler DID as configured; empty when unset, and then clients can't report. */
    val labelerDid: Provider<String> = configuredLabelerDid.orElse("")

    /** The deployed AppView's URL; absent in a development build. */
    private val productionAppviewUrl: Provider<String> = productionHost.map { "https://$it" }

    /** Absent in a production build, so a developer's own device mode never reaches one. */
    private val deviceHost: Provider<String> =
        productionHost.map { "" }.orElse(configuredDeviceHost.map { it.removePrefix("https://") }).filter { it.isNotEmpty() }

    /** Whether device mode is on (an `activitytracker.deviceHost` is set). */
    val deviceMode: Provider<Boolean> = deviceHost.map { true }.orElse(false)

    /** The device host's AppView sibling (`dev.example.com` → `appview-dev.example.com`); absent in localhost mode. */
    private val deviceAppviewUrl: Provider<String> = deviceHost.map { "https://${sibling("appview", it)}" }

    /**
     * The AppView's public URL, set or derived: the production host's when set, else the device host's AppView sibling in device mode
     * (whatever `appviewPublicUrl` says, so a stale quick-tunnel URL can't win), else the configured URL; absent when neither is set.
     */
    val effectiveAppviewPublicUrl: Provider<String> = productionAppviewUrl.orElse(deviceAppviewUrl).orElse(configuredAppviewPublicUrl)

    val appviewPublicUrl: Provider<String> = effectiveAppviewPublicUrl.orElse(LOCAL_APPVIEW_URL)

    /** The AppView every client calls: the deployed one in a production build, the public one in device mode, else the local stack's. */
    val appviewUrl: Provider<String> = productionAppviewUrl.orElse(deviceAppviewUrl).orElse(LOCAL_APPVIEW_URL)

    /**
     * The web dev server's public origin in device mode (`dev.example.com` → `https://web-dev.example.com`, which `scripts/dev.sh` tunnels
     * to it), which the local AppView lists as a web origin (auth/web-client); absent in localhost mode.
     */
    val webOrigin: Provider<String> = deviceHost.map { "https://${sibling("web", it)}" }

    /** What resolves handles: Bluesky's public API in a production build; else the PDS, the device host itself or the local stack's. */
    val handleResolverUrl: Provider<String> =
        productionHost.map { PUBLIC_HANDLE_RESOLVER_URL }.orElse(deviceHost.map { "https://$it" }).orElse("http://localhost:2583")

    /**
     * PLC: the public directory in a production build; else the device host's sibling (`dev.example.com` → `plc-dev.example.com`, see
     * `scripts/dev.sh`) or the local stack's.
     */
    val plcUrl: Provider<String> =
        productionHost.map { PUBLIC_PLC_URL }.orElse(deviceHost.map { "https://${sibling("plc", it)}" }).orElse("http://localhost:2582")

    /** Reverse-domain of the URL's host, the redirect scheme ATProto OAuth requires (matches the AppView's `OAUTH_REDIRECT_SCHEME`). */
    val redirectScheme: Provider<String> = appviewPublicUrl.map { url ->
        urlHost(url).split('.').reversed().joinToString(".")
    }

    /**
     * The host the app's https links are on (ui/deep-links): [appviewPublicUrl]'s, which serves the files Android App Links and iOS
     * Universal Links verify, or empty when that isn't HTTPS (the localhost default), and then only the app's own scheme opens it.
     */
    val linkHost: Provider<String> = appviewPublicUrl.map { url ->
        if (url.startsWith("https://")) urlHost(url) else ""
    }

    private companion object {
        const val LOCAL_APPVIEW_URL = "http://localhost:8081"
        const val LOCAL_GROUP_HOST_URL = "http://localhost:2600"
        const val PUBLIC_PLC_URL = "https://plc.directory"
        const val PUBLIC_HANDLE_RESOLVER_URL = "https://public.api.bsky.app"
    }
}

/** [url]'s host and port (`http://localhost:8081/x` → `localhost:8081`), which a did:web names with the colon escaped. */
fun urlAuthority(url: String): String = url.substringAfter("://").substringBefore('/')

/** [url]'s host, without its port. */
fun urlHost(url: String): String = urlAuthority(url).substringBefore(':')

/**
 * The local stack's `docker/.env` (`KEY=value` lines). Read only when asked, so a task reads it at execution and the configuration cache
 * never holds its values (they include signing keys): capture this object in a task action, never what it returns at configuration.
 */
class DockerEnv(private val file: File) : Serializable {
    /** The first value [key] is given, trimmed; null when the file, the key or a value is missing. */
    operator fun get(key: String): String? =
        file
            .takeIf { it.isFile }
            ?.readLines()
            ?.map(String::trim)
            ?.firstOrNull { it.startsWith("$key=") }
            ?.substringAfter('=')
            ?.takeIf(String::isNotBlank)

    private companion object {
        private const val serialVersionUID = 1L
    }
}

/**
 * Prefixes the device host's first label, staying one level below the zone so Cloudflare's free certificate covers it. `scripts/dev.sh`
 * derives the same names.
 */
internal fun sibling(service: String, deviceHost: String): String = "$service-$deviceHost"

/**
 * Writes `GeneratedNetworkConfig` with the AppView URL every client calls, the native AppView URL and OAuth redirect scheme, the labeler
 * DID (empty when unset), the PLC and handle-resolver URLs, the app links' host (empty when none), the club group host, whether this is a
 * debug build and whether clients ask for the app's permission sets.
 */
abstract class GenerateNetworkConfig : DefaultTask() {
    init {
        group = "build"
        description = "Generates GeneratedNetworkConfig from activitytracker.productionHost, deviceHost and appviewPublicUrl."
    }

    @get:Input abstract val packageName: Property<String>

    @get:Input abstract val appviewUrl: Property<String>

    @get:Input abstract val appviewPublicUrl: Property<String>

    @get:Input abstract val redirectScheme: Property<String>

    @get:Input abstract val labelerDid: Property<String>

    @get:Input abstract val plcUrl: Property<String>

    @get:Input abstract val handleResolverUrl: Property<String>

    /** The https links' host ([NativeOAuthExtension.linkHost]); empty for none. */
    @get:Input abstract val linkHost: Property<String>

    /** The group host clubs are created on ([NativeOAuthExtension.groupHostUrl]). */
    @get:Input abstract val groupHostUrl: Property<String>

    /** Whether this is a debug build ([NativeOAuthExtension.debug]). */
    @get:Input abstract val debug: Property<Boolean>

    /** Whether clients ask for the app's permission sets ([NativeOAuthExtension.permissionSets]). */
    @get:Input abstract val permissionSets: Property<Boolean>

    @get:OutputDirectory abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val pkg = packageName.get()
        val dir = outputDir.get().asFile.resolve(pkg.replace('.', '/'))
        dir.deleteRecursively()
        dir.mkdirs()
        dir.resolve("GeneratedNetworkConfig.kt")
            .writeText(
                """
                |package $pkg
                |
                |/** Generated from `local.properties`; see `NativeOAuthConventionPlugin`. */
                |internal object GeneratedNetworkConfig {
                |    const val APPVIEW_URL = "${appviewUrl.get()}"
                |    const val APPVIEW_PUBLIC_URL = "${appviewPublicUrl.get()}"
                |    const val REDIRECT_SCHEME = "${redirectScheme.get()}"
                |    const val LABELER_DID = "${labelerDid.get()}"
                |    const val PLC_URL = "${plcUrl.get()}"
                |    const val HANDLE_RESOLVER_URL = "${handleResolverUrl.get()}"
                |    const val LINK_HOST = "${linkHost.get()}"
                |    const val GROUP_HOST_URL = "${groupHostUrl.get()}"
                |    const val DEBUG = ${debug.get()}
                |    const val PERMISSION_SETS = ${permissionSets.get()}
                |}
                |"""
                    .trimMargin(),
            )
    }
}
