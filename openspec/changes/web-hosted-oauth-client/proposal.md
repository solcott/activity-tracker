# Proposal

## Why

The web app signs in only as an atproto OAuth loopback client, whose redirect must be `http://127.0.0.1`, so it can't sign in from any other origin: not from a phone or another computer through the dev tunnel, and not from a real web host in production. Developers want to open the local web app on their own devices the way device mode already lets native apps reach the local stack.

## What Changes

- The AppView serves a second hosted OAuth client metadata document for the web app (`application_type: web`, public client, DPoP-bound, no client secret) whose redirect URIs are the web origins its operator configures, and which answers 404 while none are.
- The web app signs in as that hosted client whenever its page origin isn't loopback, and stays the loopback client on `127.0.0.1` (and `[::1]`), so local development without a tunnel is unchanged.
- Records a web session writes for other apps (`space.for-my.activity`) name the web client, and the AppView counts it as ours alongside the native client.
- Device mode gains a fifth tunnel hostname, `web-<device host>`, routed to the web dev server, and the local AppView lists that origin as a web origin, so the dev web app signs in from any device.

## Capabilities

### New Capabilities
- `auth/web-client`: which OAuth client the web app signs in as for its origin, and the hosted web client metadata the AppView serves for configured web origins.

### Modified Capabilities
- `dev/local-stack`: device mode adds a public hostname for the web dev server, from which the web app signs in.
- `feed/formy-mirror`: a web session's shared records name our app too.

## Impact

- `core/atproto` (`OAuthClientConfig`), `app/graph` (`NetworkConfigs.web`), `webApp` (comments only; the redirect handling is unchanged).
- AppView: `wellKnownRoutes` (new `/oauth/web-client-metadata.json`), `AppViewConfig` (`APPVIEW_WEB_ORIGINS`, default `ownClientIds`), route tests.
- Build: `NativeOAuthConventionPlugin` (the device host's web origin) and `server/appview/build.gradle.kts` (dev default for `APPVIEW_WEB_ORIGINS`).
- `scripts/dev.sh` `device-setup`/`ensure_named_tunnel`, README, the local-stack skill, `.agents/rules/data-and-auth.md` and `docker.md`, the production runbook (a new optional env var).
- No lexicon, database or migration change. Production: unchanged until an operator sets `APPVIEW_WEB_ORIGINS` for a deployed web host.
