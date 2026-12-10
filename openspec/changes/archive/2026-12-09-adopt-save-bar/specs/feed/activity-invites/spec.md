## MODIFIED Requirements

### Requirement: Join activity leaves out what a copy can't hold
Join activity SHALL offer no Photos, Gear, Sport or description. The intro on what's copied and left out SHALL be one line with More. The overlap warning SHALL stay visible. Join SHALL be the one filled action, in the form's bar (`ui/card-pages`), reading what it adds over the copy's title and audience. Decline SHALL be a quiet text action beside the inviter's person row, shown only when the session can decline.

#### Scenario: No extra strips
- **WHEN** alice opens any invite
- **THEN** the form has no Photos, Gear, Sport or description

#### Scenario: Join and Decline
- **WHEN** alice opens Bob's invite to "Gravel loop" with her audience set to Public
- **THEN** the bar reads "Adds your copy" over "Gravel loop · Public" beside Join, and Decline sits beside Bob's row
