# Design

## Context

- **The AppView already answers queries without a viewer.** `xrpcQuery`/`xrpcFeatureQuery` (`api/Routes.kt`) take service auth as optional, and `visibleTo(null)` (`api/TierAccess.kt`) admits Public rows of served accounts and records only (`servedToAll`, `api/Moderation.kt`). `getActivity`, `getActivityStreams`, `getPost`, `getComments` and the counts are therefore reachable today by anyone who calls them without a token. So the server side needs no new routes. It needs the opt-out added wherever a query has no viewer, and its own rate limit.
- **Bluesky precedent:** the AppView already indexes `app.bsky.graph.block` from Jetstream for athletes with a profile, and backfills it per account (`bsky_block_backfill_failures`). `app.bsky.actor.profile`'s self-labels follow the same path.
- **Signed out on the web** (from `web-signed-out-site`, which this change follows): `App.kt` wraps `LoginScreen` in `WebSignedOutShell` (signed-out `WebHeader`/`WebFooter`, `LocalWebChrome`, `LoginShellActions`). `LinkRequests` holds the waiting link, `WaitingLinks.shared` names its kind (`SharedPage`), and `LoginNotice.Shared` shows it. `BrowserHistorySync` keeps a waiting link's path in the address bar.
- **The pages:** `ActivityDetailPresenter` and `PostPagePresenter` are session-scoped and read through the session's repositories (Room, outbox, `SessionClients`), so they can't run signed out. Their UIs (`ActivityDetailUi`, `PostPageUi`) draw from `ActivityDetailState` and `PostPageState`.
- **Settings:** the Privacy & sharing card (`SettingsUi`) is page rows. The profile record is written by `ProfileRepository` through the outbox.

## Goals / Non-Goals

**Goals:**
- One sign-in: every act on a signed-out page leads to the front page that `web-signed-out-site` built, never a second form.
- The signed-out page reuses the signed-in page's UI, so the two can't drift apart.
- The opt-out applies to every viewer-less query at once, not only to the two pages.

**Non-Goals:**
- Signed-out profiles, clubs, places, All data, comment or like lists.
- Link-preview cards (Open Graph) or server-rendered HTML.
- Signed-out pages on Android, desktop or iOS.
- Commenters' or likers' names beyond Public comments.

## Decisions

