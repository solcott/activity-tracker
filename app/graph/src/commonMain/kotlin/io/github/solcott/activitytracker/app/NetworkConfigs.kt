package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.data.appForWebOrigin
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.AppScopes

/**
 * Endpoints for the local docker stack (`docker/compose.yaml`), generated from `local.properties` and the Gradle user home's
 * `gradle.properties` (`NativeOAuthConventionPlugin`). With `activitytracker.deviceHost` set (device mode), every client uses the public
 * hosts `scripts/dev.sh` tunnels to, so the Mac and a physical phone see the same PLC, PDS and AppView; without it, the local stack's
 * `localhost` ports. Point these at production services (e.g. `https://plc.directory`, a public handle resolver, the deployed AppView) for
 * real use.
 */
object NetworkConfigs {
    const val PLC_URL = GeneratedNetworkConfig.PLC_URL
    const val HANDLE_RESOLVER_URL = GeneratedNetworkConfig.HANDLE_RESOLVER_URL

    /** The AppView web and desktop call: its public host in device mode, else `http://localhost:8081`. */
    const val APPVIEW_URL = GeneratedNetworkConfig.APPVIEW_URL

    /**
     * Native OAuth needs publicly fetchable HTTPS client metadata, so native builds call the AppView through a tunnel: the device host's
     * AppView sibling in device mode, else `activitytracker.appviewPublicUrl` in `local.properties` (defaults to [APPVIEW_URL], which the
     * PDS rejects). The redirect scheme is the reverse of that host; the Android manifest and the AppView's `run` task derive theirs from
     * the same value.
     */
    const val NATIVE_APPVIEW_PUBLIC_URL = GeneratedNetworkConfig.APPVIEW_PUBLIC_URL
    const val NATIVE_REDIRECT_SCHEME = GeneratedNetworkConfig.REDIRECT_SCHEME

    /**
     * The host the app's https links are on (ui/deep-links): the native AppView public URL's, when it is HTTPS; null otherwise, and then
     * only `activitytracker://` links and the web app's own paths open pages.
     */
    val LINK_HOST: String? = GeneratedNetworkConfig.LINK_HOST.takeIf(String::isNotEmpty)

    /** The labeler reports go to, `activitytracker.labelerDid` in `local.properties` (`scripts/dev.sh` writes the local Ozone's). */
    val LABELER_DID: Did? = GeneratedNetworkConfig.LABELER_DID.takeIf(String::isNotEmpty)?.let(::Did)

    /**
     * The group host clubs are made on: `activitytracker.groupHostUrl` in `local.properties` (a deployed host), else the local stack's
     * (`docker/compose.yaml`'s `group-host`, `http://localhost:2600`), which an emulator reaches through `scripts/dev.sh`'s adb reverse.
     * Device mode has no tunnel to the local one yet, so a physical phone needs a configured host to create a club.
     */
    const val GROUP_HOST_URL = GeneratedNetworkConfig.GROUP_HOST_URL

    /**
     * [origin] is the page origin (auth/web-client). On `127.0.0.1` (where the dev server binds, `webpack.config.d/devserver.js`) the web
     * app is the OAuth loopback client; anywhere else, such as device mode's `web-<host>` tunnel or a deployed web host, it's the AppView's
     * hosted web client, which lists the origins its operator allows.
     */
    fun web(origin: String): AtprotoConfig =
        config(APPVIEW_URL) { scope, declared -> OAuthClientConfig.appForWebOrigin(origin, APPVIEW_URL, scope, declared) }

    /** Port of the desktop app's OAuth loopback listener (the web dev server has 8080, the AppView 8081). */
    const val DESKTOP_OAUTH_PORT = 8091

    /**
     * Desktop uses the loopback client like web, with the redirect caught by a listener on [port], so its OAuth needs no tunnel (its calls
     * still go through one in device mode).
     */
    fun desktop(port: Int = DESKTOP_OAUTH_PORT): AtprotoConfig =
        config(APPVIEW_URL) { scope, declared -> OAuthClientConfig.appLoopback("http://127.0.0.1:$port/callback", scope, declared) }

    fun native(): AtprotoConfig =
        config(NATIVE_APPVIEW_PUBLIC_URL) { scope, _ ->
            OAuthClientConfig(
                clientId = "$NATIVE_APPVIEW_PUBLIC_URL/oauth/client-metadata.json",
                redirectUri = "$NATIVE_REDIRECT_SCHEME:/oauth/callback",
                scope = scope,
            )
        }

    /**
     * Whether athletes sign in with the app's permission sets instead of `transition:generic` (auth/permission-sets):
     * `activitytracker.permissionSets`, on in debug builds by default. The AppView's client metadata declares the same choice.
     */
    const val PERMISSION_SETS = GeneratedNetworkConfig.PERMISSION_SETS

    /** The config for the AppView at [appViewUrl], its OAuth client made by [oauth] from the athlete scope and the declared scope. */
    private fun config(appViewUrl: String, oauth: (scope: String, declared: String) -> OAuthClientConfig): AtprotoConfig {
        val appViewDid = "did:web:" + appViewUrl.substringAfter("://").substringBefore('/').replace(":", "%3A")
        return AtprotoConfig(
            plcUrl = PLC_URL,
            handleResolverUrl = HANDLE_RESOLVER_URL,
            appViewUrl = appViewUrl,
            appViewDid = appViewDid,
            oauth = oauth(AppScopes.athlete(appViewDid, PERMISSION_SETS), AppScopes.declared(appViewDid, PERMISSION_SETS)),
            labelerDid = LABELER_DID,
            groupHostUrl = GROUP_HOST_URL,
        )
    }
}
