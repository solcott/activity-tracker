## MODIFIED Requirements

### Requirement: Saving the iOS zones forms
On every platform the default zones' form and a sport's zones form SHALL save from the save bar (`ui/card-pages`), naming each threshold whose value or "Update from imported activities" switch changed, under the threshold's name, and each zone kind whose model changed. Save SHALL be unavailable until the saved values have loaded, while nothing has changed, while saving, and while any field holds a value out of its range, which SHALL show in the error colour. A save SHALL be queued (`data/outbox`) and return to Training zones, which shows the new values at once. A save that can't be queued SHALL show at the top of the form and keep what was entered; one the server refuses SHALL be listed in the upload queue.

#### Scenario: A value out of range
- **WHEN** alice types 300 as her max heart rate
- **THEN** the field shows in the error colour and Save is unavailable

#### Scenario: Naming the changes
- **WHEN** alice changes her threshold power and her heart rate zone model
- **THEN** the bar reads "2 changes" over "Threshold power, Heart rate zones"

#### Scenario: A switch changed
- **WHEN** alice turns on "Update from imported activities" under her max heart rate
- **THEN** the bar reads "1 change" over "Max heart rate"

#### Scenario: Leaving with a change
- **WHEN** alice changes her threshold power and goes back
- **THEN** she is asked whether to discard the change

#### Scenario: Saved offline
- **WHEN** alice saves her default zones while the server can't be reached
- **THEN** the form returns to Training zones, which shows the new zones at once, and they are published once the server can be reached

#### Scenario: A failed save
- **WHEN** saving can't be queued because the session can't reach the athlete's spaces
- **THEN** the failure shows at the top of the form and what alice entered stays
