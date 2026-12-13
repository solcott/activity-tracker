# Design

## Context

`NetworkConfigs.web(origin)` always builds `OAuthClientConfig.loopback("$origin/")`, and the webpack dev server binds `127.0.0.1` for that reason. The AppView's `/oauth/client-metadata.json` is `application_type: native` with only the custom-scheme redirect. The PDS's `@atproto/oauth-provider` (0.28.0 in the local image) accepts discoverable clients whose https redirect URIs are on another origin than the `client_id` (it only ties private-use schemes to the client id's host), and accepts `application_type: web` public clients with `token_endpoint_auth_method: none`. `client_uri`, when given, must share the client id's origin.

## Goals / Non-Goals

**Goals:** sign in from any configured web origin, dev and production alike, with no host names in tracked files; keep the loopback path for `127.0.0.1` unchanged.

**Non-Goals:** a confidential (backend) web client or token-mediating backend; serving the web app's static files from the AppView; changing the native or desktop clients.

## Decisions

1. **One hosted web client document on the AppView** at `/oauth/web-client-metadata.json`, redirect URIs from `APPVIEW_WEB_ORIGINS` (comma-separated bare https origins, each becoming `<origin>/`). *Alternative:* each web host serves its own metadata at its own origin. Rejected: the web build is static, so the host list would be baked into each build or need a server; the AppView is already the place hosting our client identities and knows its environment. *Alternative:* add the https redirects to the native document. Rejected: `application_type` must say `web` for browser redirects, and the native client's identity (and its reverse-domain scheme rule) stays as it is.
2. **Origin decides the client, in `NetworkConfigs.web`.** Loopback hosts (`127.0.0.1`, `[::1]`) keep `OAuthClientConfig.loopback`; anything else uses `OAuthClientConfig.hostedWeb(appViewUrl, origin)`, client id `"$APPVIEW_URL/oauth/web-client-metadata.json"`, redirect `"$origin/"`. The redirect stays the root because `main.kt` already reads the callback params from any path and the loopback client uses the root too. A non-https AppView URL can't host metadata the PDS will fetch, so off-loopback sign-in in localhost mode simply fails at the authorization server, as it does today.
3. **The web document mirrors the native one** apart from type and redirects: same `DECLARED_SCOPE`, `grant_types`, `dpop_bound_access_tokens`, `client_uri` (the AppView), and `space.for-my.activity_url_template`. `AppViewConfig.ownClientIds` defaults to both metadata URLs, so for-my records a web session writes (its `formyClientId` is now the https web client id) count as ours.
4. **Validation at start-up.** `AppViewConfig.fromEnv` parses `APPVIEW_WEB_ORIGINS` with Ktor's `Url`, requiring `https`, a host, and no path beyond `/`, query or fragment; anything else throws naming the variable. Empty → no web origins → 404.
5. **Dev wiring.** `NativeOAuthConventionPlugin` exposes `webOrigin` (`https://web-<device host>`, absent in localhost mode); `localStackEnvironment` defaults `APPVIEW_WEB_ORIGINS` to it. `scripts/dev.sh device-setup` routes `web-<host>` and adds an ingress rule to `http://127.0.0.1:8080` with `originRequest.httpHostHeader: 127.0.0.1:8080`, so the dev server's host check passes without widening `allowedHosts`; Cloudflare passes the COOP/COEP response headers through. `ensure_named_tunnel` warns when an older ingress file lacks the web hostname, as it does for the group console.

## Risks / Trade-offs

- [The shared local AppView runs main's code, so it serves no web document until it runs this branch] → verify end to end only with the user's go-ahead to restart it from this branch; it's backward compatible (only adds a route and an env var).
- [The dev server built its hot-reload client with its bind address, `ws://127.0.0.1:8080/ws`, so a phone opening the tunnel was asked to allow local network access] → `client.webSocketURL` is `auto://0.0.0.0:0/ws`, the page's own address. Through the tunnel the dev server may still refuse that socket's `Origin`, so hot reload may not reconnect there; the page loads and signs in.
- [Public web clients get shorter-lived sessions from the authorization server than native ones] → same as the loopback client today; the refresh path already handles expiry.
- [An operator lists an origin that serves someone else's page] → the list is operator configuration, https only; nothing is derived from requests.

## Migration Plan

Deploy the AppView first (new route answers 404 until `APPVIEW_WEB_ORIGINS` is set), then set the variable for a deployed web host, then ship a web build served there. Rollback: unset the variable; the web app on that host can no longer start a sign-in, nothing else changes.
