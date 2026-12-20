# Design

## Context

See proposal.md for why. What the code has today:

- **Sign-in.**
  - `LoginState` holds the handle as the presenter's `TextFieldState`, and `LoginEvent` is only Submit, Cancel and CreateAccount.
  - `AuthCoordinator.signIn` calls `OAuthClient.startAuthorization`, which already resolves the handle before the browser opens. A missing handle becomes `AuthStatus.Failed(FindAccount)`, shown as "No account found for that handle" under the field.
- **The login screen's layout** (`signin-safety-redesign`'s contract).
  - The promises card, or one notice in its place, sits above the field.
  - The field, Sign in and Create an account stay at thumb height, and a notice never moves them.
- **Remembered accounts.**
  - Nothing remembers accounts on the device. `AuthRepository.lastEnd` is in memory only.
  - Sign-out (`endSessionNow`) runs every `AccountCleanup`, and leaving runs `left()`.
- **The AppView.**
  - `ActorSearch` needs a viewer and matches anywhere in the handle or name.
  - The signed-out filter (`accountShownTo(null, …)`, then `served`, `signedOutHidden`, `bskyNoUnauthenticated`) already works without a viewer.
  - Trigram GIN indexes serve handle and name matching from 3 characters.
  - Queries without service auth share one per-address bucket, 120 a minute by default (`dev/rate-limits`).
- **Pieces to reuse.**
  - Device-wide settings live in Room's `key_value` (`PhotoReminderSetting` is the template).
  - `AnonymousAppView` is the AppScope XRPC client for queries without a viewer.
- **Bluesky.**
  - No `app.bsky.actor` query is vendored, and no client calls Bluesky's AppView.
  - `public.api.bsky.app` answers `searchActorsTypeahead` with `access-control-allow-origin: *` (checked 2026-12-20), so the web app can call it directly.

Decided with the user:
- The client calls Bluesky directly.
- Every sign-in is remembered, and forgotten from the list or by a second sign-out row.
- The field checks a full-looking handle when typing pauses.
- On phones the suggestions take the promises' slot; on desktop and web they open as a menu under the field.

## Goals / Non-Goals

**Goals:**
- Every rule of `auth/handle-typeahead` on Android, desktop, web and iOS, with one presenter and two UIs.
- No more traffic than typing needs: debounced, cancelled when superseded, nothing sent to Bluesky before the opt-in.
- The AppView query reveals nothing a signed-out visitor couldn't already open.

**Non-Goals:**
- Switching between several signed-in accounts. The list only fills the field.
- Syncing the remembered list across devices.
- Searching AppViews other than ours and Bluesky's.
- Bluesky's other actor fields (labels, viewer state, verification) in suggestions.

## Decisions

### D1. Remembered accounts are a Room table in `:core-data-auth`

`KnownAccounts` (AppScope) keeps the remembered accounts in a `known_account` table:
- `did` (primary key), `handle`, `display_name`, `avatar_url`, `last_signed_in_at`.
- Capped at 10 rows, dropping the oldest.

Writing it needs an `AppDatabase` version bump and an auto-migration. It exposes `Flow<List<KnownAccount>>`, `remember`, `refresh` and `forget`.

How it is written:
- **On sign-in:** a completed sign-in calls `remember(did, handle)` from `AuthRepository`.
- **Name and avatar:** they arrive when the session first reads the athlete's own profile (`ProfileRepository`'s own-profile flow), through a session step in `RepositorySessionSteps` that calls `refresh`. Until then a row shows the handle alone.
- **Leaving:** `left()` calls `forget`.

Why not alternatives:
- **A JSON list in `key_value`:** it avoids a migration, but gives no flow per row, needs hand-rolled capping and ordering, and serializes a non-lexicon model outside `AtJson`'s purpose.
- **An `AccountCleanup` that forgets:** cleanups run on every sign-out, and a plain sign-out must keep the account.

### D2. Forgetting on sign-out is a parameter, not a second path

`AuthRepository.endSessionNow(forget: Boolean)`, and through it Account's `AccountEvent.SignOut(forget)`, keeps one sign-out path. `SignOutCheck`'s pending-work question already wraps it and carries the flag through.
- Forgetting runs after the session ends, so a failure to forget can't leave someone signed in.
- Queued writes stay keyed by DID, so they still upload when that DID signs in here again (account-page scenario).

