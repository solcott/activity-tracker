## 1. Lexicons

- [x] 1.1 Vendor `app.bsky.graph.follow` (JSON, `lexicons/upstream.json` pin, `AtprotoNsid.BSKY_GRAPH_FOLLOW`, hand-written `BskyFollowRecord`) with the upstream-lexicon-bump skill
- [x] 1.2 Give `app.bsky.actor.profile` a Kotlin type (`BskyProfileRecord`: displayName, description, avatar) and drop its `exclude` in `core/lexicon-atproto/lexicon-overrides.json`; `LexiconMirrorTest` passes
- [x] 1.3 Add `app.activitytracker.graph.getBlueskyMatches` (JSON, generated graph namespace, `actors` maxLength 50, `profiles: profileViewBasic[]`)

## 2. AppView

- [x] 2.1 Route `getBlueskyMatches` with `xrpcViewerQuery`: `has_profile`, `accountShownTo(viewer)`, `notMuted`, not self, no viewer follow row; ordered as given; built with `listedProfiles`
- [x] 2.2 Tests: mixed batch (no profile, followed, requested, blocked either way, muted, taken down), order kept, 51 DIDs refused, signed out refused
- [x] 2.3 Add the query to `privacy-model.md` and `appview.md` (stores nothing, filters, call log)

## 3. Client data

- [x] 3.1 `BlueskyProfileReader` in `:core-data-profile`: read own `app.bsky.actor.profile` via `readOwnRepoRecord`
- [x] 3.2 `AvatarEdit.Reuse(blob)` through `ProfileRepository.save` and `ProfileSaves` as a `FieldChange`, no upload; test with `FakeAthletePds`
- [x] 3.3 `BlueskyFollows` (`SessionScope`): list follows newest first up to 2,000, de-duplicate, batch the AppView, `suggestionsPage(cursor)`; tests for paging, the cap, a failed read
- [x] 3.4 `OnboardingCheck` and the `onboarding.done.<did>` flag; tests for each open/not-open scenario
- [x] 3.5 `bskySuggestions.dismissed.<did>` flag with an `AccountCleanup`; a test that nothing writes an `app.bsky.*` record

## 4. Onboarding screen

- [x] 4.1 Move the edit profile form pieces Onboarding reuses (fields, limits, avatar picker) to the shared modules
- [x] 4.2 `feature/onboarding` api: `OnboardingScreen`, `OnboardingState` (step, stepCount, form, suggestions), events, `OnboardingTexts`; join `FullScreenFlows`; route in `:app-links` or `AppLinkRoutes.excluded`
- [x] 4.3 Presenter: prefill, Continue saves through the outbox (Reuse when the photo is unchanged), Skip writes nothing, step 2 only with suggestions, Done/Skip record the flag; tests including double-tap Continue
- [x] 4.4 Compose UI: Welcome with the notice, step count, Skip in the bar, Continue in the save bar, centred column on wide windows; People you know with person rows and Done; samples, UI test, screenshots
- [x] 4.5 `FeedPresenter` asks `OnboardingCheck` once per session and opens the screen; test

## 5. Suggestions in the feed and Search

- [x] 5.1 Feed: up to three suggestions under the empty message when `emptyOffersFind`, See all and Dismiss; presenter and UI tests, screenshots
- [x] 5.2 Search: the section under Recent before typing, up to five, See all and Dismiss; presenter and UI tests, screenshots
- [x] 5.3 `BlueskySuggestionsScreen` (See all): paged person rows, failure with Retry; samples, tests, link route
- [x] 5.4 Add the new strings to `strings.xml` and `SharedTextNamesTest`; `ContentLoadingConformanceTest` entries

## 6. iOS

- [x] 6.1 `OnboardingView` and `BlueskySuggestionsView`, registered in `ScreenRegistry`, aliased in `KotlinTypes.swift`
- [x] 6.2 The feed's and Search's Bluesky sections in `FeedPage` and `AthleteSearchView`
- [x] 6.3 Previews and light/dark snapshots on the iOS 26.0 test simulators

## 7. Wrap up

- [x] 7.1 Remove the BACKLOG item; update DESIGN.md (Onboarding, the Bluesky section)
- [x] 7.2 `./gradlew check` and the iOS tests pass
