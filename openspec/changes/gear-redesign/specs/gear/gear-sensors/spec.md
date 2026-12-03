## MODIFIED Requirements

### Requirement: Ignored sensors aren't offered again
Marking a device as not gear SHALL store its key as ignored, and later imports SHALL NOT offer it. The athlete SHALL be able to see their ignored devices, from a row on the gear list, and un-ignore any of them.

#### Scenario: Ignore the head unit
- **WHEN** the athlete marks their Edge 840 as not gear
- **THEN** later imports from it don't offer it, and it is listed under Ignored devices

#### Scenario: Un-ignore
- **WHEN** the athlete un-ignores the Edge 840
- **THEN** the next import from it offers it again

### Requirement: Managing links
An item's gear page SHALL list the sensors and profiles linked to it in a strip on the owner's page, each sensor by its maker, model and the last four characters of its serial when it has one, and SHALL let the athlete unlink each one. Unlinking SHALL NOT change any activity.

#### Scenario: Unlink a sold power meter
- **WHEN** the athlete unlinks the power meter from its item
- **THEN** later imports naming it offer it as a new device, and past activities keep their gear
