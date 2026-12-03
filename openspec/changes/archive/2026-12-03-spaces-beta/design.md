# Design

## Context

- **The source.** bluesky-social/atproto#6031 (merge `209184ef`, 2026-11-30), `@atproto/pds` 0.6.0, and bluesky-social/pds `f3ce8887` (image v0.4.600). No alpha migration prompt exists for it.
- **Today.** `describedSpacesSupport` reads `describeServer`'s `spacesAlpha`. Session start uses it (`SessionClients.resolveSpacesSupport`, authenticated) and so does the Create an account page (`SignUpHostChecker`, unauthenticated). A missing flag is `Unsupported`.
- **Measured 2026-12-03:**

  | Host | Call | Answer |
  |---|---|---|
  | `pds:0.4.600` | `getSpace` without `space` | 400 `InvalidRequest` "Invalid com.atproto.space.getSpace params: Missing required key "space"" |
  | `pds:0.4.600` | `listSpaces` | 401 `AuthMissing` |
  | `pds:0.4.5069`, no AppView | any space method | 400 `InvalidRequest` "No service configured for …" |
  | Bluesky's PDS (`*.host.bsky.network`) | `getSpace` without `space` | 400 "Invalid … params", so it already serves Spaces |
  | Bluesky's PDS | a method that doesn't exist | 401 `AuthMissing` |
  | `bsky.social` (entryway) | every method, real or not | 401 `AuthMissing` |

## Decisions

1. **Probe a lexicon refusal, not a 401.**
   - Hosts forward unknown methods only for signed-in callers, so they answer 401 to any method they don't serve themselves. A 401 says nothing.
   - The params refusal happens only where the method is registered: a PDS validates params before auth and before proxying.
   - The probe matches the `@atproto/xrpc-server` message prefix (`Space.GetSpace.INVALID_PARAMS`). A PDS that doesn't register the method can't produce it. "No service configured for com.atproto.space.getSpace" names the method too, so the match is on the prefix, not the NSID alone.
   - Alternative: unauthenticated `listSpaces`, answered 401 by a beta PDS. Rejected because Bluesky's PDSes and entryway answer 401 to everything.
   - Alternative: delete the check and let the scope decide, as data-and-auth.md once planned. Rejected because PDSes before 0.6.0 remain, and the sign-up page would lose its check.
2. **What the answers mean.**
   - 501 and every other 4xx with an XRPC error body mean `Unsupported`: the call was forwarded and refused.
   - A 4xx without one (a bare 404, an HTML page) means `Unknown`: whatever answered isn't speaking XRPC. That might not be a PDS at all, or it might be a proxy in front of one. `XrpcException.isXrpcError` tells them apart, as `toDataError` already did.
   - 401 and 403 mean `Unknown`: an entryway, or a session whose grant lacks space scopes, can't tell.
   - A 5xx and a network or decoding failure mean `Unknown`.
   - `Unknown` keeps today's meaning: the scope decides, and the sign-up page shows the host as unchecked.
3. **Session probes go out authenticated.** The session's PDS client carries DPoP auth, so a PDS without Spaces forwards the call to its AppView and gets `MethodNotImplemented` back instead of a 401. An unauthenticated probe of the same PDS would only learn `Unknown`.
4. **Wipe rather than migrate.** Upstream squashed the alpha's account-manager (008–013) and actor-store (002–011) migrations into new ones, so an alpha database can't migrate. Local space data is throwaway.

## Risks / Trade-offs

- [`@atproto/xrpc-server` rewords its params error] → The probe reads `Unknown` (a 400 that doesn't match is `Unsupported`, though). `SpacesSupportTest.theProbeReadsEachAnswer` pins the measured answers, and each PDS bump re-measures them (docker.md).
- [`bsky.social` reads "Couldn't check this host" on Create an account] → That's accurate without an account. After sign-in, the session's own probe of the athlete's PDS decides.
- [A third-party PDS validates nothing and proxies unauthenticated calls to a Spaces-capable AppView] → No such AppView exists. It would read `Supported`, and the PDS would refuse the first space write.
