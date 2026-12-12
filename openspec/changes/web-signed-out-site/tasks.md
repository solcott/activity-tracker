# Tasks

## 1. Before starting

- [ ] 1.1 Read the shell brief's "Signed-out round" (`.impeccable/surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`), the sign-in brief (`.impeccable/surfaces/cott-activitytracker-app-login-loginui-kt-e9d22228.md`) and the sketch `.impeccable/mocks/decision/web-signed-out-site-details.html`. Merge `main` into the branch, and check `web-footer-everywhere` (whose About this change uses) is in it.

## 2. The waiting link's notice

- [ ] 2.1 Add `SharedPage`, `WaitingLinks` and `LoginNotice.Shared` to `:feature-login-api`, and `LoginTexts` for the notice's title and line and the sky's heading per kind. Add the strings to `:ui-resources` and the names to `SharedTextNamesTest`. Verify `LoginTexts` tests for each kind.
- [ ] 2.2 Add `AppLinkRoutes.sharedPageOf(link)` in `:app-links`. Verify a test mapping a sample link of every route to its kind.
- [ ] 2.3 Implement `WaitingLinks` in `LinkRequests` (pending, not `onShownTab`) and bind it in `AppScope`. Pass it to `LoginPresenter` and order the notice last. Verify presenter tests: a shared activity shows the notice; an expiry with a waiting link shows the expiry; Record's notification link shows none; signing in clears it.
- [ ] 2.4 Draw `LoginNotice.Shared` in `LoginUi` and iOS `LoginView` in the promises' place. Run `generateIosResources`. Verify UI tests, the login screenshots on Android, and an iOS snapshot of the notice on the 26.0 simulator.

## 3. The signed-out frame on the web

- [ ] 3.1 Give `WebHeader` and `WebFooter` a signed-out mode: the mark, Sign in link and Create an account pill (a Sign in pill under 600dp), and the footer's brand and About only. Verify screenshots of both modes at 1440dp and 390dp.
- [ ] 3.2 Add `WebSignedOutShell` and use it in `App.kt`'s signed-out branch on the web, with `LoginShellActions` for the header's Sign in (focus and scroll to the field) and Create an account. Verify a UI test that Sign in focuses the field and that desktop shows no header.
- [ ] 3.3 Lay `LoginUi` out under `LocalWebChrome`: no wordmark, the headline and its line as the sky's heading (the notice's heading when a link waits), the promises or notice beside the sign-in card from 840dp and stacked narrower, ending with the footer. Verify screenshots at 1440dp, 760dp and 390dp, with no notice, a shared link and an expiry.
- [ ] 3.4 Keep the address bar on a waiting link's path signed out in `BrowserHistorySync`, and `/` otherwise. Verify `HistoryMirror` tests and a reload on `/activity/...` signed out in the browser.

## 4. Finish

- [ ] 4.1 On the web (`scripts/dev.sh --seed alice`, `:webApp:wasmJsBrowserDevelopmentRun`), signed out: check the front page at 1440dp and 390dp, the header's Sign in and Create an account, a shared activity link through sign-in's redirect, and a reload while it waits. Record the result here.
- [ ] 4.2 Run the Impeccable finish review (`impeccable-finish-reviewer`) against the brief's round and the sketch. Apply its material fixes and record the verdict in the brief. Update DESIGN.md's "Web shell" and "Sign-in" and the sidecar, and move the change's row in `.impeccable/redesign-status.md` to done. Verify `impeccable context` shows them.
- [ ] 4.3 Run `./gradlew check`. Verify it passes.
