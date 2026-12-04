# Spec Delta

## MODIFIED Requirements

### Requirement: Imported activities start with matched gear
An imported activity, and an activity recorded in the app with a sensor, SHALL start with gear chosen per gear type, in this order of priority: items linked to its sensors and recorder, then the item linked to its activity profile, then the defaults for its activity type. A source SHALL fill a gear type only if no higher-priority source filled it. Retired items SHALL be skipped. Collections SHALL NOT be applied automatically.

#### Scenario: Crank beats the sport default
- **WHEN** the ride default is the Tarmac, and an athlete imports a ride whose power meter is linked to the Stumpjumper's crank
- **THEN** the ride starts with the Stumpjumper and not the Tarmac

#### Scenario: Sensors and defaults combine
- **WHEN** a ride's linked sensors give the Stumpjumper, and the ride default also includes a helmet
- **THEN** the ride starts with the Stumpjumper and the helmet

#### Scenario: Profile when no sensor matches
- **WHEN** a ride has no linked sensors and was recorded under the linked profile `MOUNTAIN`
- **THEN** the ride starts with the Stumpjumper

#### Scenario: The athlete can change it
- **WHEN** the import preview shows matched gear
- **THEN** the athlete can change it before saving, as with any gear

#### Scenario: Recorded with a linked strap
- **WHEN** an athlete's heart rate strap is linked to their running vest, and they record a run with it connected
- **THEN** the Save step starts with the running vest and the run's other defaults

### Requirement: New sensors are offered as gear
The import preview SHALL list each device the file names that is neither linked nor ignored, once per import or batch. The Save step of a recording SHALL likewise list each sensor connected during it that is neither linked nor ignored. For each one, the athlete SHALL be able to add it as gear, mark it as not gear, or leave it.

#### Scenario: First import from a new head unit
- **WHEN** an athlete imports their first ride from an Edge 840 with an HRM 200 and an SRAM power meter, none linked
- **THEN** the preview offers the Edge 840, the HRM 200 and the power meter as new devices

#### Scenario: Batch import
- **WHEN** an athlete imports five rides at once, all with the same new power meter
- **THEN** the preview offers the power meter once

#### Scenario: Leave for later
- **WHEN** the athlete saves without answering for the HRM 200
- **THEN** their next import that names it offers it again

#### Scenario: First recording with a new strap
- **WHEN** an athlete saves their first recording with a newly paired strap that isn't linked or ignored
- **THEN** the Save step offers the strap as a new device
