## ADDED Requirements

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

## MODIFIED Requirements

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

### Requirement: Destructive answers confirm
Take down, Reverse, Remove member and Ban member SHALL ask to confirm, naming the subject. Take down SHALL also ask which of the club's rules was broken, when the club has rules. No answer SHALL be a filled button.

#### Scenario: Removing a member
- **WHEN** ana chooses Remove member for bob
- **THEN** a confirmation names bob and says his membership will be deleted, and only confirming removes him

#### Scenario: Reversing
- **WHEN** ana chooses Reverse on bob's taken-down thread
- **THEN** a confirmation names the thread and says members will see it again, and only confirming reverses it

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
