# auth/web-client Specification

## Purpose

Defines which OAuth client the web app signs in as, depending on the origin it's served from, and the hosted web client metadata the AppView publishes for the web origins its operator allows.

## Requirements

### Requirement: The web app on a loopback origin is the loopback client
When the web app's page origin is on `127.0.0.1` or `[::1]`, it SHALL sign in as the atproto loopback client, redirecting back to that origin, with no hosted metadata involved. A page opened on `localhost` SHALL first move to `127.0.0.1`.

#### Scenario: Local dev server
- **WHEN** a developer opens the web app at `http://127.0.0.1:8080` and signs in as alice.test
- **THEN** sign-in completes as the loopback client and returns to `http://127.0.0.1:8080`

### Requirement: The web app on any other origin is the hosted web client
When the web app's page origin isn't loopback, it SHALL sign in as the AppView's hosted web client, naming `<AppView public URL>/oauth/web-client-metadata.json` as its client id and its own origin's root as the redirect URI.

#### Scenario: Tunnelled dev host
- **WHEN** someone opens the web app at `https://web-dev.example.com` from a phone and signs in
- **THEN** the authorization server is asked for the hosted web client, sign-in returns to `https://web-dev.example.com/`, and the feed opens

#### Scenario: Origin the AppView doesn't list
- **WHEN** the web app is served from an https origin the AppView's web origins don't include, and someone signs in
- **THEN** the authorization server refuses the redirect and no session is made

### Requirement: The AppView publishes web client metadata for configured origins
The AppView SHALL serve `/oauth/web-client-metadata.json` as a public, DPoP-bound client of `application_type` `web` with no client authentication, the same scopes and app link template as the native client, and one redirect URI per configured web origin (the origin's root). With no web origins configured it SHALL answer 404.

#### Scenario: Configured origins
- **WHEN** the AppView is configured with web origins `https://web.example.com` and `https://web-dev.example.com`
- **THEN** its web client metadata lists `https://web.example.com/` and `https://web-dev.example.com/` as redirect URIs and names its own URL as `client_id`

#### Scenario: None configured
- **WHEN** the AppView has no web origins configured
- **THEN** `/oauth/web-client-metadata.json` answers 404 and the native client metadata is unchanged

### Requirement: Only https origins are accepted as web origins
The AppView SHALL refuse to start with a configured web origin that isn't a bare https origin (scheme and host, optional port, no path, query or fragment).

#### Scenario: A plain-http origin
- **WHEN** the AppView is started with `http://web.example.com` as a web origin
- **THEN** it fails at start-up, naming the setting
