# Tasks

## 1. Tests for the policy

- [x] 1.1 Add `CrossOriginTest` in `server/appview/src/test/.../appview/` covering: a `GET` from an unknown origin is allowed to read; a `POST` preflight with `Authorization` and `Content-Type` is allowed; a `DELETE` preflight is not; no response allows credentials; a preflight carries `Access-Control-Max-Age` of at least 600; a cross-origin `429` carries `Access-Control-Allow-Origin` and exposes `Retry-After`; `/admin` (request and preflight) gets no `Access-Control-Allow-Origin`. Verify: run `./gradlew :server-appview:test --tests "*.CrossOriginTest"` and see which cases fail before 2.1 (only the `429` case did, for missing CORS headers; Ktor's default max age already passed).

## 2. CORS setup

- [x] 2.1 In `Application.kt`'s CORS block, add `exposeHeader(HttpHeaders.RetryAfter)` (Ktor's default preflight max age, a day, already meets the spec), and update its comment to name dev/cross-origin-access. Verify: the `CrossOriginTest` cases except the `429` one pass.
- [x] 2.2 The cross-origin `429` lacked CORS headers: add them in the `429` status handler (design.md, "A 429 carries CORS headers from the status page"). Verify: all of `CrossOriginTest`, `RateLimitTest` and the `Admin*Test` classes pass.

## 3. Verification

- [x] 3.1 Run `:server-appview:test`, `detektAll` and `format` through the gradle-runner agent. Verify: all pass, no formatting diff.
- [x] 3.2 Update `.agents/rules/appview.md`, which describes the admin site's place outside CORS, with one line naming dev/cross-origin-access. Verify: `grep -i cors .agents/rules/appview.md`.

## Workflow follow-up

- Archive the change and sync `dev/cross-origin-access` into the main specs.
