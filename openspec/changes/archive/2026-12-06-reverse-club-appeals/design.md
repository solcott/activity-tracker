## Context

`ClubModerationRepository.answer` resolves a subject with `KEEP`, `HIDE`, `TAKE_DOWN`, `REMOVE` or `BAN`. Labels are records the club writes in the subject's space (`com.atproto.label.record`, a TID rkey). The host logs each one in the subject's history as a `labelEvent` with the record's `uri` and `deleted` when it goes. An appeal is an `appealEvent`; the review already shows it (`ReviewAppeal`, "Appealed by its author …"). `statusEvent.note` is visible only to moderators, so the author's self history can't read the answer from a note.

## Goals / Non-Goals

**Goals:**
- A moderator can grant an appeal, and the author sees it granted.

**Non-Goals:**
- Appealing or reversing Remove and Ban (an `ejectEvent` is appealable on the host, but the app doesn't offer it; spec scope is taken-down and hidden subjects).
- Reversing outside an appeal: a moderator who changes their mind can still only add labels. Can follow later.

## Decisions

- **Which label to delete.** The newest `labelEvent` in `querySubjectHistory` whose `val` is `!takedown` or `!hide` and that no later event marks `deleted`, from the club. Its `uri` names the space and rkey; the repository deletes it with `deleteRecord` as the club (`sessions.asClub`), after the same `SpaceScopes.canWrite` check `label` makes. If none is live (deleted elsewhere already), Reverse just resolves. Alternative, listing label records in the space: more calls and no gain, since the history already names the record.
- **Both labels.** If a subject carries both a live `!hide` and `!takedown` (Hide after Take down today writes a second label), Reverse deletes every live club `!takedown`/`!hide` label on it, so nothing of the action remains.
- **Note.** The resolve note is `reverse` (matching `answer.name.lowercase()`), for the moderators' history line, which gains "reversed on Dec 5".
- **Author's outcome.** `appealState`: after the latest appeal, a `labelEvent` with `deleted = true` and no live label left → `Reversed`; else a `resolved` status → `Upheld`; else `Waiting`. A label deleted later, without an appeal, leaves the notice gone anyway (no live label, no notice).
- **The author's notice once the label is gone.** The AppView drops the label, so the thread no longer carries one to hang the notice on. The author's own thread therefore reads their self history even with no label, and shows "Your thread is back · Members see it again · The club took its decision back" for 7 days after the reversal (`ClubModerationNotices.reversal`), then nothing.
- **Answer bar.** On an appealed subject the bar holds Reverse and "Keep the takedown"/"Keep it hidden" (1 : 1.4); the other label (Hide for a takedown, Take down for a hide) moves to the ⋯ menu with Remove member and Ban member (`ClubReviewState.menuAnswers`).
- **Confirmation.** Reverse is outlined like the others (no answer is filled, per "Destructive answers confirm"), and its confirm button isn't red; it confirms with "Reverse the decision on this thread? The club's label comes off, members see it as before, and its author is told."

## Risks / Trade-offs

- [The host may not log a `labelEvent` with `deleted` for a record deleted by the club] → Check against group-host 0.10.0 first (task 1.1). Fallback: the author's notice disappears when the label is gone (the AppView drops it), and the self history reads `Reversed` from a resolve after the appeal with no live label.

## Live check

Exercised on the local stack (group host 0.10.0, the shared AppView on :8081, unchanged by this change). The steps are in `ClubModerationLiveTest` (`core/data` jvmTest), which runs only when `CLUB_MODERATION_LIVE` names two fresh test accounts (founder, member), with `CLUB_MODERATION_APPVIEW` naming the AppView. The founder makes a club, the member posts a thread, the founder reports it and answers Take down: members still see the thread listed, with the club's `!takedown` and no title, and its author sees it as written. The member appeals, which reopens the report. The founder answers Reverse: the label record is deleted as the club, the subject is resolved (the club's history notes `take_down, reverse`), and the founder sees the thread with no label and its title. The author's own history reads label `!takedown`, status, appeal, label `!takedown` deleted, status: the deletion after the appeal with no label live, which the thread's notice reads as reversed. One run passed in 20 s.
