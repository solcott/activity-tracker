# Design

## Context

- **Sign-in** (`LoginUi`, iOS `LoginView`) is a centred column:
  - the app name in violet and `login_intro`;
  - the expired, recording, left and Sign in again messages as loose paragraphs;
  - the handle field, an error line, the waiting line with Cancel, and Sign in.
- **Sign-in's state** comes from `LoginState` (`handle`, `status`, `expired`, `signingInAgain`, `leftHandle`) and `LoginTexts`.
- **The OAuth start** (`OAuthClient.startAuthorization`) always begins from an identifier: handle → DID → PDS → authorization server, with `login_hint`. It records `expectedDid` and checks it on completion.
- **A PDS's Spaces support** is read from `describeServer`'s temporary `spacesAlpha` flag (`SpacesSupport`). A PDS without it is public-only.
- **The report sheet** (`ReportUi`, iOS `ReportSheet`) is a `ReportScreen` SubCircuit:
  - six reasons (`ReportReasonChoice`), a note and the private-content note;
  - after sending, a thanks line and Block (`ReportState.offerBlock`), which the host confirms.
- **Moderation** (`ModerationUi`, iOS `ModerationView`) has help text, the URI field, Open, and the subject (the activity card or a comment) under "Visible to: …".
- **iOS sign-in-again rows** (`SignInAgainNoticeRow`) show an error message with an optional Sign in again button.
- **Directions:** the chosen direction is in `.impeccable/surfaces/cott-activitytracker-app-login-loginui-kt-e9d22228.md`. The DESIGN.md entries are Notices, Sign-in, and the destructive button.

## Goals / Non-Goals

**Goals:**
- Sign-in shows three promises, with the handle field and Sign in pinned at the bottom. The athlete's reason for being here replaces the promises.
- A newcomer can create an ATProto account at a host from sign-in. The app runs no PDS.
- The report sheet's reasons each say what they cover. The sent state says what happens next before offering Block.
- Moderation shows its subject as a card that says who may see it and that the look was recorded.
- One notice part on each platform, used by sign-in and the existing sign-in-again rows.
- Every rule in `auth/oauth-session`, `auth/leaving`, `ui/error-messages`, `moderation/reports` and `moderation/private-subjects` stays.

**Non-Goals:**
- Hosting accounts, or any sign-up form of our own. Sign-up happens on the host's page.
- Choosing a handle or domain for the athlete.
- Changing what a report sends, its reasons or its labeler.
- A moderation queue in the app. Moderators still paste a URI.
- Onboarding after the first sign-in (`onboard` is its own pass).

## Decisions

**1. Sign-in's layout is fixed, and only the top card changes.**
- **The page, top to bottom:** the wordmark in ink, the headline, then one card.
- **Which card:**
  - The card is the promises (three `AppText` rows in `LoginTexts.promises`), unless a notice applies.
  - A notice applies after an expiry, after Sign in again, or after leaving. Its card replaces the promises.
  - Only one notice shows, the most specific first: left, then Sign in again, then expired. The recording-still-running line goes inside the expired notice.
- **Pinned to the bottom,** above the keyboard: the field, a failure under it, Sign in (or progress), then the create-account link.
- **While waiting for the browser:** Sign in becomes the waiting line with Cancel in its place.
- **The rule lives in Kotlin:** `LoginState` gains `notice: LoginNotice?`, a sealed value computed from the existing fields, so both UIs ask one rule. The existing fields stay for the presenter.
- **Wide windows:** the column keeps `LOGIN_MAX_WIDTH`, centred. The bottom stays at the column's bottom.

