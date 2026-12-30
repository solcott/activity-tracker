# Spec Delta

## ADDED Requirements

### Requirement: Lengths may differ from the file's
A recorded swim's lengths and pool length SHALL be allowed to differ from its file's once its athlete corrected them (`feed/length-editor`). The recorded ones SHALL then be kept: the lengths at the lengths' visibility, and the pool length at the activity's. The page's table, picture and stats SHALL show the corrected ones.

#### Scenario: Corrected swim's page
- **WHEN** bob opens alice's Public swim of 60 recorded lengths, corrected to 62
- **THEN** its stats and table show 62 lengths

#### Scenario: Never corrected
- **WHEN** alice imports a swim and corrects nothing
- **THEN** it keeps no second set of lengths
