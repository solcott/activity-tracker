# Spec Delta

## MODIFIED Requirements

### Requirement: Moving a detail never loses it
When a save changes a detail's visibility, the detail SHALL be written to its new place before it is removed from its old one. If the save fails part-way, the detail SHALL remain stored in at least one place, and the device that saved SHALL finish the move on a later run without the athlete saving again.

#### Scenario: Only me to Mutuals
- **WHEN** an athlete changes their weight from Only me to Mutuals and the save fails after the first write
- **THEN** the weight is still stored, in the `mutuals` space, the `self` space, or both, and a later run removes it from `self`

#### Scenario: Mutuals to Public
- **WHEN** an athlete changes their location from Mutuals to Public and the profile record write fails
- **THEN** the location is still stored in a tier space

### Requirement: Saving edit profile on iOS
On iOS edit profile's Save SHALL be in the bar, offered once the profile has loaded, and unavailable while saving or while a field is too long or not a value the lexicon allows. A save that can't be queued, because the session can't save hidden details or the athlete's server doesn't support them, SHALL show at the top of the form, keeping what was entered. A save the server later refuses SHALL be listed in the upload queue instead.

#### Scenario: A bio too long from another app
- **WHEN** alice's saved bio is longer than 256 characters
- **THEN** its counter shows in the error colour, and Save is unavailable until it is shortened

#### Scenario: Saved offline
- **WHEN** alice saves while the server can't be reached
- **THEN** the form closes, her profile shows the new values at once, and the save is sent when the server can be reached

#### Scenario: A failed save
- **WHEN** alice sets her weight to Mutuals on a session that can't save hidden details
- **THEN** the failure shows at the top of the form with Sign in again, and what alice entered stays

## ADDED Requirements

### Requirement: A profile save shows at once
Saving the profile, its hidden details or the athlete's units SHALL return without waiting for the PDS, also offline, and the athlete's own profile and edit profile SHALL show the saved values at once. Until the save is sent, edit profile SHALL say it is waiting to upload.

#### Scenario: Saved offline
- **WHEN** an athlete changes their display name and their weight's visibility while offline
- **THEN** their profile shows the new name at once, edit profile shows the weight at its new visibility and says the save is waiting to upload, and both are published when the device is back online
