# Tasks

## 1. Before starting

- [ ] 1.1 Read the shell brief's "Shared pages round" (`.impeccable/surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`) and the sketch `.impeccable/mocks/decision/web-shared-pages-signed-out-details.html`. Merge `main` into the branch, and check `web-signed-out-site` (its `WebSignedOutShell`, `WaitingLinks`, `LoginNotice.Shared` and `BrowserHistorySync` change) is in it.

## 2. AppView: the opt-out and the limit

- [ ] 2.1 Add `hideWhenSignedOut` to `actor.profile` with the `lexicon-change` skill: the JSON, the generated mirror, `LexiconMirrorTest`, and the indexer into `actors.signed_out_hidden`. Verify `lexicon-auditor` and an indexer test that sets and clears it.
- [ ] 2.2 Index `app.bsky.actor.profile`'s `!no-unauthenticated` self-label into `actors.bsky_no_unauthenticated` for athletes with an `actors` row: `Nsid.BSKY_ACTOR_PROFILE` in `indexedCollections`, the Flyway migration for both columns, and a one-off backfill on an athlete's first profile index through the guarded client, backing off like the block backfill. Verify indexer tests (set, cleared, deleted, a non-athlete ignored) and a backfill test with a failing fetch.
- [ ] 2.3 Add `signedOutHidden(author)` to `servedToAll`, so every query without a viewer drops opted-out athletes. Verify tests without a viewer for `getActivity` (`NotFound`), `getPost`, `getComments` (an opted-out commenter left out and not counted), `getAuthorActivities`, a profile and a likers list, each also checked as unchanged for a signed-in viewer, and `RuleParityTest`.
- [ ] 2.4 Check `getComments` and the comment count without a viewer give only comments written for everyone, and the count matches what's listed. Fix any gap. Verify a test with a Followers-audience comment on a Public activity.
- [ ] 2.5 Serve the athlete their own label state (`actorView.signedOutLabel`, to the athlete only). Verify a test that another viewer doesn't get it.
- [ ] 2.6 Add the `anonymous` rate limit (`RATE_LIMIT_ANONYMOUS_PER_MINUTE`, 120, off in `AppViewConfig`'s default) for `GET /xrpc/*` without `Authorization`. Verify tests: the 121st query in a minute is `429` with `Retry-After` and CORS headers, a signed-in query from the same address is served, and the web app's `Origin` isn't exempt.
- [ ] 2.7 Add "A viewer who isn't signed in" to `.claude/rules/privacy-model.md` per feature, and the new limit to `appview.md`'s rate-limits line. Verify `scripts/check-agent-sync.sh`.

## 3. The signed-out pages

- [ ] 3.1 Add `AnonymousAppView` (`:core-data-feed`, `AppScope`): the AppView's reads with no authenticator, `NotFound` as null, storing nothing. Verify `MockEngine` tests that no request carries `Authorization`.
- [ ] 3.2 Lift what `ActivityDetailState` and `PostPageState` need from the session presenters into pure builders both presenters share, without changing the signed-in pages. Verify the existing presenter tests pass unchanged.
- [ ] 3.3 Add `SignInReason` to `:feature-login-api`, `SharedActivityScreen` and `SharedPostScreen` to the features' `-api`, `SignedOutViewer` and `AskSignIn` to both states, and `SharedActivityPresenter` and `SharedPostPresenter`. Add sample states to `:app-fixtures`. Verify presenter tests: a Public ride's state has no owner actions, likers, segments or Together with; a null answer asks for sign-in with the shared notice; a failure shows retry.
- [ ] 3.4 Draw the sign-in card and route every act to `AskSignIn` in `ActivityDetailUi` and `PostPageUi` when `SignedOutViewer` is set: after the social card in the side pane, after it on a phone, Create an account as a link under 600dp. The activity's sky subtitle is the author line; the post's title is the author's name. Verify UI tests (Like asks with `Like`, the author with `MoreFrom`) and screenshots at 1440dp and 390dp, with the signed-in screenshots unchanged.

## 4. The web's signed-out flow

- [ ] 4.1 Start `WebSignedOutShell` on the shared screen when `WaitingLinks` names an activity's or post's own page, falling back to `LoginScreen` on a null answer. Verify UI tests: a Public activity link shows the page, a Followers one shows the shared notice, an All data link shows the notice, and desktop shows sign-in.
- [ ] 4.2 Carry `SignInReason` into `LoginNotice.Shared` and `LoginTexts` (the sky's heading and the notice's line per reason), with the strings in `:ui-resources`, `SharedTextNamesTest` and `generateIosResources`. Verify `LoginTexts` tests per reason and presenter tests that the link still waits.
- [ ] 4.3 Push the front page over the shared page in `BrowserHistorySync`, keeping the shared path in the address bar, so Back returns to it. Verify `HistoryMirror` tests.
- [ ] 4.4 Add `noindex` to `webApp`'s `index.html` and `X-Robots-Tag: noindex` on the AppView's app paths. Verify a route test for the header.

## 5. The switch

- [ ] 5.1 Add `signedOutShown` and `bskyHidesSignedOut` to `SettingsState` and the switch strip after Privacy zones in `SettingsUi`, writing the profile through `ProfileRepository`. Add its Settings search keywords. Verify presenter tests (toggle writes one outbox profile update, the label line shows), a UI test and the Settings screenshots.
- [ ] 5.2 Draw the same row in iOS `SettingsView`. Verify an iOS snapshot on the 26.0 simulator.

## 6. Finish

- [ ] 6.1 On the web (`scripts/dev.sh --seed alice`, `:webApp:wasmJsBrowserDevelopmentRun`), signed out: open alice's Public ride and a post at 1440dp and 390dp, choose Like and go Back, sign in from the card, open a Followers ride, turn the switch off as alice and reopen. Record the result here.
- [ ] 6.2 Run the Impeccable finish review (`impeccable-finish-reviewer`) against the brief's round and the sketch. Apply its material fixes and record the verdict in the brief. Update DESIGN.md's "Web shell" and "Settings" and the sidecar, and move the change's row in `.impeccable/redesign-status.md` to done. Verify `impeccable context` shows them.
- [ ] 6.3 Run `./gradlew check` and `:server-appview:test`. Verify both pass.

## Workflow follow-up

- Deploy the AppView (2.x) before any web build that includes 3.x and 4.x.
