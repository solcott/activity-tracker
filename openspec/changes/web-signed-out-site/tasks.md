# Tasks

## 1. Before starting

- [x] 1.1 Read the shell brief's "Signed-out round" (`.impeccable/surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`), the sign-in brief (`.impeccable/surfaces/cott-activitytracker-app-login-loginui-kt-e9d22228.md`) and the sketch `.impeccable/mocks/decision/web-signed-out-site-details.html`. Merge `main` into the branch, and check `web-footer-everywhere` (whose About this change uses) is in it.

## 2. The waiting link's notice

- [x] 2.1 Add `SharedPage`, `WaitingLinks` and `LoginNotice.Shared` to `:feature-login-api`, and `LoginTexts` for the notice's title and line and the sky's heading per kind. Add the strings to `:ui-resources` and the names to `SharedTextNamesTest`. Verify `LoginTexts` tests for each kind.
- [x] 2.2 Add `AppLinkRoutes.sharedPageOf(link)` in `:app-links`. Verify a test mapping a sample link of every route to its kind.
- [x] 2.3 Implement `WaitingLinks` in `LinkRequests` (pending, not `onShownTab`) and bind it in `AppScope`. Pass it to `LoginPresenter` and order the notice last. Verify presenter tests: a shared activity shows the notice; an expiry with a waiting link shows the expiry; Record's notification link shows none; signing in clears it.
- [x] 2.4 Draw `LoginNotice.Shared` in `LoginUi` and iOS `LoginView` in the promises' place. Run `generateIosResources`. Verify UI tests, the login screenshots on Android, and an iOS snapshot of the notice on the 26.0 simulator.

## 3. The signed-out frame on the web

- [x] 3.1 Give `WebHeader` and `WebFooter` a signed-out mode: the mark, Sign in link and Create an account pill (a Sign in pill under 600dp), and the footer's brand and About only. Verify screenshots of both modes at 1440dp and 390dp.
- [x] 3.2 Add `WebSignedOutShell` and use it in `App.kt`'s signed-out branch on the web, with `LoginShellActions` for the header's Sign in (focus and scroll to the field) and Create an account. Verify a UI test that Sign in focuses the field and that desktop shows no header.
- [x] 3.3 Lay `LoginUi` out under `LocalWebChrome`: no wordmark, the headline and its line as the sky's heading (the notice's heading when a link waits), the promises or notice beside the sign-in card from 840dp and stacked narrower, ending with the footer. Verify screenshots at 1440dp, 760dp and 390dp, with no notice, a shared link and an expiry.
- [x] 3.4 Keep the address bar on a waiting link's path signed out in `BrowserHistorySync`, and `/` otherwise. Verify `HistoryMirror` tests and a reload on `/activity/...` signed out in the browser.

## 4. Finish

- [x] 4.1 On the web (`scripts/dev.sh --seed alice`, `:webApp:wasmJsBrowserDevelopmentRun`), signed out: check the front page at 1440dp and 390dp, the header's Sign in and Create an account, a shared activity link through sign-in's redirect, and a reload while it waits. Record the result here.
  - December 12, 2026, web dev server signed out (a fresh origin, so the browser's own session stayed untouched): the front page at 1440, 760 and 390 matches the sketch; the header's Sign in focuses the field and Create an account opens its sheet; at 390 the header shows the Sign in pill and the field sits bare under the promises; scrolled down, the mark returns to the top with the sky open again; `/profile/alice.test/activity/…` shows "Sign in to see this activity" with the shared notice, keeps its path in the address bar and keeps both through a reload. The expiry layout under the shell was rendered in a JVM Compose test at the three widths, since the browser can't produce an expired session. Signed in, the header at 1440 and 390 is unchanged.
  - Through sign-in's redirect (the user signing in as alice.test on the dev server): `/profile/did:plc:…/activity/3n4gl464pld7q` signed out showed the shared notice; after the PDS sign-in the Hike opened at its own path. While the callback finishes signing in (`AuthStatus.Completing`) the front page shows for a moment with sign-in busy, as plain sign-in did before; a dedicated "signing you in" state is a possible follow-up.
- [x] 4.2 Run the Impeccable finish review (`impeccable-finish-reviewer`) against the brief's round and the sketch. Apply its material fixes and record the verdict in the brief. Update DESIGN.md's "Web shell" and "Sign-in" and the sidecar, and move the change's row in `.impeccable/redesign-status.md` to done. Verify `impeccable context` shows them.
- [x] 4.3 Run `./gradlew check`. Verify it passes.