### D3. A suggestions sub-state owned by a holder in the login presenter

`HandleSuggestions` (`@Immutable`, in `:feature-login-api`) carries its own `eventSink`, following the compose-screens sub-state pattern.

| Fields | Events |
|---|---|
| `shown` (whether to draw it) | `Focus(Boolean)` |
| `device` | `Pick(handle)` |
| `appView` | `Forget(did)` |
| `bluesky` | `OfferBluesky`, `SearchBluesky`, `NotNow`, `TurnOffBluesky` |
| `offer`: None, Offer, Explaining or On | |
| `status`: Idle, Loading, Unavailable or NoMatches | |

`LoginState` gains `suggestions` and `handleMissing: Boolean`. `rememberHandleSuggestions(handle, …)` in `:feature-login-presenter` owns them:
- It reads the field through `snapshotFlow { handle.text }`, debounced by 250 ms, without repeats, with `mapLatest` so a newer query cancels an older one.
- It queries only from 2 characters.
- It merges the three sources in order and drops a DID already listed.
- It shows Loading only if nothing has come back 300 ms after the query.
- A 429, an unreachable server or a server failure gives Unavailable and keeps earlier rows, so sign-in is never blocked.
- A Pick fills the field and runs the presenter's Submit, through the same single flight, so a double tap starts one sign-in.
- The "edited since a notice filled it" rule is the holder comparing the text with the prefill.

The rules both UIs need are getters on the contract:
- when to show the offer;
- the group headings;
- which row is the first Bluesky one;
- the accessibility label of the Forget button ("Forget alice.test on this device").

These go in `LoginTexts` (`AppText`), so Swift writes none of them again.

### D4. The AppView query: `app.activitytracker.actor.searchActorsTypeahead`

The lexicon is a new query in the generated `actor` namespace:
- **Parameters:** `q`, 2 to 64 characters, and `limit`, 1 to 8, default 8.
- **Output:** `actors`, a list of a new small def `actor.defs#actorSuggestion` holding `did`, `handle`, `displayName` and `avatar`. This keeps it to what the spec allows, where `profileViewBasic` also carries labels, sports and the latest activity.

The route uses `xrpcQuery` and ignores any viewer, so a signed-in caller gets the same answer.

`ActorTypeahead` matches by prefix only, ranked:
1. the exact handle;
2. a handle prefix;
3. a display-name prefix;
4. from 3 characters, a word prefix of the name.

It filters through `accountShownTo(null, …)`, then `served`, then `findableBy`'s reserved names, as `ActorSearch` does for a signed-out viewer. A matched handle reveals nothing new: the same account's signed-out profile page is open to anyone.

A new vendor migration (`db/vendor/postgresql`, next V) adds `varchar_pattern_ops` b-tree indexes on `actors.handle` and `lower(display_name)`, so 2-character prefixes don't scan. H2 needs none for tests.

Why not alternatives:
- **Reusing `searchActors` with an optional viewer:** its "anywhere" matching and cursor paging don't fit a keystroke query, and its output carries more than the spec allows.
- **A per-route rate limit:** debouncing keeps a typed handle to a handful of queries. The shared bucket's 120 a minute is ample, and Unavailable covers the rest. Left for later if the metrics say otherwise.

### D5. Bluesky's typeahead: vendored query, hand-written descriptor, AppScope client

- **Vendoring:** `updateUpstream -Psource=bsky` adds `lexicons/app/bsky/actor/searchActorsTypeahead.json` to the bsky entry's `vendor` and `watch` lists.
  - Its output refers to `app.bsky.actor.defs#profileViewBasic`, whose file pulls in much of Bluesky's graph, so `actor/defs.json` is not vendored.
  - The unresolved ref is listed in `lintExclusions` with that reason.
  - `lexicon-overrides.json` maps the ref to a small hand-written `BskyActorSuggestion` (`did`, `handle`, `displayName`, `avatar`), read with unknown fields ignored.
- **Client:** `BlueskyPublicAppView` (`:core-data-auth`, AppScope) is an `XrpcClient` with no authenticator.
  - Its base URL is `public.api.bsky.app`, taken from `AppConfig` so tests can point it at a `MockEngine`.
  - The local stack keeps the real host: the search is opt-in, and a local `.test` account won't be found there anyway.
