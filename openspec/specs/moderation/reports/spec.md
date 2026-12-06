# moderation/reports Specification

## Purpose

Lets athletes report activities, photos, comments and accounts to the app's moderators, through the standard atproto reporting call sent to the app's own labeler.

## Requirements

### Requirement: Report entry points
Clients SHALL offer Report on any activity, on each photo in the media gallery, on any comment, on any post, on any trail report and each of its photos, on any athlete's profile, and on a club's threads, comments, events and members, when someone other than the viewer wrote it. They SHALL NOT offer Report on the viewer's own content or profile, or to a signed-out viewer.

#### Scenario: Report a comment
- **WHEN** alice opens the menu on bob's comment
- **THEN** Report is offered

#### Scenario: Report a post
- **WHEN** alice opens the menu on bob's post in her timeline
- **THEN** Report is offered

#### Scenario: Report a trail report
- **WHEN** alice opens the menu on bob's trail report in the reports list
- **THEN** Report is offered

#### Scenario: Own activity
- **WHEN** alice opens the menu on her own activity
- **THEN** Report is not offered

#### Scenario: Account the viewer blocks
- **WHEN** alice opens the profile of bob, whom alice blocks
- **THEN** Report is offered next to Unblock

#### Scenario: Report a club thread
- **WHEN** alice opens the menu on bob's thread in a club
- **THEN** Report is offered

### Requirement: iOS offers Report natively
The native profile on iOS SHALL offer Report in its menu beside Mute and Block, and show the report sheet natively. The native post card (on the post page, in the quotes list and on the profile's Posts tab), the native post page's comments and the native quotes list on iOS SHALL offer Report where the shared UI does, and show the report sheet natively.

#### Scenario: A profile on iOS
- **WHEN** alice opens the menu on bob's profile on iOS
- **THEN** it offers Mute, Block and Report, and Report opens the native report sheet for bob's account

#### Scenario: Own profile on iOS
- **WHEN** alice opens her own profile on iOS
- **THEN** Report is not offered

#### Scenario: Someone else's post on iOS
- **WHEN** alice opens the menu on bob's post as a native card on iOS, with a labeler configured
- **THEN** it offers Report, which opens the native report sheet for bob's post

#### Scenario: Someone else's comment on iOS
- **WHEN** alice opens the menu on carol's comment on a native post page, with a labeler configured
- **THEN** it offers Mute author, Block author and Report, and Report opens the native report sheet for carol's comment

#### Scenario: Own quote on iOS
- **WHEN** alice opens the menu on her own quote in the native quotes list
- **THEN** it offers Delete quote, and not Report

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

### Requirement: Report subject
A report on an activity, comment, post or trail report SHALL name it by `com.atproto.repo.strongRef`, using the URI and CID its view carries. A report on a photo SHALL name the activity or trail report holding it, and the note SHALL say which photo by its position. A report on an account SHALL name its DID by `com.atproto.admin.defs#repoRef`.

#### Scenario: Photo report
- **WHEN** alice reports the third photo of bob's activity
- **THEN** the report's subject is the activity's URI and CID, and the note names photo 3

#### Scenario: Trail photo report
- **WHEN** alice reports the second photo of bob's trail report from the photo viewer
- **THEN** the report's subject is the trail report's URI and CID, and the note names photo 2

#### Scenario: Post report
- **WHEN** alice reports bob's post
- **THEN** the report's subject is the post's URI and CID, not the proposal it shares

#### Scenario: Account report
- **WHEN** alice reports bob's profile
- **THEN** the report's subject is bob's DID

### Requirement: Reports go to the app's labeler through the PDS
A client SHALL send a report as `com.atproto.moderation.createReport` to the athlete's own PDS with the header `atproto-proxy: <labelerDid>#atproto_labeler`, where `labelerDid` is the app's configured labeler. It SHALL NOT send reports to any other labeler. Inside a club, the report sheet SHALL also offer the club's moderators, chosen by default, and a report sent to them SHALL go to the club's host instead (`clubs/club-moderation`).

#### Scenario: Proxied report
- **WHEN** alice sends a report
- **THEN** her PDS receives `createReport` with the proxy header naming the app's labeler, and the labeler records a report from alice's DID

#### Scenario: Report to a club
- **WHEN** alice reports bob's comment in a club and keeps Club moderators chosen
- **THEN** the report goes to the club's host, and not to the app's labeler

### Requirement: Report outcome
After a report is sent, the client SHALL thank the athlete and say what happens next: that the report went to the app's moderators, and, for a subject that isn't public, that moderators open it only while it's under review and each look is recorded. It SHALL say nothing else about what follows. On a failure it SHALL keep the reason and note and report the failure so the athlete can retry.

#### Scenario: Report sent
- **WHEN** alice's report of bob's public comment succeeds
- **THEN** the sheet thanks her, says it went to the app's moderators, and offers to block bob

#### Scenario: Non-public subject
- **WHEN** alice's report of bob's Followers activity succeeds
- **THEN** the sheet also says moderators open it only while it's under review and each look is recorded

#### Scenario: Report fails
- **WHEN** sending the report fails
- **THEN** the sheet stays open with alice's reason and note, and says sending failed

### Requirement: Report outcome offers a block
After a report is sent, the client SHALL offer to block the reported account when the subject has an author other than the viewer and the viewer doesn't already block them, as a card naming them and what blocking does, with Block drawn as a destructive action. Accepting SHALL go through the same confirmation and block as the profile's Block action.

#### Scenario: Already blocking
- **WHEN** alice reports bob's profile while alice already blocks bob
- **THEN** the sheet thanks her with no offer to block

### Requirement: Reporting non-public content
A report on a non-public activity or comment SHALL be sent in the same way as any other. Its subject URI and CID SHALL be the ones the AppView served the reporter, so moderators can look the subject up as `moderation/private-subjects` defines.

#### Scenario: Followers-only activity
- **WHEN** alice, an effective follower of bob, reports bob's Followers activity
- **THEN** the report reaches the labeler with the activity's URI and CID as the AppView served them to alice
