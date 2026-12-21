# Proposal

## Why

The atproto product guidelines ask apps to plan for moderation reports before launch (atproto.com/guides/moderation). The sending side is built: athletes report activities, photos, comments, posts, trail reports, profiles and club content, on every client, through `com.atproto.moderation.createReport` proxied to the app's Ozone labeler (`moderation/reports`); club moderators get reports made inside their club (`clubs/club-moderation`); the AppView lets the labeler team open a non-public subject only while a report on it is open (`moderation/private-subjects`). The handling side isn't planned. The production runbook has one checklist line (`docs/runbooks/appview-production.md:77-78`: a labeler is trusted, and triage credentials are set) and nothing says who reads the reports, how fast, what they can do, or what an athlete is told. App stores require a working way to report and remove abusive content, and the report sheet already tells athletes their report went to the app's moderators.

## What Changes

- **A moderation runbook.** `docs/runbooks/moderation.md` says who handles reports (the owner and a backup), the target time to first look, and how to triage in Ozone: which queues, which reasons come first (illegal content, threats, self-harm, then spam and the rest), and when to escalate.
- **What a moderator can do, mapped to the app.** Each action in Ozone and what it does here: a label and how the clients show it (`moderation/labels`), a takedown of a record or an account and how the AppView stops serving it (`moderation/account-status`), and acknowledging or closing a report. Opening a non-public subject follows `moderation/private-subjects`, and the runbook says each look is recorded.
- **Club reports.** What the app's moderators do when a club's own moderators don't act, and how a report reaches them.
- **Accounts and access.** How moderators get Ozone access, how the triage account (`APPVIEW_TRIAGE_DID`) is kept, and that it is read-only.
- **A launch check.** The production checklist's moderation item points to the runbook and requires a named owner before launch.
- **Bluesky labels.** Records the decision the checklist leaves open: whether to also honour Bluesky's moderation labeler (`BSKY_LABELER_DID`).

Decided in the design: the runbook names the owner and a backup (the launch check requires both), every report gets a first look within 24 hours with urgent reasons first, and production honours Bluesky's account labels as `moderation/labels` already specifies.

Out of scope: automated detection, appeals tooling beyond what Ozone offers, a transparency report.

## Design round

None. No screen changes.

## Capabilities

### New Capabilities
- `moderation/report-handling`: who handles reports, the response target, the actions moderators take and their effect in the app, and the launch check.

### Modified Capabilities
- `dev/production-deploy`: the moderation launch check names the runbook and an owner.

## Impact

- **Docs:** new `docs/runbooks/moderation.md`; `appview-production.md`'s moderation items updated.
- **Code:** none expected; if the runbook finds an action with no effect in the app, that becomes its own change.
- **App behaviour:** none.
