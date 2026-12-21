# Design

## Context

The way athletes send reports, the labels and what they do, account status, and the gated view of non-public subjects are all built and specified (`moderation/reports`, `moderation/labels`, `moderation/account-status`, `moderation/private-subjects`, `clubs/club-moderation`). What's missing is written down nowhere: a person and a time to answer reports, and how a moderator's action in Ozone maps to what the app does. The facts the runbook rests on:

- **What the AppView honours.** The app's Ozone labeler, on any subject, and Bluesky's moderation labeler, on account DIDs only (`moderation/labels`). In production, `BSKY_LABELER_DID` turns Bluesky's on, and the checklist still lists that as undecided.
- **How labels arrive.** The AppView acts only on labels it takes from the labeler's `subscribeLabels` stream. `docker/scripts/moderation-smoke.sh` applies `!hide` and `!takedown` as `modEventLabel` events and checks their effect.
- **Our Ozone has no admin access to athletes' PDSes.** A takedown hides content in this app only (content-moderation design, Non-goals).
- **Club reports go to the club's host.** They go there as `org.atgrp.mod.submitReport`, never to our labeler, and the AppView stores no reports.
- **The triage account.** It is an ordinary account with Ozone's `roleTriage`, which the AppView uses to check for open reports (`APPVIEW_TRIAGE_DID`, `APPVIEW_TRIAGE_PASSWORD`).

## Goals / Non-Goals

**Goals:**
- A runbook a new moderator can follow without asking anyone, with each action in it checked against the local stack.
- A launch item that can't be ticked without a named owner and an end-to-end test report on production.

**Non-Goals:**
- Any code change. If checking an action finds one with no effect in the app, that becomes its own change.
- On-call paging or alerting on new reports. Ozone's own queue is the inbox for now.

## Decisions

- **The owner's and backup's names go in the runbook, not in the specs.** The specs require that both exist and hold the moderator role. Who they are can change without a spec change. This answers the proposal's open question about who handles reports: the operator fills in both names before launch, and the launch check enforces it.
- **A first look within 24 hours, with urgent reasons first.** This is the response time we commit to. A day is what a project with one owner and a backup can keep, and app store reviewers accept it. Faster targets for urgent reasons would need paging, which is out of scope. Instead, urgent reports jump the queue, and the runbook says how to escalate to law enforcement or a crisis line for threats and self-harm.
- **Takedowns use Ozone's Takedown action, checked against the stack.** The runbook names the Ozone action a moderator clicks, not the raw label. One task applies Takedown, Hide and the media labels in the local Ozone and checks that each reaches the AppView as the label `moderation/labels` expects. If Ozone's Takedown on our labeler doesn't emit `!takedown`, the runbook says to apply the `!takedown` label with it. Rejected: telling moderators to always apply labels by hand. That skips Ozone's own record of the takedown, which reversing a takedown and appeals read.
- **Honour Bluesky's account labels in production.** The spec already trusts Bluesky's labeler for accounts. Setting `BSKY_LABELER_DID` makes production match the spec and catches spam and impersonation accounts we would otherwise meet one report at a time. Its labels can't reach records, so it can't take down an activity. Rejected: leaving it off until it's needed. That would leave production and the spec out of step, and the label sweep already handles both labelers.
- **Club content: the app's moderators act only on what is reported to them.** The app's moderators can't read club hosts' report queues, and giving them access would bypass the club's own moderators. The report sheet already lets a member choose the app's moderators instead, so the runbook says that is the way to escalate.
- **The runbook keeps its own roster.** It lists the team's members and roles. Its quarterly review compares the list with `tools.ozone.team.listMembers` and removes anyone who has stopped.

## Risks / Trade-offs

- **The one owner is away and the backup misses it, so reports go unanswered.** → The backup is named, and the runbook's handover says to switch Ozone's notification email to the backup during an absence.
- **Ozone's Takedown doesn't emit `!takedown` on a labeler-only instance, so takedowns quietly do nothing in the app.** → Task 1 checks this on the local stack before the runbook is written, and the launch test report checks it on production.
- **A moderator copies private content into a ticket.** → The runbook forbids it, and every look is already audit-logged with the moderator's DID.
- **Bluesky labels an athlete wrongly.** → Their labels apply to accounts only, and the athlete appeals to Bluesky. The runbook says our moderators can't negate another labeler's label.
