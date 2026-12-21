## 1. Check what each Ozone action does here

- [x] 1.1 With the local stack and `docker/scripts/setup-labeler.sh`, apply Ozone's Takedown action (not a raw label) to a Public activity, a comment and an account, and check that each reaches the AppView as `!takedown` with the effect `moderation/labels` defines. Then reverse each and check it comes back
- [x] 1.2 Do the same for Hide (`!hide`), a media label (`graphic-media`), a warning (`spam`), Acknowledge and Close, and note anything with no effect in the app
- [x] 1.3 If Takedown on our labeler doesn't emit `!takedown`, or another action has no effect, record it in the runbook's actions table and propose its own change for any gap that needs code. Done: Takedown emits `!takedown` (on a Public activity the AppView then answered NotFound signed out, and 200 again after Reverse takedown) and reversing it negates the label, Acknowledge, Escalate, Comment and Resolve appeal emit nothing, and no action lacked the effect the table states, so no change is needed
- [x] 1.4 Extend `docker/scripts/moderation-smoke.sh` to apply Takedown as a moderation action as well as a label, if 1.1 shows the two differ. Not needed: the action emits the same label the script applies

## 2. Write the runbook

- [x] 2.1 Create `docs/runbooks/moderation.md`, starting with an Owner and backup section that has placeholders for the two names and their handles, and the handover steps for an absence
- [x] 2.2 Response targets: a first look within 24 hours, the urgent reasons (possibly illegal content, threats, self-harm) handled first, and where to escalate them (law enforcement, a crisis line)
- [x] 2.3 Triage in Ozone: which queue to open, how to sort it, and what to write on a report without copying content
- [x] 2.4 The actions table from section 1: each Ozone action, its label, and what the athlete and other viewers see. Include that a takedown is in this app only, and how to report an account to its PDS's operator
- [x] 2.5 Non-public subjects: open them only through the Moderation page while the report is open, note that each look is recorded, and never copy content out
- [x] 2.6 Club reports: they stay with the club, members escalate by choosing the app's moderators, and such reports are handled like any other
- [x] 2.7 Access: adding and removing a moderator, the triage account's role and where its app password lives, the team roster, and the quarterly review against `tools.ozone.team.listMembers`
- [x] 2.8 Bluesky's labels: honoured for accounts only, our moderators can't negate them, and athletes appeal to Bluesky

## 3. Production checklist

- [x] 3.1 In `docs/runbooks/appview-production.md`, replace the "A labeler is trusted" item with the launch check: `LABELER_DID`, `LABELER_URL` and `BSKY_LABELER_DID` set, the triage account set, the runbook naming an owner and a backup with the moderator role, and a test report taken down and reversed on production by each
- [x] 3.2 Link the runbook from the checklist and from the README's runbooks list, if it has one

## 4. Check

- [x] 4.1 Run `scripts/check-public-safety.sh` and make sure the runbook names no private people or hosts beyond its placeholders
- [x] 4.2 Validate the change with `openspec validate moderation-report-handling`
