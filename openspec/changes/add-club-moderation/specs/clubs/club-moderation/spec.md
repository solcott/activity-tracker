## ADDED Requirements

### Requirement: Rules on joining
When a club has rules, Join and Request to join SHALL first show the club's numbered rules with "Agree and join" (or "Agree and request"). The athlete SHALL join or request only after agreeing.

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
Removing a member SHALL delete their membership. Banning SHALL also keep them out: they SHALL NOT be able to request to join, and an invite to them SHALL be refused. The AppView SHALL treat a banned member as a non-member everywhere.

#### Scenario: A banned member tries again
- **WHEN** bob, banned from Lone Peak Riders, opens the club
- **THEN** he can't request to join

### Requirement: The review is native on iOS
On iOS the review, the Inbox's club reports and the author's notice and appeal SHALL be native views over the same state.

#### Scenario: Reviewing on iOS
- **WHEN** ana taps Review in her Inbox on iOS
- **THEN** the native review opens on the club's oldest open report
