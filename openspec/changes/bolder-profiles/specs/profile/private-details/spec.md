# profile/private-details

## ADDED Requirements

### Requirement: Profile photos are saved large enough for the portrait
On every platform a picked profile photo SHALL be saved as a JPEG of at most 1,080 pixels on its long edge and within the record's 1,000,000 byte limit, lowering the quality when needed, and SHALL never be enlarged. Avatars SHALL be loaded at the size they are drawn, so a larger photo costs a list nothing.

#### Scenario: A detailed photo
- **WHEN** an athlete picks a 12-megapixel photo whose 1,080-pixel JPEG would be over the limit
- **THEN** it is saved at a lower quality within the limit

#### Scenario: A small photo
- **WHEN** an athlete picks a photo 400 pixels wide
- **THEN** it is saved at 400 pixels

## MODIFIED Requirements

### Requirement: Edit profile's photo on iOS
On iOS edit profile SHALL show the profile photo (the saved one, one picked and not yet saved, or the athlete's initial), let the athlete pick a new one from the photo library, and remove it. A picked photo SHALL be scaled and re-encoded as on every other platform before it is saved, dropping its metadata, its location included.

#### Scenario: Picking a photo
- **WHEN** alice taps Change photo and picks a photo taken with her phone's location on
- **THEN** the form shows the photo with Remove photo, and the photo saved is a JPEG no more than 1,080 pixels on its long edge that carries no location

#### Scenario: Removing it
- **WHEN** alice taps Remove photo
- **THEN** the form shows her initial and no Remove photo
