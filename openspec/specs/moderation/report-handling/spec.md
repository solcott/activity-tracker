# moderation/report-handling Specification

## Purpose

Says how reports sent to the app's moderators are handled once they arrive: who reads them and how soon, in what order, what each moderator action does in the app, how moderators get and lose access, and what must be in place before launch.

## Requirements

### Requirement: Reports have a named owner and a backup
The moderation runbook SHALL name the person who handles reports sent to the app's labeler and a backup who covers when the owner is away. Each name SHALL be a member of the labeler's team with the moderator role. When either changes, the runbook SHALL be updated in the same week.

#### Scenario: The owner is away
- **WHEN** the owner is away for a week
- **THEN** the runbook names the backup, who has the moderator role and reads the queue in their place

### Requirement: Every report gets a first look within a day
A moderator SHALL first look at every report sent to the app's labeler within 24 hours of its arrival. A report giving a reason the runbook lists as urgent (content that may be illegal, a threat of violence, self-harm) SHALL be looked at before any other open report.

#### Scenario: A quiet queue
- **WHEN** a spam report arrives on a Saturday morning
- **THEN** a moderator looks at it by Sunday morning

#### Scenario: Urgent first
- **WHEN** the queue holds ten spam reports and one reporting a threat
- **THEN** the moderator handles the threat first

### Requirement: Each moderator action has a stated effect in the app
The runbook SHALL list each action a moderator takes in the labeler and what the athlete and other viewers then see, as `moderation/labels` defines it. Acknowledging or closing a report SHALL change nothing anyone sees. An action the labeler offers that has no effect in the app SHALL be listed as having none.

#### Scenario: Taking down a comment
- **WHEN** a moderator takes down a reported comment
- **THEN** the comment disappears for everyone but its author, as the runbook says

#### Scenario: Hiding, blurring and warning
- **WHEN** a moderator hides an activity, labels a photo `graphic-media` or labels an account `spam`
- **THEN** the runbook says the activity stays reachable behind a warning, the photo is blurred, and the account's content shows a warning

#### Scenario: Undoing an action
- **WHEN** a moderator negates a label they applied
- **THEN** the runbook says the subject is served as before

#### Scenario: Escalating to the PDS
- **WHEN** a moderator reads the runbook to remove an account from the network itself
- **THEN** it says the app's moderators can't do that, and to report the account to its PDS's operator

### Requirement: Non-public subjects are opened only to review them
A moderator SHALL open a non-public subject only to review a report on it, through the app's Moderation page (`moderation/private-subjects`). The runbook SHALL say that each look is recorded with the moderator and the report it relied on, and that content SHALL NOT be copied out of the app into notes or tickets.

#### Scenario: Reviewing a Followers activity
- **WHEN** a report names a Followers activity
- **THEN** the moderator opens it in the Moderation page, and the note on the report describes what they found without copying its content

### Requirement: Club content reaches the app's moderators only when reported to them
Reports sent to a club's moderators SHALL stay with the club (`clubs/club-moderation`), and the app's moderators SHALL NOT read them. A report about club content sent to the app's moderators SHALL be handled like any other. The runbook SHALL say so, and that an athlete whose club doesn't act can report the same content to the app's moderators by choosing them in the report sheet.

#### Scenario: A club that doesn't act
- **WHEN** alice's report to her club's moderators goes unanswered and she reports the same comment to the app's moderators
- **THEN** an app moderator reviews it within a day, and a takedown applies everywhere the comment shows

### Requirement: Moderator access is granted and removed on record
A moderator SHALL be added to the labeler's team only by its admin, with the moderator role, and removed the same day they stop moderating. The AppView's triage account SHALL keep the read-only triage role and no other, and its app password SHALL be held only as the AppView's secret. The runbook SHALL list who is on the team and why.

#### Scenario: A moderator steps down
- **WHEN** a moderator stops moderating
- **THEN** the admin removes them from the team that day and the runbook's list no longer names them

#### Scenario: The triage account
- **WHEN** someone checks the team's members
- **THEN** the triage account has the triage role and can't take any moderation action

### Requirement: Bluesky's account labels are honoured in production
Production SHALL trust Bluesky's moderation labeler for labels on accounts, as `moderation/labels` defines, so an account Bluesky takes down or marks is treated the same way here.

#### Scenario: An account Bluesky marks as spam
- **WHEN** Bluesky's labeler labels an athlete's account `spam`
- **THEN** the app shows its warning on that athlete's content
