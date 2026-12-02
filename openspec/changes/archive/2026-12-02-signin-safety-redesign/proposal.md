# Proposal

## Why

- **Sign-in is the first screen anyone sees.** Today it's a coloured wordmark, a paragraph, a handle field and Sign in. It doesn't say what's different about the app, and someone without an ATProto account has nowhere to go.
- **Its notices are loose paragraphs.** Expired, sign in again and left all stack above the field.
- **Reporting is where trust matters most.** The report sheet is a bare list of reasons with a paragraph, and its sent state doesn't say what happens next.
- **The Moderation page** is a stock form.

## What Changes

The direction is chosen: Ownership first. It applies on Compose (Android, desktop, web) and SwiftUI.

- **Sign-in** (`LoginScreen`, iOS `LoginView`):
  - the wordmark in ink and a short headline;
  - a card of three numbered promises: your activities live in your account, you choose who sees each part, leave any time;
  - the handle field and the filled Sign in pinned at the bottom.
- **Notices take the promises' place.** When the athlete is here for a reason, that reason's card replaces the promises, and the field and button don't move:
  - the session expired (and the recording still runs);
  - Sign in again for new permissions;
  - they just left.
- **Errors** show under the field.
- **Waiting for the browser** keeps Cancel.
- **Create an account:**
  - "New to ATProto? Create an account" under Sign in.
  - It starts the OAuth flow against a listed host with `prompt=create`, so the athlete signs up in the browser and comes back signed in.
  - Where a host doesn't support that, it opens the host's sign-up page instead.
  - The page lists hosts, each checked when it opens for whether it keeps private data (spaces), plus Another host by address.
  - The app runs no PDS.
- **Report** (`ReportScreen`, iOS `ReportSheet`):
  - one sheet with the reasons as a choice list, each with a one-line description, and the note;
  - the moderators' access note kept visible;
  - once sent, what happens next as numbered steps, then the Block offer as a card with Block outlined in the error colour.
- **Moderation** (`ModerationScreen`, iOS `ModerationView`):
  - the subject field with Open;
  - the subject as a card with its visibility badge;
  - a notice that this look is recorded.
- **`SignInAgainNoticeRow`** (iOS) and its Compose counterpart become the shared notice card.

## Capabilities

### New Capabilities
- `auth/create-account`: Create an account from sign-in. It covers the host list and each host's live check (private data, `prompt=create`), sign-up through OAuth `prompt=create`, and the fallback to the host's page.

### Modified Capabilities
- `auth/oauth-session`: the login screen's expired and Sign in again notices become the notice card in the promises' place.
- `auth/leaving`: the message after leaving becomes the same notice card.
- `ui/ios-native-shell`: the native sign-in screen shows the promises, the notice and Create an account as the shared one does.
- `moderation/reports`: the reasons' descriptions, and what the sent state says before the Block offer.
- `moderation/private-subjects`: the Moderation page's subject card and recorded-look notice, on both platforms.

## Impact

- **Auth:** `core/atproto`'s OAuth flow gains a `prompt=create` start against a chosen host, and the host list lives in shared code. The app checks each host live; `bsky.social` is listed only once it's checked by hand.
- **UI:**
  - `feature/login` (and a Create an account screen), `feature/report` and `feature/moderation` UIs;
  - iOS `LoginView`, `ReportSheet`, `ModerationView` and `SignInAgainNoticeRow`.
- **Text:** new strings for the promises, the reasons' descriptions and the report's next steps. Every claim must match what the specs guarantee.
- **Tests:** fixtures, Android screenshots and iOS snapshots.

Mockups (not committed): `.impeccable/mocks/decision/si-ownership.html`.
