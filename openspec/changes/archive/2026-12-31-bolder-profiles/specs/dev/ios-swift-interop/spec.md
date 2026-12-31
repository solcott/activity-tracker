# dev/ios-swift-interop

## MODIFIED Requirements

### Requirement: A natively picked profile photo reaches its presenter as shared code prepares it
A profile photo the iOS app picks natively SHALL be handed to shared code, which SHALL scale and re-encode it exactly as it does for the shared UI's pick, and the result SHALL reach the presenter through the event the shared UI sends, with no contract change for iOS.

#### Scenario: A large photo
- **WHEN** Swift hands shared code a 2,000 × 1,500 photo
- **THEN** the presenter receives a JPEG no more than 1,080 pixels on its long edge

#### Scenario: A HEIC
- **WHEN** the photo picked is a HEIC
- **THEN** the presenter receives it as a JPEG, as for any other photo

#### Scenario: Not a picture
- **WHEN** the bytes picked can't be read as a picture
- **THEN** nothing reaches the presenter and the form is as it was
