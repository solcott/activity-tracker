# Tasks

Builds on `settings-account-redesign`'s `AppChoiceList`, `ChoiceList` and `AppExplanation`. If those haven't landed, the first of the two changes to land adds them.

## 1. Create an account: OAuth and hosts

- [x] 1.1 Add `OAuthClient.startSignUp(host)`:
  - authorization-server discovery from the host's URL;
  - PAR with `prompt=create` and no `login_hint`;
  - a pending authorization with no expected DID.

  On completion, resolve `sub` and require its PDS's authorization server to be the token issuer, else discard the session. Verify: `./gradlew :core-atproto:jvmTest` with tests against a fake authorization server for:
  - success;
  - a `sub` resolving to another server;
  - a server without `create` in `prompt_values_supported`.
- [x] 1.2 Add `AuthCoordinator.signUp(host)` with the existing statuses, and the fallback that opens a host's sign-up page. Verify: `:core-data:jvmTest` coordinator tests for both paths and a refused sign-up.
- [x] 1.3 Add `SignUpHosts` (name, PDS URL, sign-up page) and a host check (`describeServer`'s `spacesAlpha` via `SpacesSupport`'s reader, and `prompt=create` support).
  - Verify: unit tests with `MockEngine` for keeps private data, public only and unreachable.
  - Before listing `bsky.social`, check it by hand against the real host. Record what was found in this change's design.md, and list it only if it passes.
- [x] 1.4 Run `/security-review` on the sign-up flow. Verify: its findings are fixed or answered in design.md.

## 2. Shared parts and texts

- [x] 2.1 Add `AppNotice` to `ui/adaptive` (title, line, optional More and action, ink only), with `ComponentPreview` screenshots at normal and large text, light and dark. Verify: `./gradlew :androidApp:updateDebugScreenshotTestDefaultTestSuite`, then check the new references.
- [x] 2.2 Add `NoticeCard` to `iosApp/iosApp/Design` and the design gallery. Move `SignInAgainNoticeRow`'s Sign in again case onto it, keeping failures as `ErrorMessage`. Verify: gallery snapshots on iOS 26.0, and the existing snapshots that show the row updated and checked.
- [x] 2.3 Add the destructive button (`AppDestructiveButton`: an outlined pill in the error colour; iOS `.bordered` with the destructive role) to both design systems. Verify: component screenshots and gallery snapshots.
- [x] 2.4 Add `LoginTexts.promises` and the `LoginNotice` rule (left, then Sign in again, then expired with recording), with `LoginState.notice`. Also add `ReportTexts.reasonDescription` and `ReportTexts.nextSteps(target)`, and the promise, description and step strings, with `SharedTextNamesTest` entries. Verify: unit tests for the notice order and the steps for public and non-public subjects.

## 3. Sign-in

- [x] 3.1 Compose `LoginUi`:
  - the wordmark in ink, the headline, and the promises card or `AppNotice`;
  - the field, the failure, Sign in or the waiting line with Cancel, and Create an account pinned to the bottom above the keyboard, centred within `LOGIN_MAX_WIDTH` on wide windows.

  Verify: UI tests that a notice doesn't move the field, that one notice shows at a time, and that Create an account is hidden while waiting. Update `LoginScreenshots` (first open, each notice, failure, waiting, large text, wide).
- [x] 3.2 Native `LoginView` the same. Verify: `LoginSnapshotTests` updated and checked on iOS 26.0, including accessibility size and the keyboard up.
- [x] 3.3 Scaffold `CreateAccountScreen` (`AppScope`, `feature/login`) with the `new-screen` skill:
  - the hosts and their checks;
  - Another host with its address check;
  - Sign up through `AuthCoordinator.signUp`;
  - samples in `:app-fixtures`.

  Verify: presenter tests (checks load, an unreachable host stays usable, a bad address is refused, a double tap starts one sign-up) and `LinkCoverageTest` (route or `excluded`).
- [x] 3.4 Compose `CreateAccountUi` and native `CreateAccountView`. Verify: UI tests, screenshots and snapshots for checked, public-only, unreachable and Another host.

## 4. Report

- [x] 4.1 Compose `ReportUi`: the reasons as `AppChoiceList` with descriptions, the note, the visible access note, and the sent state's steps and Block card with `AppDestructiveButton`. Verify: `ReportPresenter` tests unchanged and passing, UI tests for the steps by subject, and screenshots (choosing, other needs a note, sending, failed, sent with and without Block).
- [x] 4.2 Native `ReportSheet` the same, with `ChoiceList` and `NoticeCard`. Verify: report snapshots updated and checked, and `ReportThroughHostTest` passing.

## 5. Moderation

- [x] 5.1 Compose `ModerationUi`: the one-line help with More, the subject card with its badge, the recorded-look notice for a non-public subject, and the not under review notice. Verify: UI tests and `ModerationScreenshots` updated (public, Followers activity, Followers comment, not under review, bad address).
- [x] 5.2 Native `ModerationView` the same. Verify: snapshots updated and checked.

## 6. Design system record and checks

- [x] 6.1 Reconcile DESIGN.md's Notices, Sign-in and Destructive button entries with what shipped, and list `AppNotice` and `AppDestructiveButton` in `.agents/rules/adaptive-ui.md`. Verify: DESIGN.md matches the built screens, and `.impeccable/design.json` is refreshed by the impeccable documenter.
- [x] 6.2 Run the impeccable finish review against the Sign-in surface brief on Android and iOS captures, and fix what it finds. Verify: the verdict is recorded in the brief.
- [x] 6.3 Mark group 9 done in `.impeccable/redesign-status.md`. Verify: `./gradlew check` and `scripts/check-public-safety.sh` pass.

## Workflow follow-up

- Archive with `/opsx:archive signin-safety-redesign` once every task is done.
