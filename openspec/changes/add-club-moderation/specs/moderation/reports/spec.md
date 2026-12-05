## MODIFIED Requirements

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

### Requirement: Reports go to the app's labeler through the PDS
A client SHALL send a report as `com.atproto.moderation.createReport` to the athlete's own PDS with the header `atproto-proxy: <labelerDid>#atproto_labeler`, where `labelerDid` is the app's configured labeler. It SHALL NOT send reports to any other labeler. Inside a club, the report sheet SHALL also offer the club's moderators, chosen by default, and a report sent to them SHALL go to the club's host instead (`clubs/club-moderation`).

#### Scenario: Proxied report
- **WHEN** alice sends a report
- **THEN** her PDS receives `createReport` with the proxy header naming the app's labeler, and the labeler records a report from alice's DID

#### Scenario: Report to a club
- **WHEN** alice reports bob's comment in a club and keeps Club moderators chosen
- **THEN** the report goes to the club's host, and not to the app's labeler