### Server: the opt-out lives in `servedToAll`
- **One predicate.** `servedToAll(author, …)`, the null-viewer branch of `served`, gains `not(signedOutHidden(author))`. Every viewer-less read (`visibleTo(null)`, `listed(null, …)`, `isAccountServed(did, null)`) then drops opted-out athletes: their activities, posts, comments (by the commenter's DID), profile, and list entries. *Alternative:* filtering in the two page queries only. Rejected: the other queries are just as reachable without a token, and an athlete who opts out means everywhere.
- **Storage.** `actors.signed_out_hidden` (the app's own field, from `actor.profile`) and `actors.bsky_no_unauthenticated` (the label), both boolean, default false, in a Flyway migration. `signedOutHidden(author)` is an `exists` over `actors` where either is true. An athlete with no `actors` row has no indexed data to hide.
- **The field.** `actor.profile` gains `hideWhenSignedOut: boolean`, absent meaning shown, through the `lexicon-change` skill (JSON, the generated mirror, `LexiconMirrorTest`, the indexer). It says nothing private: whether you're shown signed out is itself public, as Bluesky's label is.
- **The label.** `Nsid.BSKY_ACTOR_PROFILE` joins `indexedCollections`. The indexer reads only the record's `labels` (`com.atproto.label.defs#selfLabels`), only for DIDs with an `actors` row, and sets or clears `bsky_no_unauthenticated`; a delete clears it. When an athlete's `actor.profile` is first indexed, a one-off fetch of their `app.bsky.actor.profile/self` through the guarded client fills the flag, backing off as the block backfill does. Repo reindex rereads it.
- **Privacy catalogue.** `privacy-model.md` gains "A viewer who isn't signed in" per feature: Public only, no tier space, opted-out athletes as not served, comments only for everyone.

### Server: a second rate limit for viewer-less queries
`ops/RateLimits.kt` registers a second named `RateLimit` (`anonymous`, `RATE_LIMIT_ANONYMOUS_PER_MINUTE`, 120 by default from env, 0 off, off in `AppViewConfig`'s default) keyed by the same client address. It applies to `GET /xrpc/*` requests with no `Authorization` header, in addition to the global limit. *Alternative:* exempting the web app's `Origin`. Rejected: an `Origin` header is the caller's to write, and the web app's calls come from visitors' browsers anyway.

### Client: an anonymous read path in `AppScope`
- **`AnonymousAppView`** (`:core-data-feed`, `AppScope`): an `XrpcClient` on the AppView with no authenticator, and the handful of reads the pages need (`activity`, `streams`, `post`, `comments`), each mapping `NotFound` to null. It stores nothing: no Room, no outbox, no cache beyond the presenter's state.
- **The screens:** `SharedActivityScreen(uri)` in `:feature-detail-api` and `SharedPostScreen(uri)` in `:feature-post-api`, on the app-scoped Circuit. `SharedActivityPresenter` and `SharedPostPresenter` (in the features' `-presenter` modules) build the same `ActivityDetailState` and `PostPageState` the signed-in presenters build, from the anonymous answers, through the pure view-model builders both share. Owner actions, editing, segments, Together with, likers, reposters and quotes are absent from those states. *Alternative:* separate signed-out UIs. Rejected: they would drift from the page they claim to show (pick 1A).
- **`SignedOutViewer`** in each state (`null` when signed in) carries the author's name for the sign-in card and routes every act to one event, `AskSignIn(reason)`. The UIs draw the sign-in card (side pane after the social card, or after it on a phone) when it is set, and send Like, Comment, Repost, Quote, the counts, the author and every link there. `SignInReason`: `Like`, `Comment`, `Repost`, `MoreFrom(author)`, `Open` (lives in `:feature-login-api`).
- **To the front page:** `AskSignIn` puts `LoginScreen` on the signed-out back stack with the reason, which `LoginPresenter` turns into `LoginNotice.Shared(page, reason)`, and `LoginTexts` into the sky's heading ("Sign in to like this activity", "Sign in to comment", "Sign in to see more from alice"). The waiting link stays in `LinkRequests`, so sign-in opens the shared page signed in. Browser Back pops to the shared page (`BrowserHistorySync` pushes the front page over it, keeping the shared path in the address bar while signed out).
- **Which page shows signed out:** in `App.kt`'s web signed-out branch, `WebSignedOutShell` starts on `SharedActivityScreen`/`SharedPostScreen` when `WaitingLinks` names an activity or post page (not its sub-pages), and on `LoginScreen` otherwise. A null answer (not served to a viewer who isn't signed in, for any reason) replaces the shared screen with `LoginScreen` and its usual shared notice, so every case looks the same (pick 4A). A network failure shows the content-loading failure with retry, not sign-in.
- **The sky:** an activity's `AppTopBar` already titles the page; under the signed-out frame its subtitle is the author line. The post page's title becomes the author's name.

### Settings: a switch strip
`SettingsState` gains `signedOutShown: Boolean` and `bskyHidesSignedOut: Boolean` (the latter from the AppView's profile view, a new `actorView.signedOutLabel` field served only to the athlete themself). The Privacy & sharing card draws the shared switch strip after Privacy zones; toggling writes the profile through `ProfileRepository` (outbox). iOS `SettingsView` draws the same row natively. Settings search gains its keywords.

### noindex
`webApp`'s `index.html` carries `<meta name="robots" content="noindex">`, and the AppView's web host sends `X-Robots-Tag: noindex` for the app's paths. The app has no server rendering, so there is nothing else to index.

## Risks / Trade-offs

- **[Public records stay public]** An opted-out athlete's Public records are still in their repo, readable by any app or crawler of the network. → The switch's line says so; the switch governs this app only, as Bluesky's label does.
- **[Shared builders may not be pure]** If `ActivityDetailState`'s builders lean on session repositories, the signed-out presenter can't reuse them. → Task 3.1 lifts what's needed into pure functions first; if a part can't be, it's left out of the signed-out page rather than duplicated.
- **[Label lag]** A label set in Bluesky takes effect when Jetstream delivers the record (seconds), or at the account's first index via the backfill. → The spec allows a minute; repo reindex repairs a miss.
- **[Scrapers]** Signed-out reads make bulk scraping of Public data easier. → The anonymous limit and `noindex`; the data was already public in repos.
- **[Counts include likes from opted-out athletes]** A count names no one, so it is kept.

## Migration Plan

- The migration adds two boolean columns, not null, default false; no backfill is needed for the app's field (absent = shown). The Bluesky label fills as accounts are next indexed and through the one-off backfill.
- The client change ships behind nothing: until the AppView is deployed with the opt-out, the web client must not ship. Tasks order the AppView first.
- Rollback: revert the client to always show `LoginScreen` signed out; the columns can stay.
