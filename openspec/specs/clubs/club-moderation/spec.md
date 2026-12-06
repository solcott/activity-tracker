# clubs/club-moderation Specification

## Purpose

How a club keeps its own space in order: its rules shown before joining, members' reports reaching the club's moderators, a one-at-a-time review that keeps, hides or takes down what was reported, labels that apply only inside the club, the author's view and appeal, and removing or banning someone.

## Requirements

### Requirement: Rules on joining
When a club has rules, Join and Request to join SHALL first show the club's numbered rules with "Agree and join" (or "Agree and request"). The athlete SHALL join or request only after agreeing. A non-member reads the rules from `getClub`, which serves each rule's title and text to any signed-in viewer who may see the club (clubs/club-records).

#### Scenario: A club with rules
- **WHEN** alice taps Join on a club with two rules
- **THEN** a sheet shows both rules, and she joins only after tapping Agree and join

#### Scenario: A club without rules
- **WHEN** alice taps Join on a club with no rules
- **THEN** she joins at once

### Requirement: Reports reach a club's moderators
A member SHALL be able to report a thread, a comment, an event or a member of a club to the club's moderators, with a reason from the club's labeler declaration and an optional note. The report SHALL be sent with the reporter's service auth to the club's host as `org.atgrp.mod.submitReport`.

#### Scenario: Reporting a thread
- **WHEN** alice reports bob's thread in Lone Peak Riders for harassment
- **THEN** the club's host records a report from alice on that thread

### Requirement: Open reports wait for the club's moderators
An owner, admin or moderator SHALL see the club's open reports counted in a waiting banner at the top of Manage club's People, above join requests, and in their Inbox (`graph/people-inbox`). Both SHALL open the review. Report state SHALL be read from the club's host (`mod.querySubjects`). The AppView SHALL store no reports.

#### Scenario: Three open reports
- **WHEN** ana, a moderator of Lone Peak Riders, opens Manage club while three subjects have open reports
- **THEN** People leads with "3 reports to review" and Review

#### Scenario: Not a moderator
- **WHEN** a member who isn't a moderator opens the club
- **THEN** they see no reports anywhere

### Requirement: The review takes one report at a time
The review SHALL step through the club's open reports, oldest first. Each report SHALL show:
- its position ("1 of 3")
- the subject as the club shows it
- each reason with its count, and the reporters' notes
- the subject's earlier reports and their outcomes

It SHALL offer Keep, Hide and Take down, Remove member and Ban member for the subject's author, and Skip.

#### Scenario: A report with history
- **WHEN** ana opens a report on a thread that had a report kept on Nov 30
- **THEN** the review shows "1 of 3", the thread, Harassment with 2 reports, and that an earlier report was kept on Nov 30

### Requirement: Answering moves to the next report
Answering SHALL resolve the subject on the host (`mod.updateSubject`) and open the next report. After the last, the review SHALL say all are reviewed. Skip SHALL move on and leave the report open.

#### Scenario: Taking down a thread
- **WHEN** ana reviews bob's thread, taps Take down, picks rule 2 and confirms
- **THEN** the thread is labeled `!takedown` by the club, the report is resolved, and the next report opens

#### Scenario: Keeping
- **WHEN** ana taps Keep on a report
- **THEN** the report is resolved with no label, and the next report opens

#### Scenario: Last report
- **WHEN** ana answers the last open report
- **THEN** the review says all are reviewed and returns to where she opened it

### Requirement: Destructive answers confirm
Take down, Remove member and Ban member SHALL ask to confirm, naming the subject. Take down SHALL also ask which of the club's rules was broken, when the club has rules. No answer SHALL be a filled button.

#### Scenario: Removing a member
- **WHEN** ana chooses Remove member for bob
- **THEN** a confirmation names bob and says his membership will be deleted, and only confirming removes him

### Requirement: Club labels apply only inside the club
The AppView SHALL honour a label record only when the club's account wrote it in one of that club's spaces, about a subject in that club's spaces. In that scope:
- **`!takedown`:** the subject SHALL be served to no one but its author.
- **`!hide`:** the subject SHALL be collapsed behind a warning that can be opened.
- **The club's own values:** shown as warnings, with the severity its labeler declaration gives.

A club label on anything outside its spaces SHALL be ignored.

#### Scenario: Takedown in the club
- **WHEN** the club takes down bob's thread
- **THEN** members see "Taken down by Lone Peak Riders" in its place, and bob still sees it

#### Scenario: Outside the club
- **WHEN** a club writes a label about bob's activity in his own repo
- **THEN** the AppView ignores it

### Requirement: The author sees what happened and can appeal
The author of a taken-down or hidden subject SHALL see a notice on it naming the reason and rule, with Appeal. An appeal SHALL be sent as `mod.submitAppeal` with an optional note. The notice SHALL then show that the appeal is waiting, and later its outcome (`mod.querySelfHistory`).

#### Scenario: Appealing
- **WHEN** bob opens his taken-down thread and appeals with a note
- **THEN** the club's host records the appeal, and the notice says the appeal is waiting

### Requirement: Removal and bans
Removing a member SHALL delete their membership. Banning SHALL keep their membership with the `banned` role alone, which grants nothing, and SHALL write the club's account label `banned` on their DID in its members space. While the membership is kept, the club's host returns it to their requests to join and to invites, so they can't rejoin. The app SHALL NOT offer Leave to a banned member.

#### Scenario: A banned member tries again
- **WHEN** bob, banned from Lone Peak Riders, opens the club
- **THEN** he's offered neither Join nor Leave, and the club's discussions and events aren't served to him

### Requirement: A ban outlasts the membership
The AppView SHALL treat a DID the club has labeled `banned`, or whose membership holds `banned`, as a non-member everywhere, even after their membership is gone, and Manage club SHALL mark their join requests as banned. A banned member who leaves from another client and rejoins under an open policy is admitted by the host. That gap is accepted: the AppView still treats them as a non-member.

#### Scenario: A banned member rejoins from elsewhere
- **WHEN** bob leaves Lone Peak Riders from another client and the open club admits him again
- **THEN** the AppView still treats him as a non-member of Lone Peak Riders

#### Scenario: A banned member's request
- **WHEN** bob leaves from another client and requests to join an approval club that banned him
- **THEN** Manage club shows his request marked as banned

### Requirement: The review is native on iOS
On iOS the review, the Inbox's club reports and the author's notice and appeal SHALL be native views over the same state.

#### Scenario: Reviewing on iOS
- **WHEN** ana taps Review in her Inbox on iOS
- **THEN** the native review opens on the club's oldest open report
