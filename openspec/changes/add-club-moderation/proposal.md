# Proposal

## Why

Once clubs hold discussions and events, members will need to report posts and moderators will need to act on them. Atmosphere Groups makes each group its own moderation service: reports come in through `org.atgrp.mod.*`, decisions are labels written as the group (`!takedown`, `!hide`, and the club's own values), and there are appeals. The app's own labeler and Bluesky's keep applying everywhere. A club's labels apply only inside that club. Depends on `add-clubs-core`, and is mostly useful after `add-club-discussions` and `add-club-events`.

## What Changes

- **Rules on joining.** Joining a club that has rules shows them first, and the athlete agrees before joining.
- **Report to the club.** Any thread, comment, event or member in a club can be reported to the club's moderators with a reason from the club's `org.atgrp.labeler` reason types (`org.atgrp.mod.submitReport`), as well as to the app's moderators, as today.
- **A review** for admins and moderators that takes open reports one at a time: the subject, its reasons, its history, and Keep, Hide, Take down, Remove member and Ban member (`mod.querySubjects`, `querySubjectHistory`, `updateSubject`). Open reports wait on Manage club's People and in the Inbox, one card per club.
- **Club labels.** `com.atproto.label.record` records written as the club in its spaces. The AppView honours them only for subjects in that club's spaces:
  - `!takedown`: served to no one but the author.
  - `!hide`: collapsed.
  - The club's custom values are shown as warnings.
- **Removal and bans.** Removing a member deletes their membership. A ban also keeps them out: they can't request to join or accept an invite.
- **Appeals.** A member whose content was taken down can appeal (`mod.submitAppeal`) and see the outcome (`mod.querySelfHistory`).

## Capabilities

### New Capabilities
- `clubs/club-moderation`: rules on joining, club reports, the queue, club labels and their scope, removal, bans and appeals.

### Modified Capabilities
- `moderation/labels`: a third label source, a club, trusted only for subjects in its own spaces.
- `moderation/reports`: the report sheet offers the club's moderators as a destination inside a club.
- `graph/people-inbox`: a Club reports section, counted in the Inbox's number.

## Impact

- Lexicons: the `org.atgrp.mod.*` mirror and `org.atgrp.labeler`.
- AppView: indexing club label records from club spaces, scoped per club, in the label tables with a source of club DID.
- Clients: the report sheet, the review (from Manage club and the Inbox), rules on joining, and the appeal flow.
- A ban needs a host feature: see design.

## Later work (not in this change)

- Shared blocklists between clubs.
- Auto-hide after N reports.
- Moderator notes.
