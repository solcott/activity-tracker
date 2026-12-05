# Tasks

## 1. Contracts and presenter

- [x] 1.1 Add the view (People / Club) to `ClubSettingsState` with a `ViewChosen` event, offered only when the viewer may change club settings (design D1).
- [x] 1.2 Add pending invites with a Revoke event, and a member filter for clubs over 20 members, to `ClubSettingsState`; drop the inline profile fields and their Save (D2, D3).
- [x] 1.3 Move rule editing to a sheet state (title, text, Save) instead of inline fields (D3).
- [x] 1.4 Extend `ClubSettingsPresenterTest`: the view each role gets, approve and decline, revoke, a failed save putting the earlier value back.

## 2. Compose UI

- [x] 2.1 Redraw `ClubSettingsUi` as two views: People with the waiting banner, request decision cards, Invites waiting with the Invite people link, and Members as person rows with role badges and a ⋯ menu; Club as strips for Profile, Access, Rules, Features and Ownership (D2, D3).
- [x] 2.2 Redraw `CreateClubUi` as the Edit profile–style form with the Save and publish bar, for Create and Edit (D5).
- [x] 2.3 Redraw `ClubInvitePeopleUi` with relationship sections and the Invite / Invited action, and why someone can't be invited (D6).
- [x] 2.4 Lead each club's strip in Settings → Clubs with `ClubRow` (from `redesign-clubs-home`) (D7).
- [x] 2.5 Accessibility per D8.

## 3. iOS

- [x] 3.1 Redraw `ClubSettingsView`, `CreateClubView`, `ClubInvitePeopleView` and `ClubsSettingsView` per D1–D8.
- [x] 3.2 Update previews and snapshot suites: owner, admin and moderator views, no requests, create with errors, invite people.

## 4. Samples, tests, docs

- [x] 4.1 Update `ClubSamples` for each role's views, requests and invites, create and edit, and invite people.
- [x] 4.2 Update the UI tests for the views, request cards, member menus and the create form.
- [x] 4.3 Rewrite the screenshot references and look at each before keeping them.
- [x] 4.4 Add Manage club's request cards and member menu to DESIGN.md if they differ from the Inbox's and the person row's.

## 5. Finish

- [x] 5.1 Run `./gradlew check` and the iOS build and tests, and set group 12 to done in `.impeccable/redesign-status.md`.
