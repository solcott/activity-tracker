# Proposal

## Why

The architecture review flagged the AppView's CORS as "any origin". We looked into it. Outside `/admin`, every signed-in call carries a service-auth JWT that the client mints through its own PDS, and nothing outside `/admin` uses cookies. So a page on another origin can make only the calls anyone could make anonymously. Allowing any origin is also what atproto AppViews normally do, so third-party web clients can read public data. The real gaps are elsewhere: nothing specifies or tests the policy, so a later edit could allow credentials or leak the admin site, and the web app can't read `Retry-After` on a 429 because CORS doesn't expose it.

## What Changes

- Specify the AppView's cross-origin policy: any origin may call the XRPC API, well-known documents and image routes; credentials are never allowed; only the methods and request headers clients use are allowed.
- Expose `Retry-After` to cross-origin callers, so the web app's rate-limit backoff sees the wait the AppView asked for (dev/rate-limits already sends it).
- Let browsers cache a preflight answer, so a busy web session doesn't send an extra preflight before every call.
- Keep `/admin` out of cross-origin access (already required by admin/admin-site); now covered by a test.
- Add AppView tests that guard each rule.

## Capabilities

### New Capabilities
- `dev/cross-origin-access`: Which origins, methods and headers browsers may use to call the AppView, what responses they may read, and what is never allowed cross-origin.

### Modified Capabilities

## Impact

- `server/appview`: the CORS setup in `Application.kt` (exposed header, preflight max age), and a new test class for the cross-origin rules.
- Web client: reads `Retry-After` on a 429 from the AppView. No client code changes.
- No lexicon, database or API changes.
