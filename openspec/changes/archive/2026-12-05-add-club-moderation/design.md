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

  **Spike result (task 1.1, group-host 0.10.0 as pinned in `docker/compose.yaml`, read from the lexicons and queries the binary embeds):**
  - The host has no denylist. `requestJoin` refuses only `GroupNotFound`, `InvalidInvite` and `JoinClosed`, and its join path never consults the moderation log. Deleting a membership is recorded as an `ejectEvent` (appealable through `submitAppeal`), but an ejected account can request again and is admitted under an open policy.
  - `requestJoin` "returns the caller's existing request or membership if they have one", with or without an invite, so a kept membership does block rejoining and invites. Bans therefore use the fallback: a `banned` role with no grants and no `canAssign`, the membership kept as `[banned]` alone.
  - **Gap:** `leaveGroup` deletes the caller's own membership, refusing only `NotAMember` and `LastConfigurer`, so a banned member can leave from another client and then request to join again.

  **Decision (after the spike, chosen by the athlete):** ban with the `banned` role, and close what the app can:
  - The membership is kept as `[banned]` alone, so the host returns it to any `requestJoin` or invite.
  - The app never offers Leave to a banned member.
  - The club also writes an account label `banned` (a `com.atproto.label.record` about the member's DID) in its members space. It outlives the membership: the AppView keeps treating that DID as a non-member of the club, and Manage club marks their join requests as banned.
  - The remaining gap is accepted: a banned member who leaves from another client and rejoins under an open policy is admitted by the host, though the AppView still treats them as a non-member. Raise it with the Atmosphere Groups working group.
  - Unbanning deletes the label and gives the member back `member` (or removes them).
  - `canAssign` must name `banned` for owner (`*`), admin and moderator. Clubs created before this change have no `banned` role: an owner's session writes it the first time Ban is chosen.
- **Rules on joining.** Join and Request show the rules in a sheet with "Agree and join". The agreement is client-side only, since the spec has no record for it.
- **UI: one report at a time, also in the Inbox.** The decision round dealt three structures (seed:c76deaf8281747c66e0d9ba0df13b075):
  - **One report at a time:** a banner on Manage club's People opens a review that steps through the open reports.
  - **A Reports page in Manage club:** a strip opening every open report as decision cards.
  - **Reports in the Inbox:** each report a decision card in the moderator's Inbox.

  The athlete chose **One report at a time**, steered so the reports also show in the Inbox (sketch `.impeccable/mocks/decision/mod-triage.html`; surface brief `.impeccable/surfaces/activitytracker-app-club-clubreviewui-kt-a8807c5f.md`). The pieces follow.
- **Where reports wait.** For an owner, admin or moderator, open reports wait in two places, both opening the same review:
  - **Manage club's People** leads with a waiting banner, "3 reports to review" with Review, above the join requests' banner (`WaitingBanner`).
  - **The Inbox** gets a Club reports section: one decision card per club with open reports, the club's row (`ClubRow`), "3 reports to review" and Review as its one filled action. It's one card per club, not per report, so a busy club adds one card. The reports count toward the Inbox's number (DESIGN.md: send anything someone asks of the athlete to the Inbox).
- **The review** (`ClubReviewScreen`) is a page that steps through the club's open reports, oldest first:
  - **The bar:** back, "Review", and "1 of 3" trailing.
  - **A muted line:** where it was reported and when it was first reported.
  - **The subject in a card,** as it shows in the club: a thread's author line, title and text; a comment with its thread's title; an event's card body; a member's person row.
  - **The reasons:** each reason with its count, then the reporters' notes as a strip opening a sheet.
  - **The subject's history:** a strip ("Earlier: 1 report kept · Nov 30") that opens in place.
  - **The answer bar,** pinned at the bottom: Keep, Hide and Take down, with a ⋯ menu holding Remove member and Ban member, and Skip. Keep is outlined and quiet. Hide is outlined. Take down is outlined in the error colour and asks to confirm, naming the rule broken, chosen from the club's rules. Remove and Ban are in the error colour in the menu and confirm. None is filled: DESIGN.md never fills a destructive action.
  - **Answering** resolves the subject on the host and moves to the next report. After the last, the page says "All reviewed" and returns. Skip moves on without answering. Skipped reports come round again next time.
- **Wide windows.** From 840dp the review sits in Manage club's content pane, with the open reports listed in the side pane (subject title, reason, count), the current one selected.
- **What the member sees.**
  - **Taken down:** the author sees a notice on the thread, "Your thread was taken down", naming the reason and rule, that only they can still see it, and Appeal (outlined). Members see "Taken down by Lone Peak Riders" in the thread's place, as a dashed placeholder.
  - **Hidden:** the thread is collapsed behind "Hidden by the club's moderators · Show".
  - **Appeal** opens a sheet with a note field. The notice then says the appeal is waiting, and later its outcome.
- **Reporting.** The report sheet (`moderation/reports`) gains a "Send to" choice inside a club: Club moderators (default) or Activity Tracker. The club's reasons are read from its labeler declaration, and the app's reasons are used for Activity Tracker.
- **Rules on joining.** Join and Request to join open a sheet of the club's numbered rules (title semibold, explanation muted) with "Agree and join" as its one filled action.
- **Platforms and texts.** Compose builds from `ui/adaptive` and `:app-common-ui`. iOS draws the review as a `List` with the answer bar in a bottom `safeAreaInset`, and the Inbox section with `DecisionAnswers`. Texts with a rule are chosen in Kotlin (`ClubModerationTexts` in `feature/club/api`): the banner and card counts, the reasons, the history line, the confirmations, the author's notice and the appeal states.
- **Accessibility.** The review's subject reads as one element, then "Harassment, 2 reports; off topic, 1". The answer bar reads each action, and the confirm dialogs name the subject and the rule.

## Risks / Trade-offs

- [A rogue club admin takes down everything] → Scope keeps it inside their club. App moderators can still act on the club account itself.
- [The `banned`-role workaround is non-standard for other apps] → Prefer the host's denylist. Raise the gap with the Atmosphere Groups working group.

## Open Questions

- Whether club-defined label values carry blur or warning severity choices, as Bluesky labelers' definitions do (proposed: yes, read from `labelValueDefinitions`).
