# Spec Delta

## ADDED Requirements

### Requirement: Snowmobile efforts are never ranked
An effort on a `snowmobile` segment SHALL be recorded and listed as any effort is, but SHALL NOT be marked as the athlete's fastest, SHALL NOT carry a rank, and SHALL NOT carry a reason for not being ranked, in `feed.getActivitySegments` or anywhere else. `feed.getSegmentLeaderboard` and the Mayors board SHALL return no entries for a `snowmobile` segment, whatever its status.

#### Scenario: Fastest ride on a corridor
- **WHEN** an athlete's snowmobile ride has their fastest time ever on an active `snowmobile` segment
- **THEN** `feed.getActivitySegments` lists the effort with no fastest mark and no rank

#### Scenario: Asking for a snowmobile board
- **WHEN** a viewer asks for the leaderboard or the Mayors board of an active `snowmobile` segment with 214 efforts
- **THEN** the AppView returns no entries

#### Scenario: Snowmobile segment on a Trail page
- **WHEN** a Trail page lists a segment group holding a `ride` and a `snowmobile` segment
- **THEN** the ride segment carries its leader and the snowmobile segment carries none
