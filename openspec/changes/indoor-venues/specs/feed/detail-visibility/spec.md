## ADDED Requirements

### Requirement: A venue pick is Map data
An activity's venue pick SHALL belong to the Map category. A pick naming a venue SHALL count as Map data, so an activity with no track is offered Map once it has one, prefilled from the athlete's Map default, and the pick follows Map's tier as the polyline does: on the `feed.activity` record only when Map is at the activity's visibility, otherwise only on the Map tier's details record.

#### Scenario: Pool swim with no GPS
- **WHEN** an athlete whose Map default is Followers picks a venue for a Public pool swim with no track
- **THEN** Edit offers Map at Followers, the public record carries no venue, and the Followers details record carries the pick

#### Scenario: No pick
- **WHEN** a pool swim has no track and no venue
- **THEN** the form doesn't offer Map

#### Scenario: Map at the activity's tier
- **WHEN** a Followers pool swim's Map is Followers and it names a venue
- **THEN** the activity record in the Followers space carries the pick and there is no details record for it
