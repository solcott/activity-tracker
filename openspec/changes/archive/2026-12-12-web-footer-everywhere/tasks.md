# Tasks

## 1. Before starting

- [x] 1.1 Read the shell brief's "Footer round" (`.impeccable/surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`) and the sketch `.impeccable/mocks/decision/web-footer-details.html`. Merge `main` into the branch.

## 2. The footer at the window's foot

- [x] 2.1 Add `FooterAtFoot` and `LocalShowsFooter` in `ui/adaptive`. Use them in `ReadableScrollColumn`, and give `ListScreen`'s footer item the spacer measured from layout info. Verify UI tests for one blocked account (footer at the foot), a long list (footer after the last row), and a list growing past the window.
- [x] 2.2 Put `ContentStateLayout`'s loading, failure and empty states in `FooterAtFoot` on the web. Make map browse, the enlarged maps and `MapSheetLayout` pages opt out. Verify `ContentLoadingConformanceTest`, a UI test for the feed failing, and one for map browse with no footer.
- [x] 2.3 End the activity page with the footer after both columns, full width. Verify a UI test on a wide window.

## 3. About

- [x] 3.1 Add `BuildInfo.isDebug`, generated per build (debug or dev tasks true, release or distribution tasks false). Verify it with a test, and with a release `wasmJsBrowserDistribution` build that reads it as false.
  - `BuildInfoTest` passes; `:webApp:wasmJsBrowserDistribution` (2026-12-12) generated `const val DEBUG = false`.
- [x] 3.2 Add About to `WebFooter`: Privacy (from the AppView base URL plus `/privacy`, gated in release by `privacyPageApproved`), Source code in debug, and "Signed in as @handle" opening You, folded into one muted line under 600dp. Add the strings to `:ui-resources`. Verify UI tests for release, debug and narrow windows, and that the links open the right places.

## 4. The privacy page

- [x] 4.1 Draft the privacy text from `.agents/rules/privacy-model.md` in plain language. Ask the user to approve or edit it before going on; record their approval and the date here. Verify the user said yes in chat.
  - Drafted 2026-12-12 in `server/appview/src/main/resources/privacy/privacy.html`. Approved as drafted by the maintainer in chat on 2026-12-12, the "we don't sell your data, show ads, or use trackers" line included; the draft notice and the bracket came out.
- [x] 4.2 Serve `/privacy` from the AppView as a static page (no scripts, no cookies) and set `privacyPageApproved` once approved. Note the route in `.agents/rules/appview.md`. Verify an AppView test that a signed-out GET returns the page with no `Set-Cookie`, and `scripts/check-agent-sync.sh`.
  - The route, its CSP and `PrivacyPageTest` are done, and the rule note and `check-agent-sync.sh` pass; `PRIVACY_PAGE_APPROVED` is true since 4.1's approval, so release builds link the page.

## 5. Finish

- [x] 5.1 On the web (`scripts/dev.sh --seed alice`, `:webApp:wasmJsBrowserDevelopmentRun`), check a short page, the feed with the AppView stopped, the activity page, map browse, and the footer at 1440dp and 390dp. Record the result here.
  - Checked 2026-12-12 on the wasm dev build signed in as draperparks.test, at 1440 and 390: the empty feed and a one-result athlete search put the footer at the window's foot; the feed failing (its AppView queries made to fail in the page, since the running AppView belonged to another session) shows the error and Retry with the footer at the foot; alice's paned profile and a dive's activity page end with the footer full width after their content; map browse (Trails & roads) has no footer and doesn't scroll; under 600dp About folds into "Privacy · Source code · @draperparks.test". Captures in `.impeccable/review/` (kept local). The Privacy link wasn't followed: the AppView running then predates `/privacy`, which `PrivacyPageTest` covers.
- [x] 5.2 Run the Impeccable finish review (`impeccable-finish-reviewer`) against the brief's round and the sketch. Apply its material fixes and record the verdict in the brief. Update DESIGN.md's "Web shell" footer and the sidecar, and move the change's row in `.impeccable/redesign-status.md` to done. Verify `impeccable context` shows them.
  - First review (code only): fix, six material fixes applied. Second review: All data's list now holds the footer back too (applied, with a test); disposition recapture until `.impeccable/review/desktop.png` (1440) and `mobile.png` (390) exist, which need 5.1's browser run. DESIGN.md, `design.json` and the brief are updated; the status row says what's left instead of done. Third review, with the captures: fix, two fixes applied (the paned capture saved; DESIGN.md and the brief now say "one line where it fits", a longer handle wrapping whole under "Signed in as"). Status row moved to done.
- [x] 5.3 Run `./gradlew check`. Verify it passes.
  - Passed 2026-12-12 at d420c94c (`check --continue`, every test task green).