- **The device choice:** `BlueskySearchSetting`, a `key_value` flag modelled on `PhotoReminderSetting` and off by default. Both the login holder and Settings read and write it.

Why not through our AppView: the user chose direct. Bluesky sees the athlete's IP and query, which the offer's sentence says, and our AppView carries none of that traffic.

### D6. The handle check on pause

`HandleCheck` (`:core-data-auth`) calls `IdentityResolver.resolveHandle` only, not the DID document or the PDS.
- **Trigger:** the presenter runs it from the same text flow, debounced by 600 ms, when the text has a dot, has no spaces and wasn't just filled by a Pick.
- **Result:** `HandleNotFoundException` sets `handleMissing`. Any other failure, and any edit, clears it.
- **Display:** the UI shows it in the failure slot with the existing `error_sign_in_find_account` string. A real `AuthStatus.Failed` takes precedence.
- Sign in stays enabled, since DNS and `.well-known` lookups can miss briefly. The real check at Submit is unchanged.

### D7. What each platform draws

**Phones.**
- Compose on Android, whatever the width, since the software keyboard is the reason.
- The iOS `LoginView`, on iPad too.
- `NoticeOrPromises` becomes a three-way slot: the suggestions card while `suggestions.shown`, else a notice, else the promises.
- The card anchors to its bottom edge, so a short list sits on the field.
- Focus reaches the presenter as `Focus(true/false)`: `onFocusChanged` on Compose, `@FocusState` on iOS.

**Desktop and web.**
- The suggestions open as an `AppMenu` anchored under the field that doesn't take focus.
- Arrow keys and Enter are handled on the field: `onPreviewKeyEvent` moves a highlighted index and Enter sends `Pick`, else Submit. Escape closes it.
- The web sign-in card keeps its layout.

**Rows.** A shared `HandleSuggestionRow` (`:feature-login-ui`) and an iOS `AppItemRow` each hold:
- a 40 dp or pt avatar;
- the name in semibold, falling back to the handle;
- the handle in muted text;
- a trailing × only on device rows, a 48 dp or 44 pt target. iOS also puts Forget in the row's context menu.

**Headings.** "On this device" and "On Bluesky · not using Activity Tracker yet" are `AppSectionHeader` or the system's `Section` header.

**The Bluesky offer.**
- It is an `AppTextButton` row.
- Explaining it is an `AppNotice`-shaped card in the list, with Search Bluesky as `AppSecondaryButton` (Sign in stays the screen's one filled button) and Not now as a text button.

**Other states.** Unavailable, NoMatches and Loading are one muted line each, or an `AppProgress` line.

**Account page.** It gains a second plain row under Sign out on both UIs.

**Settings.** Settings gains the switch row under Privacy & sharing, with its settings-search entry (`ui/settings-search`).

### D8. Privacy catalogue

`privacy-model.md` gains three entries:
- the typeahead query: what it returns, to whom, under the signed-out filter;
- the device's remembered accounts: on the device only;
- the Bluesky search: nothing leaves before the opt-in, and after it the typed text and the device's IP go to Bluesky.

## Risks / Trade-offs

- **A shared computer shows past accounts.**
  - Mitigation: the list holds only what each account's public profile shows. The sign-out-and-forget row and the × on each row remove it. A browser's private window keeps nothing after it closes.
- **Prefix matching misses a middle-of-handle typo.**
  - Mitigation: an exact handle still signs in, and the pause check says when it doesn't exist.
- **Bluesky changes or rate-limits its public endpoint.**
  - Mitigation: Unavailable keeps sign-in working. The vendored file is watched weekly (`track-upstream-lexicons`).
- **Two-character queries are costly on a large actors table.**
  - Mitigation: the pattern-ops indexes, a limit of 8 and the client's debounce.
- **The unauthenticated bucket is shared with signed-out pages.**
  - Mitigation: about 10 queries per handle typed. Unavailable is shown rather than an error.

## Migration Plan

- **Room:** `AppDatabase` version bump with an auto-migration adding `known_account`. Accounts signed in before the update appear after their next sign-in.
- **AppView:** one Flyway vendor migration adding indexes. The new route is additive.
- **Clients** that predate the route never call it. Rolling back the AppView makes suggestions Unavailable, and sign-in is unaffected.
