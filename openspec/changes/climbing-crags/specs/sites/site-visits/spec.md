## MODIFIED Requirements

### Requirement: Visits come only from usable segment tracks
The AppView SHALL match an activity to sites only from its athlete's usable segment track, or, for a crag, from the athlete's own crag pick (`sites/crags`). It SHALL do so only while that athlete's segment matching is on, and only to sites whose kind admits the activity's sport (`sites/site-kinds`): for `dive`, activities of sport `dive` that aren't pool sessions (`pool` or `poolApnea`). It SHALL NOT read positions from anywhere else.

#### Scenario: Matching off
- **WHEN** an athlete with segment matching off imports a dive at an active site
- **THEN** the dive gets no visit

#### Scenario: Pool session
- **WHEN** an athlete logs a pool apnea session inside an active site's radius
- **THEN** it gets no visit

#### Scenario: Sport the kind doesn't admit
- **WHEN** an athlete's ride passes through an active dive site's radius
- **THEN** the ride gets no visit

#### Scenario: Crag picked without a track
- **WHEN** an athlete with matching on picks Left Flank on a Climb with no track
- **THEN** the climb visits Left Flank

#### Scenario: Pick with matching off
- **WHEN** an athlete with matching off picks Left Flank on a climb
- **THEN** the climb gets no visit
