# Spec Delta

## MODIFIED Requirements

### Requirement: Record loads the live segments near the athlete
From Ready, once there's a fix and a sport that can match segments, Record SHALL load the segments the AppView would match for that sport's group: proposed or active, not lifts or tracks, the ones the athlete may find by searching. It SHALL cover at least 1 km around the athlete's position in every direction, loading more as the athlete moves.

#### Scenario: Ride near home
- **GIVEN** alice is on Ready with Ride chosen and a fix
- **WHEN** segments of the ride group run within 1 km of her
- **THEN** they are loaded, and run and hike segments are not

#### Scenario: Sport without segments
- **WHEN** alice chooses a sport that matches no segment group
- **THEN** no segments are loaded or shown

#### Scenario: Riding out of the area
- **WHEN** alice rides 6 km from where she started
- **THEN** the segments within 1 km of where she is now are loaded

#### Scenario: Running track nearby
- **GIVEN** alice is on Ready with Run chosen beside a running track
- **WHEN** the track and a run segment are within 1 km of her
- **THEN** only the run segment is loaded
