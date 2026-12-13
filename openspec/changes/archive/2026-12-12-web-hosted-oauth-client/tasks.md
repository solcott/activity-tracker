## 1. Client

- [x] 1.1 Add `OAuthClientConfig.hostedWeb(appViewUrl, origin)` and `WEB_METADATA_PATH` in `core/atproto` (`AtprotoConfig.kt`), with tests in `core/atproto` commonTest (client id, redirect, scope)
- [x] 1.2 `NetworkConfigs.web(origin)`: loopback for `127.0.0.1`/`[::1]`, else the hosted web client; a JVM test over both
- [x] 1.3 Update the comments in `webApp` `main.kt` and `webpack.config.d/devserver.js` and `.agents/rules/data-and-auth.md`'s OAuth bullets

## 2. AppView

- [x] 2.1 `AppViewConfig.webOrigins` from `APPVIEW_WEB_ORIGINS` (validated bare https origins) and both metadata URLs in the default `ownClientIds`; config tests
- [x] 2.2 `/oauth/web-client-metadata.json` in `wellKnownRoutes` (404 with no origins); route tests for both cases and the unchanged native document
- [x] 2.3 Document `APPVIEW_WEB_ORIGINS` in the production runbook

## 3. Dev setup

- [x] 3.1 `NativeOAuthConventionPlugin.webOrigin` and the `APPVIEW_WEB_ORIGINS` default in `server/appview/build.gradle.kts` (checked through the generated `localStackEnv`; the plugin's TestKit tests read only the generated client config)
- [x] 3.2 The dev server's hot-reload socket follows the page's address, so a phone opening the tunnel isn't asked for local network access
- [x] 3.3 `scripts/dev.sh`: `web` sibling in `device-setup` (DNS route, ingress with `httpHostHeader`), the warning in `ensure_named_tunnel`, the "four hostnames" comments; README, the local-stack skill and `docker.md`
- [x] 3.4 Run `scripts/dev.sh device-setup` and restart only the named tunnel

## 4. Verify

- [x] 4.1 With the user's go-ahead, run the local AppView from this branch; sign in as alice.test at `https://web-<device host>` and reach the feed
- [x] 4.2 Sign in at `http://127.0.0.1` still works: the loopback client config is unchanged and reaches the PDS's consent and redirect; the last step wasn't seen in the built-in browser, whose OPFS worker failed on that origin before OAuth mattered
- [x] 4.3 `./gradlew check` passes; archive the change
