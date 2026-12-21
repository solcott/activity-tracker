# Tasks

## 1. The AppView query (design D4)

- [x] 1.1 Add `app.activitytracker.actor.searchActorsTypeahead` (`q` 2–64, `limit` 1–8) and `actor.defs#actorSuggestion` with the lexicon-change skill (JSON, generated model, `Nsid` alias, `generateLexiconDetektTypes`); verify with `lintLexicons` and `:core-lexicon:jvmTest` (`LexiconMirrorTest`).
- [x] 1.2 Add `ActorTypeahead` (prefix ranking: exact handle, handle prefix, name prefix, name word prefix from 3 characters; `accountShownTo(null, …)`, `served`, `findableBy`), its `xrpcQuery` route, and the vendor migration with `varchar_pattern_ops` indexes on `actors.handle` and `lower(display_name)`; verify with `:server-appview:test` tests over Jetstream-committed actors: the ranking, a 1-character and a 65-character query refused, a switch-opted-out and a `!no-unauthenticated` athlete left out (within the indexed record's minute), a taken-down and a reserved-name account left out, only did/handle/displayName/avatar in the response, and the same answer with service auth.
- [x] 1.3 Add the query's entry to `privacy-model.md` (what it returns, to whom, under the signed-out filter); verify by reading it against `profile/signed-out-visibility`.

## 2. Bluesky's typeahead (design D5)

- [x] 2.1 Add `lexicons/app/bsky/actor/searchActorsTypeahead.json` to the `bsky` entry's `vendor` and `watch` lists and copy it with `updateUpstream -Psource=bsky -Pto=<current pin>`, list the unresolved `app.bsky.actor.defs#profileViewBasic` ref in `lintExclusions` with its reason, and map it in `core/lexicon-atproto/lexicon-overrides.json` to a hand-written `BskyActorSuggestion` with the query's descriptor in `AtprotoNsid`; verify with `checkUpstreamPins`, `lintLexicons` and `:core-lexicon-atproto:jvmTest`, including decoding a recorded Bluesky response that carries fields we don't model.
- [x] 2.2 Add `BlueskySearchSetting` (`key_value`, off by default) and `BlueskyPublicAppView` (AppScope, no authenticator, base URL from `AppConfig`) in `:core-data-auth`; verify with `:core-data-auth` jvm tests over a `MockEngine`: nothing is requested while the setting is off, the query is sent when on, and a 429 or an unreachable host surfaces as unavailable rather than an exception.

## 3. Remembered accounts and sign-out (design D1, D2)

- [x] 3.1 Add the `known_account` table (`AppDatabase` version bump, auto-migration, schema exported by the build) and `KnownAccounts` (remember, refresh, forget, cap of 10, most recent first) in `:core-data-auth`; call `remember` from a completed sign-in, `refresh` from a session step after the own profile loads, and `forget` from `left()`; verify with jvm tests over `inMemoryDatabase()`: a sign-in remembers, a handle change replaces the row, the eleventh drops the oldest, leaving forgets, and a migration test from the previous version.
- [x] 3.2 Add `forget` to `AuthRepository.endSessionNow` and `AccountEvent.SignOut(forget)` through `SignOutCheck`; verify with `AuthRepository` and Account presenter tests that Sign out keeps the account, Sign out and forget removes it, both ask first with work pending, and the queued writes still upload when the DID signs in again.
- [x] 3.3 Add the Account page's "Sign out and forget this account" row under Sign out on Compose (`AccountUi`) and iOS (`AccountView`), with its string in `strings.xml` and the iOS catalog (`generateIosResources`); verify with an `AccountUiTest` sending `SignOut(forget = true)`, the Account screenshot references, and the iOS Account snapshots.
- [x] 3.4 Add the remembered-accounts entry to `privacy-model.md` (on the device only, never sent); verify by reading it.

## 4. Suggestions and the handle check in the presenter (design D3, D6)

- [x] 4.1 Add `HandleSuggestions` (fields, `offer`, `status`, events) and `handleMissing` to `LoginState` in `:feature-login-api`, with the headings, the offer's lines and the Forget label in `LoginTexts`; add its samples (device list, AppView matches, Bluesky results, the offer explaining, on, loading, unavailable, no matches, handle missing) to `LoginSamples`; verify with `SharedTextNamesTest` or the login `-ui` text-names test and `composeStabilityCheck`.
- [x] 4.2 Add `rememberHandleSuggestions` to `:feature-login-presenter` over `KnownAccounts`, the AppView query through `AnonymousAppView`, `BlueskyPublicAppView` and `BlueskySearchSetting` (250 ms debounce, `mapLatest`, 2-character minimum, merge without duplicate DIDs, Loading after 300 ms, Unavailable keeping rows, no suggestions after a notice's prefill until edited, Pick submitting through the single flight); verify with `LoginPresenterTest` cases for each, gating the fakes where Loading is asserted, and that nothing reaches the Bluesky fake until SearchBluesky.
- [x] 4.3 Add `HandleCheck` (`resolveHandle` only) and the 600 ms check in the presenter (dot and no spaces, not after a Pick, cleared on edit, silent on other failures, a real `AuthStatus.Failed` taking precedence); verify with presenter tests for a missing handle, an offline check, an edit clearing it, and Sign in staying enabled.
- [x] 4.4 Run `LoginThroughHostTest` (composeApp) with the suggestions focused and a Pick; verify it passes through the presenter host.

## 5. Compose UI (design D7)

- [x] 5.1 Make `NoticeOrPromises` a three-way slot on Android (suggestions card bottom-anchored over the field, then notice, then promises), with `HandleSuggestionRow` (avatar, name, handle, × on device rows with its 48dp target and label), the headings, the offer row and its explaining card, and the status lines; send `Focus` from the field; verify with `LoginUiTest` cases for each sample state, the × sending `Forget`, a row sending `Pick`, and the field and Sign in keeping their bounds when suggestions show.
- [x] 5.2 On desktop and web, open the suggestions as an `AppMenu` under the field that leaves focus in it, with Up/Down/Enter/Escape on the field; verify with a `LoginUiTest` under the desktop `UiPlatform` driving keys, and in the web sign-in card at its wide layout.
- [x] 5.3 Add the "Search Bluesky when signing in" switch with its line to Settings' Privacy & sharing (presenter over `BlueskySearchSetting`, `SettingsUi`, the settings-search index); verify with a Settings presenter test, a `SettingsUiTest` and a settings-search test finding it.
- [x] 5.4 Add the login and Settings screenshot previews for the new samples, run `updateDebugScreenshotTestDefaultTestSuite`, and look at every changed reference before keeping it; verify `testDebugScreenshotTestDefaultTestSuite` passes.

## 6. iOS (design D7)

- [x] 6.1 Draw the suggestions in `LoginView`'s promises slot (`@FocusState` sending `Focus`, `AppItemRow` rows with the × and a context-menu Forget, the system `Section` headings, the offer and its card with `AppSecondaryButton`, the status lines, `handleMissing` in `ErrorMessage`'s slot); verify the app builds with `xcodebuild` and the Swift export stub check passes.
- [x] 6.2 Add the Settings toggle to `SettingsView`'s Privacy & sharing; verify in the simulator's accessibility tree (`inspect`) that it reflects the login offer's choice.
- [x] 6.3 Add previews and snapshot tests for each new login sample and the Settings and Account rows, light and dark, on the iOS 26.0 simulator; look at each new reference before keeping it (`scripts/ios-test.sh`).

## 7. Integration

- [x] 7.1 On the local stack, sign in on Android, web and iOS through a suggestion; check that remembered accounts appear after sign-out and go after Sign out and forget; that an opted-out account never appears in the AppView's suggestions; that no request reaches `public.api.bsky.app` before Search Bluesky (network log on web) and that its results are marked after; and that `alcie.test` shows "No account found for that handle" on pause.
- [x] 7.2 Run `./gradlew check`; verify it passes.

## Workflow follow-up

- Archive with `openspec-archive-change` once merged.
