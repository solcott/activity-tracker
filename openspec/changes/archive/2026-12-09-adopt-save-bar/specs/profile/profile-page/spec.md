## ADDED Requirements

### Requirement: Edit profile saves from the save bar
Edit profile SHALL save from the save bar (`ui/card-pages`), naming what changed by the titles the form shows: Photo, Display name, Bio, Sports, each detail and Approve followers. It SHALL name at most three, then how many more. Save SHALL be unavailable until the profile has loaded, while nothing has changed and while saving.

#### Scenario: Several changes
- **WHEN** alice changes her photo, display name, bio and location
- **THEN** the bar reads "4 changes" over "Photo, Display name, Bio and 1 more"