**2. The promises say only what's true, and each one names its spec.**
- **The three promises:**
  - your activities live in your own ATProto account (`Architecture`: records in the athlete's repo and spaces);
  - you choose who sees each part (`feed/detail-visibility`);
  - leave any time, and your account and its other apps stay (`auth/leaving`).
- **The public-only case:** on a PDS without Spaces, the second promise doesn't hold. Before sign-in the app can't know the athlete's host, so the second promise reads "where your server supports it", with More. The Account page's existing report of a PDS without Spaces stays after sign-in.
- **The report's next steps** state only:
  - that it's sent to the app's moderators (`moderation/reports`);
  - that a non-public subject is opened only while under review, and each look is recorded (`moderation/private-subjects`).

  The mockup's "isn't told who reported" line is dropped. No spec guarantees it, since the labeler's own notifications are outside this app.

**3. Create an account starts OAuth at a host, with `prompt=create`.**
- **A host-first start:** `OAuthClient` gains `startSignUp(host: Url)`. It finds the host's authorization server from its URL (the protected-resource metadata, as `authorizationServerFor` does for a PDS) and sends PAR without `login_hint`, with `prompt=create`.
- **Completion:**
  - There's no `expectedDid`. The pending authorization records the host's issuer instead.
  - On completion the token response's `sub` is the new DID. The client resolves that DID and requires its PDS's authorization server to be the issuer that issued the tokens: the check the atproto OAuth profile requires when no DID was known ahead.
  - If that fails, the session is refused and the athlete is told sign-up couldn't be finished.
- **Host without `prompt=create`:** a host whose authorization-server metadata doesn't list `create` in `prompt_values_supported` gets its sign-up page opened in the browser instead. The athlete then comes back and signs in with their new handle.
- **The coordinator:** `AuthCoordinator` gains `signUp(host)`, with the same statuses as `signIn`.
- *Alternative:* a sign-up page link only. Rejected as the default, since `prompt=create` brings the athlete back signed in. It stays the fallback.

**4. The host list is shared, and each host is checked live.**
- **The list:** `SignUpHosts` in `:core-data` (`auth/`) holds each listed host's name, its PDS URL and its sign-up page. It ships with Bluesky's `bsky.social` only after the check below passes in a test against the real host, and otherwise ships empty, so Another host is the only choice.
- **The Create an account page** (`CreateAccountScreen`, `AppScope`, in `feature/login`) checks each host when it opens:
  - **Spaces:** `describeServer` and `spacesAlpha`, through `SpacesSupport`'s reader.
  - **Sign-up method:** `prompt=create` support.
  - **What a row says:** "Keeps private data" or "Public only", and how sign-up works (in the browser).
  - A host whose check fails shows that it couldn't be checked, and stays usable.
- **Another host:** takes an address, checks it the same way, then offers the same sign-up.
- **Why live:** the Spaces alpha flag can change on any host, and a host may add or drop `prompt=create`. A static claim would go stale.
- *Alternative:* list hosts with no check. Rejected: sending someone to a public-only host without saying so breaks the second promise.

**5. Notices are one shared part.**
- **The parts:** `AppNotice` in `:ui-designsystem` (`ui/adaptive`), and `NoticeCard` in `iosApp/iosApp/Design`. Each draws:
  - a semibold title and one line in ink, with an optional More (`AppExplanation`'s behaviour from `settings-account-redesign`);
  - an optional action;
  - no error colour.
- **Sign-in again rows:** `SignInAgainNoticeRow` and the Compose sign-in-again notice draw a failure as `ErrorMessage`, as today. Their "sign in again" case becomes `AppNotice` with Sign in again as its action.
- **Dependency:** this change follows `settings-account-redesign`, which adds `AppExplanation`. If that hasn't landed, the notice adds its own More, and the second one to land moves it into the shared part.

**6. The report sheet.**
- **Reasons:** a choice list (`AppChoiceList` / `ChoiceList`) with each reason's one-line description from `ReportTexts.reasonDescription`.
- **The note:** keeps its optional/required label. The moderators' access note stays visible, not folded, since it's a privacy fact the athlete decides with.
- **Sent state:**
  - the thanks title;
  - a card of two numbered steps from `ReportTexts.nextSteps(target)`. The second step shows only for a subject that isn't public, because `moderation/private-subjects` only applies there.
  - then, when `offerBlock`, a card with the author's row and the block's effect ("You won't see each other anywhere", `graph/blocks`), with Done outlined and Block outlined in the error colour;
  - Block still goes through the host's existing confirmation.
- **Wide windows:** the sheet stays a sheet, centred at the platform's sheet width.

**7. Moderation.**
- **The field:** the subject field and Open stay, and the help becomes one line with More.
- **The subject card:** the author row, a visibility badge (`ModerationSubjectTexts.visibility`), then the activity's map and figures or the comment's text.
- **Under the card,** a notice: who may see it, that it's open because it's under review, and that this look was recorded. That last part is shown only for a non-public subject, matching `moderation/private-subjects`' audit rule.
- **Not under review** is a notice, not a bare line.

## Risks / Trade-offs

- **[`prompt=create` handling differs by host]** → It's checked per host from its metadata, with the sign-up page as the fallback. `startSignUp` gets tests against a fake authorization server for both paths and for a token whose `sub` resolves to another server.
- **[A sign-up whose DID can't be verified]**
  - It's refused rather than trusted, because otherwise a malicious server could claim any DID.
  - The athlete is told to sign in with their new handle, which runs the usual checks.
- **[The promises read as marketing to returning athletes]** → They're one card, the field doesn't move, and a notice replaces them whenever the athlete is back for a reason.
- **[Bluesky may not support Spaces]** → The row says so live. If no listed host keeps private data, the list shows that plainly, and the second promise's qualifier covers it.
- **[A new sign-in flow is security-sensitive]** → It reuses PAR, PKCE, DPoP and issuer checks unchanged, and only the identity step differs. It gets the same test coverage as `startAuthorization` and is reviewed with `/security-review`.

## Migration Plan

- **No data changes:** no lexicon, AppView or stored-data change.
- **Existing sessions** are untouched.
- **The OAuth client metadata** is unchanged: `prompt` is a request parameter, not a registered one.
