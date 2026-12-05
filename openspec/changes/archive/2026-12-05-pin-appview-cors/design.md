# Design

## Context

The AppView installs Ktor's `CORS` plugin on a child route that matches every path but `/admin` (`NonAdminSelector` in `Application.kt`), with `anyHost()`, `GET` and `POST`, and the `Authorization`, `Content-Type` and `atproto-proxy` headers. It doesn't expose any response headers or set a preflight max age. The admin site is mounted beside that child, so it never gets CORS headers. Rate limiting (dev/rate-limits) is installed for the whole application and answers `429` with `Retry-After`. The web app (`:webApp`) runs on its own origin (port 8080 locally, the AppView on 8081), so every call it makes is cross-origin.

## Goals / Non-Goals

**Goals:**
- Pin down the existing open policy so a later edit can't widen it by accident.
- Let the web app read `Retry-After`, and make sure a `429` reaches it with CORS headers rather than as an opaque failure.
- Cut repeated preflights.

**Non-Goals:**
- Limiting which origins may call. Atproto AppViews are open to every client (see proposal), and the rate limits already cap abuse.
- Carving the server-to-server routes (`checkAccess`, `confirmRegistration`, `notifySpaceUpdate`) out of CORS. PDSes call them server-side, where CORS doesn't apply, and a page in a browser can't get the service-auth JWT or the per-space notify token they need. A carve-out would add a second route selector for no security gain.
- Renaming the `X-RateLimit-*` headers the rate limiter sends to the `RateLimit-*` the client reads. That's a separate dev/rate-limits issue.

## Decisions

- **Keep `anyHost()`; never call `allowCredentials`.** Ktor's default is no credentials, so the code change is only for the exposed header and max age. A test asserts the absence, so the default can't silently flip. Alternative: an origin allowlist, rejected by the user (open atproto norm).
- **`exposeHeader(HttpHeaders.RetryAfter)`.** That's the only non-safelisted response header the client reads from the AppView (`RateLimit.retryAfter` in `core/atproto`). The `RateLimit-*` names it also reads aren't sent by the AppView today, so exposing them would do nothing.
- **Keep Ktor's preflight max age.** The plugin already answers `Access-Control-Max-Age: 86400` (browsers cap it lower, Chromium at two hours), which meets the spec's 600 seconds; the test guards it rather than code setting it again.
- **A 429 carries CORS headers from the status page.** The rate limiter is global and answers before routing reaches the CORS route, so its `429` went out without `Access-Control-Allow-Origin` and the browser hid the whole response (confirmed by the test). The `429` status handler adds `Access-Control-Allow-Origin: *` and exposes `Retry-After` when the request has an `Origin`. Alternative: rate-limit inside the CORS route instead of globally, rejected because requests matching no route would no longer be limited, changing dev/rate-limits. `/admin` is exempt from rate limiting, so it never gets that 429.
- **Tests in a new `CrossOriginTest`** next to `RateLimitTest`, built the same way (`testApplication { application { appView(config(...), h2.db, verifier) } }`), sending `Origin` and `Access-Control-Request-*` headers by hand.

## Risks / Trade-offs

- [Preflights count against the rate limit] → With a two-hour max age a browser preflights each distinct call shape once, so the extra count is small. No exemption needed.
- [The 429's CORS headers repeat the route's policy in a second place] → Both are `*` with no credentials; `CrossOriginTest` checks the 429 and the route's answers, so a change to one that misses the other fails a test.
