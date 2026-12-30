# Spec Delta

## ADDED Requirements

### Requirement: A moved activity still hides its shared copy
An activity whose time was corrected (`feed/time-correction`) SHALL be compared with shared activities at both its corrected and its recorded start, so another app's record of the same workout stays hidden after the move. The recorded start SHALL never be served by this.

#### Scenario: Other app kept the wrong time
- **WHEN** another app shared alice's ride at 12:10 AM, hidden here by hers, and she moves hers to 7:10 AM
- **THEN** only her ride is listed
