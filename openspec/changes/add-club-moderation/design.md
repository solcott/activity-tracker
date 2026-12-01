# Design

## Context

- **What the app has today.** `moderation/labels` trusts exactly two labelers (ours and Bluesky's) over `subscribeLabels`, and `moderation/reports` sends reports to our labeler.
- **What Atmosphere Groups adds.**
  - Moderation is per group. Labels are records in the subject's space, written as the group, with values from the group's `org.atgrp.labeler`.
  - Reports and appeals go through `org.atgrp.mod.*` on the group's host, and moderators query and resolve subjects there.
  - The spec has no ban record: removing someone deletes their membership.

## Goals / Non-Goals

**Goals:**
- Clubs moderate themselves with standard records.
- A club's power stops at its own spaces.
- App-wide moderation is unchanged.

**Non-Goals:**
- A club moderating members' activities. Those live in the members' own repos and tier spaces, and the club feed only references them. A club can remove the member.
- A club labeling accounts app-wide.

## Decisions

- **Scope of club labels.** The AppView honours a label record only when it was written by the club account, sits in one of that club's spaces, and names a subject in that club's spaces. Anything else is ignored. A club `!takedown` therefore hides a thread in the club and nothing elsewhere. The app's own labels still apply on top.
- **Ingest.** Labels arrive as records through the existing space sync, not through `subscribeLabels`, so there are no new streams. They are stored in the label tables with `src` = the club DID and a `scope` = the club.
- **Reports.** Inside a club, the report sheet offers "Club moderators" (the default for content in a club) and "Activity Tracker". It submits with the reporter's service auth to the club's host through `submitReport`.
- **Queue.** Built on `mod.querySubjects` and `updateSubject` with the group session, so the host stays the source of truth for report state. The AppView stores no reports.
- **Bans.** Deleting the membership is the spec's removal. To keep someone out, we need the host to refuse their `requestJoin` and invites. That's a check against group-host:
  - If the host offers a denylist, use it.
  - Otherwise, set a `banned` role with no grants and keep the membership, so the member counts as banned rather than removed. The AppView treats a `banned` role as a non-member everywhere.

  This is recorded as task 1 (a spike).
- **Rules on joining.** Join and Request show the rules in a sheet with "Agree and join". The agreement is client-side only, since the spec has no record for it.
- **UI.** The queue is a settings page in the settings split. Each report row has the subject preview, reason, reporter count and age. The actions are a menu, with take down as the destructive action and a confirm step. A subject's history is a strip that opens in place.

## Risks / Trade-offs

- [A rogue club admin takes down everything] → Scope keeps it inside their club. App moderators can still act on the club account itself.
- [The `banned`-role workaround is non-standard for other apps] → Prefer the host's denylist. Raise the gap with the Atmosphere Groups working group.

## Open Questions

- Whether club-defined label values carry blur or warning severity choices, as Bluesky labelers' definitions do (proposed: yes, read from `labelValueDefinitions`).
