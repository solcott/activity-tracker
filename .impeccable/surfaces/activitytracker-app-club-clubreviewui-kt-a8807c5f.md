---
version: 1
slug: "activitytracker-app-club-clubreviewui-kt-a8807c5f"
primary_target: "feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/ClubReviewUi.kt"
related_targets: ["iosApp/iosApp/Screens/ClubReviewView.swift"]
---

# Club moderation

Mode: Operate. Audience: a club's owners, admins and moderators clearing what members reported, usually on a phone between rides; and the member whose post was acted on. Job: see what was reported and why, decide Keep, Hide or Take down (or remove or ban the member), and move on; the member sees what happened and can appeal. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; reports and their state live on the club's host (`org.atgrp.mod.*`), labels are records in the club's spaces; OpenSpec change `add-club-moderation`.

## Direction contract

THESIS: Moderating is a pass through the queue, one report at a time: the reported thing as it shows in the club, its reasons and counts, its history, and an answer bar where Keep is the quiet answer; open reports wait both on Manage club's People and in the Inbox as one card per club; it refuses a moderation dashboard of tables and filters.

OWN-WORLD: The Trailhead Board: paper-grey ground, white hairline cards at 16px; the waiting banner in the lilac container with the count leading; the subject drawn as the club draws it; reasons as label-and-count rows; the answer bar on Surface Variant with outlined pills, Take down outlined in the error colour, nothing filled; the member's notice in ink with one outlined Appeal; a taken-down post as a dashed placeholder.

STORY: A moderator sees Inbox (1) on their profile, or "3 reports to review" on Manage club; taps Review; reads the thread, sees Harassment · 2 reports and that an earlier report was kept; taps Take down, picks rule 2 and confirms; the next report opens; after the last, "All reviewed". The member opens the thread, reads that it was taken down under rule 2, and appeals.

FIRST VIEWPORT: Phone, Manage club, People: the People / Club control, "3 reports to review" banner with Review over "2 waiting to join", Members (37). Review: back, Review, "1 of 3"; "Reported in Lone Peak Riders · first 40 min ago"; the thread card; Harassment 2 reports, Off topic 1; "Earlier: 1 report kept · Nov 30"; Notes from reporters; the answer bar Keep, Hide, Take down, ⋯. Inbox: a Club reports section with Lone Peak Riders' row, "3 reports to review", Review. Wide: the open reports in the side pane, the review beside it.

FORM: One report at a time, the roll's lead (card 1 of 3; A Reports page in Manage club and Reports in the Inbox were the others), steered 2026-12-05: the reports also show in the Inbox, one card per club. seed:c76deaf8281747c66e0d9ba0df13b075

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: answering moves straight to the next report, so a queue clears in one pass. Motion grammar: the platform's own push and list changes; nothing decorative.

Mockups (working material, not committed): `.impeccable/mocks/decision/mod-triage.html` (chosen), `mod-queue.html`, `mod-inbox.html`.

## Finish review

2026-12-05, Android captures (iOS snapshots reviewed separately): fix, then fixed. The structure and the quiet answer bar held. Fixed after the review: the subject, reasons with the cited rule and earlier answers are one card; Take down's confirmation is the destructive outline, not filled; a post's author is the club's small avatar and name; Keep and Hide share the bar beside Take down, and the bar stays under the review's column when wide; the notes row quotes the first note; All reviewed offers Done; the taken-down sample's comment count matches its comments. Skip sits in the top bar, since a phone's answer bar has no room for it. Left open, with why: the author's notice can't name the rule (the host's self history carries no notes and a label has no reason); the wide queue's rows name the kind and count only (an open report carries no title until its detail loads); the Inbox keeps Club reports after Club invites, as the people-inbox spec orders; the FORM seed is kept as the concept roll recorded it.
