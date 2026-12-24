## REMOVED Requirements

### Requirement: A screen can embed another screen
**Reason**: Only the Search tab's segment and dive site browse were embedded. Explore is a screen of its own and Find athletes shows nothing inside itself, so nothing asks a record for another screen.
**Migration**: `HostRecord.embed` and the iOS app's `EmbeddedScreenView` are gone; a page that needs a piece of another uses a sub-screen (`HostRecord.sub`).
