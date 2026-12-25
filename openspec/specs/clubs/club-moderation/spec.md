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
- when its author's appeal reopened it, the appeal and the author's note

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
Take down, Reverse, Remove member and Ban member SHALL ask to confirm, naming the subject. Take down SHALL also ask which of the club's rules was broken, when the club has rules. No answer SHALL be a filled button.

#### Scenario: Removing a member
- **WHEN** ana chooses Remove member for bob
- **THEN** a confirmation names bob and says his membership will be deleted, and only confirming removes him

#### Scenario: Reversing
- **WHEN** ana chooses Reverse on bob's taken-down thread
- **THEN** a confirmation names the thread and says members will see it again, and only confirming reverses it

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
The author of a taken-down or hidden subject SHALL see a notice on it naming the reason and rule, with Appeal. An appeal SHALL be sent as `mod.submitAppeal` with an optional note. The notice SHALL then show that the appeal is waiting, and later its outcome from the author's own history (`mod.querySelfHistory`): reversed when the club's label was deleted after the appeal, and upheld when the subject was resolved after it with the label kept.

#### Scenario: Appealing
- **WHEN** bob opens his taken-down thread and appeals with a note
- **THEN** the club's host records the appeal, and the notice says the appeal is waiting

#### Scenario: Upheld
- **WHEN** ana answers bob's appeal with Keep the takedown
- **THEN** bob's notice says the club kept its decision

#### Scenario: Reversed
- **WHEN** ana reverses the takedown bob appealed
- **THEN** members see bob's thread again, and for a week bob's thread says it's back and that the club took its decision back

### Requirement: Removal and bans
Removing a member SHALL delete their membership. Banning SHALL delete it too, so the club's host lets them read and write nothing in the club, and SHALL then write the club's account label `banned` on their DID in its members space. When the host refuses the removal, as for a moderator putting out an admin, nobody SHALL be labeled and the report SHALL stay open; when only the label fails, answering the report again SHALL finish the ban. The app SHALL offer a banned person neither Join nor Leave.

A ban keeps no membership: a group host refuses one that doesn't hold `member`, and `member` would keep the club open to them.

#### Scenario: A banned member tries again
- **WHEN** bob, banned from Lone Peak Riders, opens the club
- **THEN** he's offered neither Join nor Leave, and the club's discussions and events aren't served to him

#### Scenario: Someone the moderator may not put out
- **WHEN** a moderator answers a report on an admin with Ban member
- **THEN** the admin stays in the club, no `banned` label is written, and the review says the answer failed

### Requirement: A ban outlasts the membership
The AppView SHALL treat a DID the club has labeled `banned`, or whose membership holds `banned`, as a non-member everywhere, with or without a membership, and Manage club SHALL mark their join requests as banned. A group host keeps no list of banned accounts, so someone banned from a club anyone may join can join again from another client: the host then admits them and lets that client read the club's spaces, while the AppView, and so this app, still treats them as a non-member. That gap is accepted; a club that approves or invites its members doesn't have it.

#### Scenario: A banned member rejoins from elsewhere
- **WHEN** bob, banned, asks to join from another client and the open club admits him again
- **THEN** the AppView still treats him as a non-member of Lone Peak Riders

#### Scenario: A banned member's request
- **WHEN** bob asks from another client to join an approval club that banned him
- **THEN** Manage club shows his request marked as banned

### Requirement: The review is native on iOS
On iOS the review, the Inbox's club reports and the author's notice and appeal SHALL be native views over the same state.

#### Scenario: Reviewing on iOS
- **WHEN** ana taps Review in her Inbox on iOS
- **THEN** the native review opens on the club's oldest open report

### Requirement: An appeal can be reversed
On a subject its author's appeal reopened, the review SHALL also offer Reverse, and Keep SHALL say that it keeps the club's action. Reverse SHALL delete, as the club, every live `!takedown` and `!hide` label the club wrote on the subject, then resolve it like any answer.

#### Scenario: An appealed subject
- **WHEN** ana opens bob's taken-down thread, reopened by his appeal
- **THEN** the review shows his appeal and note, and offers Reverse and "Keep the takedown" with the other answers

#### Scenario: A report without an appeal
- **WHEN** ana opens a report nobody appealed
- **THEN** the review doesn't offer Reverse

#### Scenario: Reversing a takedown
- **WHEN** ana taps Reverse on bob's appealed thread and confirms
- **THEN** the club's `!takedown` label record on it is deleted, the subject is resolved, members see the thread again, and the next report opens
