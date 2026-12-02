# Spec Delta

## MODIFIED Requirements

### Requirement: Report reasons
The report sheet SHALL ask for a reason as a list of choices, each with a one-line description of what it covers: spam, sexual content, violence or graphic content, harassment or rude behavior, misleading or impersonation, or other. It SHALL offer an optional note of at most 2000 characters, and keep the note on what moderators may see visible. Each reason SHALL map to its `com.atproto.moderation.defs#reasonType`, and "other" SHALL require the note.

#### Scenario: Harassment report
- **WHEN** alice reports bob's comment as harassment with no note
- **THEN** the report is sent with reason type `com.atproto.moderation.defs#reasonRude`

#### Scenario: Other without a note
- **WHEN** alice picks "other" and leaves the note empty
- **THEN** the sheet doesn't let her send the report

#### Scenario: Reasons explained
- **WHEN** alice opens the report sheet
- **THEN** each reason shows its one-line description under its name

### Requirement: Report outcome
After a report is sent, the client SHALL thank the athlete and say what happens next: that the report went to the app's moderators, and, for a subject that isn't public, that moderators open it only while it's under review and each look is recorded. It SHALL say nothing else about what follows. It SHALL offer to block the reported account when the subject has an author other than the viewer and the viewer doesn't already block them, as a card naming them and what blocking does, with Block drawn as a destructive action. Accepting SHALL go through the same confirmation and block as the profile's Block action. On a failure it SHALL keep the reason and note and report the failure so the athlete can retry.

#### Scenario: Report sent
- **WHEN** alice's report of bob's public comment succeeds
- **THEN** the sheet thanks her, says it went to the app's moderators, and offers to block bob

#### Scenario: Non-public subject
- **WHEN** alice's report of bob's Followers activity succeeds
- **THEN** the sheet also says moderators open it only while it's under review and each look is recorded

#### Scenario: Already blocking
- **WHEN** alice reports bob's profile while alice already blocks bob
- **THEN** the sheet thanks her with no offer to block

#### Scenario: Report fails
- **WHEN** sending the report fails
- **THEN** the sheet stays open with alice's reason and note, and says sending failed
