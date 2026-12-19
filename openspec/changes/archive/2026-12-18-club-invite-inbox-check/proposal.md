# Proposal

## Why

An invite to an athlete who has never opened Clubs looks sent and never arrives. The app can't tell beforehand. The invitee's `org.atgrp.inbox` is owner-read only, and their PDS answers anyone else `SpaceNotFound` whether or not the inbox exists. The club's host stores the invite and answers 200 either way. The old pre-check therefore turned away athletes who have an inbox, so it was removed (e3a9f08c). The one party that can learn who has an inbox without reading anyone's space is the AppView, if each athlete tells it about their own.

## What Changes

- **Athletes announce their own inbox.** Opening Clubs already ensures the inbox (`ClubRepository.ensureInbox`). Once it exists, the client tells the AppView with service auth from the inbox's authority, through `space.notifySpace` widened to accept `at:space/{caller}/org.atgrp.inbox/self` or a new `club.notifyInbox` procedure; design picks one. The call is idempotent and repeats on every Clubs open, so inboxes made before this change are announced the next time their athletes open Clubs.
- **The AppView keeps one fact per athlete.** It records that the caller has an inbox and when they last said so. It never reads the inbox and never joins it. The fact goes with the account: deleting the account drops it, and a taken-down, suspended or deactivated account's isn't told until it's active again.
- **The invite picker shows who can receive an invite.** The query the picker already calls for the people it lists (`club.getClubViews`/`membersAmong`, or a new field beside them) returns `hasInbox` for each candidate, only to a caller who may invite for that club (its owners, admins and moderators). Anyone else is never told.
- **No inbox means no invite.** A candidate the AppView has no inbox for shows "Needs to open Clubs first" in place of Invite, and the app writes nothing, so the club-invites spec's "open Clubs first" message applies again before the write. A host that refuses the write with `SpaceNotFound` still shows the same message.
- **Privacy catalogue.** `privacy-model.md` adds the fact: whether an athlete has opened Clubs, served only to club managers who are choosing whom to invite, with blocks applied (a blocked pair is never offered).

Out of scope: an inbox a PDS removes or loses after it was announced (the invite fails as it does today, and the next Clubs open re-announces it); inboxes made by other Atmosphere Groups apps that never call our AppView (their athletes show "Needs to open Clubs first" until they open Clubs here, which design may soften to "Invite anyway").

### Alternatives considered

- **Ask the invitee's PDS.** Ruled out: it hides existence from non-readers, as the emulator test showed.
- **Make the inbox's policy public-read.** Ruled out: anyone could read every invite.
- **Let the club's host report a missing inbox on the write.** That fix belongs to Atmosphere Groups' host, not to us. If a release does it, the write-time mapping we kept already uses it, and this change still covers hosts that don't.

## Design round

Small: the picker row for someone who can't receive an invite yet (its label, whether "Invite anyway" exists), on Android, desktop, web and iOS. Run the Impeccable round when design and specs are written.

## Capabilities

### New Capabilities
<!-- none -->

### Modified Capabilities
- `clubs/club-invites`: Invite people shows who can't receive an invite yet, from the AppView, before writing; "The inbox is created on first use" adds announcing it to the AppView.
- `clubs/club-records`: the AppView keeps the inbox fact, from the athlete's own announcement only, and tells it only to club managers choosing invitees.

## Impact

- **Lexicons:** `space.notifySpace` (or a new `club.notifyInbox`), and the `hasInbox` field on the view the picker reads. Both go through the lexicon-change skill: JSON, generated Kotlin, overrides, `LexiconMirrorTest`.
- **AppView:** a Flyway migration for the inbox table, the route, the view field with its manager check and block filter, account deletion and takedown cleanup, and tests. `privacy-model.md` and the `appview.md` inventory get the new fact.
- **Client:** `ClubRepository` (announce after `ensureInbox`, read `hasInbox`), `ClubInvitePeoplePresenter` and its state, the picker row in the Compose and SwiftUI UIs, strings, samples and screenshots.
- **Existing athletes:** none are announced until they open Clubs once after the release, so for a while more people show "Needs to open Clubs first" than really need to.
