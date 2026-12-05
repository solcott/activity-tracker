# Spec Delta

## MODIFIED Requirements

### Requirement: Changing a category's visibility never loses data
When an activity's category visibilities change, the client SHALL write each place the data moves to before removing it from the place it leaves. If the change fails part way, every field and channel SHALL still be stored in at least one place, and the device that made the change SHALL finish it on a later run without the athlete saving again.

#### Scenario: Heart rate narrowed from Public to Only me
- **WHEN** an athlete narrows Heart rate on a Public run and the rewrite of the repo record fails after the `self` details and streams were written
- **THEN** the heart rate data is in the `self` space and still in the repo, and a later run removes it from the repo

#### Scenario: Category widened
- **WHEN** an athlete widens Calories on a Public run from Only me to Public
- **THEN** the calories end up on the repo's activity record, and the `self` details record no longer has them

#### Scenario: Narrowing queued offline
- **WHEN** an athlete narrows Map on a Public run to Followers while offline
- **THEN** the athlete's own views show Map as Followers at once, marked as waiting to upload, and the map leaves the repo once the device is back online
